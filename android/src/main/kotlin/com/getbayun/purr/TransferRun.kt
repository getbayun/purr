// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import io.flutter.FlutterInjector
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.engine.dart.DartExecutor
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.view.FlutterCallbackInformation

/**
 * Runs the function of the app in an engine of its own, so that it doesn't need a screen.
 * Everything here happens on the main thread.
 */
internal class TransferRun(
    private val context: Context,
    private val show: (Notification) -> Unit,
    private val end: (Notification?) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var engine: FlutterEngine? = null
    private var channel: MethodChannel? = null
    private var input = ""

    /** What came before Dart was ready to listen. */
    private val waiting = mutableListOf<Pair<String, String?>>()
    private var isReady = false
    private var isStopped = false
    private var isDismissed = false

    private var nextNotice: String? = null
    private var shownAt = 0L

    fun start(
        entryPoint: Long,
        input: String,
    ) {
        // One that is still stopping would download the same files.
        current?.destroy()
        current = this
        this.input = input
        val loader = FlutterInjector.instance().flutterLoader()
        loader.startInitialization(context)
        loader.ensureInitializationComplete(context, null)
        val callback = FlutterCallbackInformation.lookupCallbackInformation(entryPoint)
        if (callback == null) {
            Log.e(TAG, "The function of the transfer isn't there. Was the app updated?")
            finish(null)
            return
        }
        val engine = FlutterEngine(context)
        this.engine = engine
        channel =
            MethodChannel(engine.dartExecutor.binaryMessenger, "com.getbayun.purr/transfer").also {
                it.setMethodCallHandler(::answer)
            }
        engine.dartExecutor.executeDartCallback(
            DartExecutor.DartCallback(context.assets, loader.findAppBundlePath(), callback),
        )
    }

    /** The system or the app stopped the task. Dart gets a moment to close its files. */
    fun stop() {
        isStopped = true
        handler.removeCallbacksAndMessages(null)
        tell("stop", null)
        handler.postDelayed(::destroy, TIME_TO_STOP_MS)
    }

    fun press(action: String) = tell("action", action)

    /** The task goes on, but what someone swiped away doesn't come back. */
    fun dismiss() {
        isDismissed = true
    }

    private fun answer(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        when (call.method) {
            "ready" -> {
                isReady = true
                result.success(input)
                waiting.forEach { (method, argument) -> channel?.invokeMethod(method, argument) }
                waiting.clear()
            }

            "show" -> {
                showSoon(call.arguments as String)
                result.success(null)
            }

            "finish" -> {
                result.success(null)
                finish(call.arguments as String?)
            }

            else -> {
                result.notImplemented()
            }
        }
    }

    /** Android drops updates that come too often, and the last one must not be lost. */
    private fun showSoon(notice: String) {
        val isPlanned = nextNotice != null
        nextNotice = notice
        val wait = shownAt + TIME_BETWEEN_MS - SystemClock.elapsedRealtime()
        if (!isPlanned) handler.postDelayed(showNow, maxOf(0, wait))
    }

    private val showNow =
        Runnable {
            val notice = nextNotice
            nextNotice = null
            if (notice != null && !isStopped && !isDismissed) {
                shownAt = SystemClock.elapsedRealtime()
                show(Notice.build(context, notice))
            }
        }

    private fun finish(last: String?) {
        val wasStopped = isStopped
        destroy()
        if (!wasStopped) end(last?.let { Notice.build(context, it, isRunning = false) })
    }

    private fun tell(
        method: String,
        argument: String?,
    ) {
        if (isReady) channel?.invokeMethod(method, argument) else waiting += method to argument
    }

    private fun destroy() {
        isStopped = true
        handler.removeCallbacksAndMessages(null)
        channel?.setMethodCallHandler(null)
        channel = null
        // Not in the middle of a call from that engine.
        engine?.let { handler.post(it::destroy) }
        engine = null
        if (current === this) current = null
    }

    companion object {
        private const val TAG = "purr"
        private const val TIME_BETWEEN_MS = 500L
        private const val TIME_TO_STOP_MS = 3000L

        // Its context is the one of the whole app, and it goes away with the transfer.
        @SuppressLint("StaticFieldLeak")
        var current: TransferRun? = null
            private set
    }
}
