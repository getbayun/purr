// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import org.json.JSONObject

/** Turns the JSON of a `TransferNotice` from Dart into a notification. */
internal object Notice {
    const val RUNNING_ID = 0x70757272
    const val FINISHED_ID = RUNNING_ID + 1
    private const val CHANNEL = "com.getbayun.purr"
    private const val PERCENT = 100

    /** `Notification.EXTRA_REQUEST_PROMOTED_ONGOING`, which SDK 36.0 doesn't have yet. */
    private const val REQUEST_PROMOTED = "android.requestPromotedOngoing"

    fun createChannel(
        context: Context,
        name: String,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        // Low: in the list and on the lock screen, but without a sound.
        val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun build(
        context: Context,
        json: String,
        isRunning: Boolean = true,
        isPaused: Boolean = false,
    ): Notification {
        val notice = JSONObject(json)
        val builder =
            builder(context)
                .setSmallIcon(icon(context, notice.optString("icon"), isRunning))
                .setContentTitle(notice.getString("title"))
                .setContentText(notice.optString("text"))
                .setContentIntent(openApp(context, notice.optString("link")))
                .setOnlyAlertOnce(true)
                .setShowWhen(!isRunning)
                // A paused one isn't done, so it stays also after a tap.
                .setAutoCancel(!isRunning && !isPaused)
        if (isRunning) addProgress(context, builder, notice)
        return builder.build()
    }

    private fun addProgress(
        context: Context,
        builder: Notification.Builder,
        notice: JSONObject,
    ) {
        val isUnknown = notice.isNull("progress")
        val percent = if (isUnknown) 0 else (notice.getDouble("progress") * PERCENT).toInt()
        builder
            .setOngoing(true)
            .setDeleteIntent(tell(context, NoticeReceiver.DISMISS, 0))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.style = Notification.ProgressStyle().setProgress(percent).setProgressIndeterminate(isUnknown)
            if (notice.optBoolean("isLive")) builder.extras.putBoolean(REQUEST_PROMOTED, true)
            if (!notice.isNull("shortText")) builder.setShortCriticalText(notice.getString("shortText"))
        } else {
            builder.setProgress(PERCENT, percent, isUnknown)
        }
        val actions = notice.getJSONArray("actions")
        for (i in 0 until actions.length()) {
            val action = actions.getJSONObject(i)
            val intent = tell(context, action.getString("id"), i + 1)
            builder.addAction(Notification.Action.Builder(null as Icon?, action.getString("label"), intent).build())
        }
    }

    private fun builder(context: Context): Notification.Builder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

    private fun icon(
        context: Context,
        name: String,
        isRunning: Boolean,
    ): Int {
        @Suppress("DiscouragedApi") // Dart can't know the number.
        val own = if (name.isEmpty()) 0 else context.resources.getIdentifier(name, "drawable", context.packageName)
        return when {
            own != 0 -> own
            isRunning -> android.R.drawable.stat_sys_download
            else -> android.R.drawable.stat_sys_download_done
        }
    }

    private fun openApp(
        context: Context,
        link: String,
    ): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        // Otherwise the same as from the launcher, or the app could get a second card in the recent apps.
        intent.setPackage(null)
        if (link.isNotEmpty()) intent.putExtra(NoticeTaps.LINK, link)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 0, intent, flags)
    }

    private fun tell(
        context: Context,
        what: String,
        requestCode: Int,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, NoticeReceiver::class.java).putExtra(NoticeReceiver.WHAT, what),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

/** Hears the buttons and the swipe. It runs in the same process as the transfer. */
class NoticeReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val what = intent.getStringExtra(WHAT) ?: return
        if (what == DISMISS) TransferRun.current?.updates?.dismiss() else TransferRun.current?.press(what)
    }

    companion object {
        const val WHAT = "what"
        const val DISMISS = "com.getbayun.purr.dismiss"
    }
}
