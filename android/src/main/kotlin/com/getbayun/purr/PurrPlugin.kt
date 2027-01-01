// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.content.Context
import android.os.Build
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/** Answers the app. The transfer itself talks to [TransferRun]. */
class PurrPlugin :
    FlutterPlugin,
    MethodChannel.MethodCallHandler {
    private var channel: MethodChannel? = null
    private lateinit var context: Context

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        context = binding.applicationContext
        channel = MethodChannel(binding.binaryMessenger, "com.getbayun.purr/app").also { it.setMethodCallHandler(this) }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel?.setMethodCallHandler(null)
        channel = null
    }

    override fun onMethodCall(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        // Older versions have no tasks of this kind.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            result.success(if (call.method == "start") "unsupported" else false)
            return
        }
        when (call.method) {
            "start" -> {
                result.success(TransferJob.start(context, call))
            }

            "isRunning" -> {
                result.success(TransferJob.isScheduled(context))
            }

            "stop" -> {
                TransferJob.stop(context)
                val run = TransferRun.current
                if (run == null) result.success(true) else run.whenGone { result.success(true) }
            }

            else -> {
                result.notImplemented()
            }
        }
    }
}
