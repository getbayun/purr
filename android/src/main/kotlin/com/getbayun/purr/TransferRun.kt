// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.os.Handler
import android.os.Looper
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
    show: (Notification) -> Unit,
    private val end: (String, Notification?) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    val updates = NoticeUpdates(context, handler, show)
    private var engine: FlutterEngine? = null
    private var channel: MethodChannel? = null
    private var given = emptyMap<String, String>()

    /** What came before Dart was ready to listen. */
    private val waiting = mutableListOf<Pair<String, String?>>()
    private var isReady = false
    private var isStopped = false

    private val whenGone = mutableListOf<() -> Unit>()

    fun start(
        entryPoint: Long,
        given: Map<String, String>,
    ) {
        // One that is still stopping would download the same files.
        current?.destroy()
        current = this
        this.given = given
        val loader = FlutterInjector.instance().flutterLoader()
        loader.startInitialization(context)
        loader.ensureInitializationComplete(context, null)
        val callback = FlutterCallbackInformation.lookupCallbackInformation(entryPoint)
        if (callback == null) {
            Log.e(TAG, "The function of the transfer isn't there. Was the app updated?")
            finish(TransferStates.FAILED, null)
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
    fun stop(reason: String) {
        isStopped = true
        handler.removeCallbacksAndMessages(null)
        tell("stop", reason)
        handler.postDelayed(::destroy, TIME_TO_STOP_MS)
    }

    fun press(action: String) = tell("action", action)

    fun changeNetwork() = tell("network", null)

    /** Calls [then] once the function of the app ended or ran out of time. */
    fun whenGone(then: () -> Unit) {
        whenGone += then
    }

    private fun answer(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        when (call.method) {
            "ready" -> {
                isReady = true
                result.success(given)
                waiting.forEach { (method, argument) -> channel?.invokeMethod(method, argument) }
                waiting.clear()
            }

            "show" -> {
                if (!isStopped) updates.showSoon(call.arguments as String)
                result.success(null)
            }

            "finish" -> {
                result.success(null)
                finish(call.argument<String>("status")!!, call.argument<String>("notice"))
            }

            else -> {
                result.notImplemented()
            }
        }
    }

    private fun finish(
        status: String,
        last: String?,
    ) {
        val wasStopped = isStopped
        destroy()
        if (wasStopped) return
        val isPaused = status == TransferStates.PAUSED
        end(status, last?.let { Notice.build(context, it, isRunning = false, isPaused = isPaused) })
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
        whenGone.forEach { it() }
        whenGone.clear()
    }

    companion object {
        private const val TAG = "purr"
        private const val TIME_TO_STOP_MS = 3000L

        // Its context is the one of the whole app, and it goes away with the transfer.
        @SuppressLint("StaticFieldLeak")
        var current: TransferRun? = null
            private set
    }
}
