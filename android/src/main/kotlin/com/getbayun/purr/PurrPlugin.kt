// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.content.Context
import android.os.Build
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/** Answers the app. The transfer itself talks to [TransferRun]. */
class PurrPlugin private constructor(
    private val noticeTaps: NoticeTaps,
) : FlutterPlugin,
    ActivityAware by noticeTaps,
    MethodChannel.MethodCallHandler,
    EventChannel.StreamHandler {
    constructor() : this(NoticeTaps())

    private var channel: MethodChannel? = null
    private var states: EventChannel? = null
    private var taps: EventChannel? = null
    private var listener: ((String) -> Unit)? = null
    private lateinit var context: Context

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        context = binding.applicationContext
        channel = MethodChannel(binding.binaryMessenger, "com.getbayun.purr/app").also { it.setMethodCallHandler(this) }
        states = EventChannel(binding.binaryMessenger, "com.getbayun.purr/states").also { it.setStreamHandler(this) }
        taps = EventChannel(binding.binaryMessenger, "com.getbayun.purr/taps").also { it.setStreamHandler(noticeTaps) }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel?.setMethodCallHandler(null)
        channel = null
        states?.setStreamHandler(null)
        states = null
        taps?.setStreamHandler(null)
        taps = null
        onCancel(null)
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        noticeTaps.onAttachedToActivity(binding)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        // The listeners that Flutter has for this are never called.
        binding.activity.registerActivityLifecycleCallbacks(AppReturns)
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) = onAttachedToActivity(binding)

    override fun onListen(
        arguments: Any?,
        events: EventChannel.EventSink,
    ) {
        onCancel(null)
        listener = { state: String -> events.success(state) }.also(TransferStates::listen)
    }

    override fun onCancel(arguments: Any?) {
        listener?.let(TransferStates::forget)
        listener = null
    }

    override fun onMethodCall(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        // Older versions have no tasks of this kind.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            result.success(if (call.method == "start") "unsupported" else null)
            return
        }
        when (call.method) {
            "start" -> {
                result.success(TransferJob.start(context, call))
            }

            "state" -> {
                result.success(TransferStates.read(context, TransferJob.isScheduled(context)))
            }

            "support" -> {
                val abilities = listOf("isSupported", "hasActions", "survivesClosing", "resumesItself")
                result.success(abilities.associateWith { true })
            }

            "stop" -> {
                TransferJob.stop(context, call.arguments as String)
                val run = TransferRun.current
                if (run == null) result.success(null) else run.whenGone { result.success(null) }
            }

            else -> {
                result.notImplemented()
            }
        }
    }
}
