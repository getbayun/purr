// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.RequiresApi

/**
 * Does nothing by itself. HyperOS ends the process when someone closes the app, unless it has a
 * foreground service, and [TransferJob] isn't one. Android then often doesn't start the transfer
 * again. This service shares the notification of the transfer.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class TransferGuard : Service() {
    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val notification = notification
        if (notification == null) {
            // The process died, and Android brought it back with this service. That also makes it look
            // at the transfer, which then starts the guard again.
            if (!TransferJob.isScheduled(this)) stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForeground(Notice.RUNNING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            isThere = true
        } catch (e: IllegalStateException) {
            // The app isn't visible any more, or the 6 hours a day are over.
            Log.i(TAG, "No guard for this transfer.", e)
            stopSelf()
        } catch (e: SecurityException) {
            // The app has taken the permission out of its manifest.
            Log.i(TAG, "No guard for this transfer.", e)
            stopSelf()
        }
        return START_STICKY
    }

    /** The transfer itself has no such limit. */
    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) = stopSelf()

    override fun onDestroy() {
        isThere = false
    }

    companion object {
        private const val TAG = "purr"
        private var isThere = false

        /** The newest one of the transfer that runs. */
        var notification: Notification? = null

        /** Android allows it only while the app is visible, so the app also asks each time it is back. */
        fun start(context: Context) {
            if (isThere || notification == null) return
            try {
                context.startService(Intent(context, TransferGuard::class.java))
            } catch (e: IllegalStateException) {
                // Android started the transfer again while the app isn't visible.
                Log.i(TAG, "No guard for this transfer.", e)
            }
        }

        fun stop(context: Context) {
            notification = null
            // Before onDestroy, because the next transfer can start at once.
            isThere = false
            context.stopService(Intent(context, TransferGuard::class.java))
        }
    }
}
