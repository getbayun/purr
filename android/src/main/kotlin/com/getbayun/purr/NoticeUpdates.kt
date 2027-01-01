// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Handler
import android.os.SystemClock
import org.json.JSONObject

/** Decides when a new state of the transfer reaches the notification. */
internal class NoticeUpdates(
    private val context: Context,
    private val handler: Handler,
    private val show: (Notification) -> Unit,
) {
    private var next: String? = null
    private var shownAt = 0L
    private var isDismissed = false

    /** Android drops updates that come too often, and the last one must not be lost. */
    fun showSoon(notice: String) {
        val isPlanned = next != null
        next = notice
        TransferStates.progress(context, JSONObject(notice).optDouble("progress").takeUnless(Double::isNaN))
        val wait = shownAt + TIME_BETWEEN_MS - SystemClock.elapsedRealtime()
        if (!isPlanned) handler.postDelayed(::showNow, maxOf(0, wait))
    }

    /** The task goes on, but what someone swiped away doesn't come back. */
    fun dismiss() {
        isDismissed = true
    }

    private fun showNow() {
        val notice = next
        next = null
        if (notice == null) return
        shownAt = SystemClock.elapsedRealtime()
        // The app wants to know it also when nobody wants the notification.
        TransferStates.tell()
        if (isVisible()) show(Notice.build(context, notice))
    }

    /**
     * An update sent at the moment of the swipe brings the notification back, and Android doesn't
     * let an app remove the one of a running task. Then it goes on until the next swipe.
     */
    private fun isVisible(): Boolean {
        if (isDismissed) {
            val shown = context.getSystemService(NotificationManager::class.java).activeNotifications
            isDismissed = shown.none { it.id == Notice.RUNNING_ID }
        }
        return !isDismissed
    }

    private companion object {
        const val TIME_BETWEEN_MS = 500L
    }
}
