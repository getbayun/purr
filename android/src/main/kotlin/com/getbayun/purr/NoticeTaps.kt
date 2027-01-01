// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.content.Intent
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.PluginRegistry

/**
 * Hands the link of a tapped notification to the app. Flutter's own deep links need an entry in
 * the manifest for an app that runs already.
 */
internal class NoticeTaps :
    ActivityAware,
    PluginRegistry.NewIntentListener,
    EventChannel.StreamHandler {
    private var activity: ActivityPluginBinding? = null
    private var events: EventChannel.EventSink? = null

    /** The last one that nobody has heard yet, such as the tap that started the app. */
    private var waiting: String? = null

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activity = binding
        binding.addOnNewIntentListener(this)
        take(binding.activity.intent)
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) = onAttachedToActivity(binding)

    override fun onDetachedFromActivity() {
        activity?.removeOnNewIntentListener(this)
        activity = null
    }

    override fun onDetachedFromActivityForConfigChanges() = onDetachedFromActivity()

    override fun onNewIntent(intent: Intent): Boolean = take(intent)

    override fun onListen(
        arguments: Any?,
        events: EventChannel.EventSink,
    ) {
        this.events = events
        tell()
    }

    override fun onCancel(arguments: Any?) {
        events = null
    }

    private fun take(intent: Intent?): Boolean {
        val link = intent?.getStringExtra(LINK) ?: return false
        // Android hands over the same intent again when the activity comes back.
        intent.removeExtra(LINK)
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) waiting = link
        tell()
        return true
    }

    private fun tell() {
        val events = events ?: return
        waiting?.let(events::success)
        waiting = null
    }

    companion object {
        const val LINK = "com.getbayun.purr.link"
    }
}
