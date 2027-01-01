// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.app.Notification
import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.PersistableBundle
import androidx.annotation.RequiresApi
import io.flutter.plugin.common.MethodCall

/**
 * The one long task, which owns the one notification. Android starts it again with the same
 * extras after the network was gone or the process died.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class TransferJob : JobService() {
    private var run: TransferRun? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val notice = params.extras.getString(NOTICE)!!
        val run =
            TransferRun(
                applicationContext,
                show = { show(params, it) },
                end = { last -> finish(params, last) },
            )
        this.run = run
        // Android wants it within 10 seconds, so it doesn't wait for Dart.
        show(params, Notice.build(this, notice))
        run.start(params.extras.getLong(ENTRY_POINT), params.extras.getString(INPUT)!!)
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        run?.stop()
        run = null
        return params.stopReason != JobParameters.STOP_REASON_CANCELLED_BY_APP
    }

    private fun show(
        params: JobParameters,
        notification: Notification,
    ) = setNotification(params, Notice.RUNNING_ID, notification, JOB_END_NOTIFICATION_POLICY_REMOVE)

    private fun finish(
        params: JobParameters,
        last: Notification?,
    ) {
        run = null
        jobFinished(params, false)
        // Another id, because the system removes the first one together with the task.
        if (last != null) getSystemService(NotificationManager::class.java).notify(Notice.FINISHED_ID, last)
    }

    companion object {
        private const val JOB_ID = 0x70757272
        private const val ENTRY_POINT = "entryPoint"
        private const val INPUT = "input"
        private const val NOTICE = "notice"

        fun start(
            context: Context,
            call: MethodCall,
        ): String {
            // Scheduling it again would stop the one that runs.
            if (isScheduled(context)) return "alreadyRunning"
            Notice.createChannel(context, call.argument<String>("channelName")!!)
            context.getSystemService(NotificationManager::class.java).cancel(Notice.FINISHED_ID)
            val network =
                NetworkRequest
                    .Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .apply {
                        if (call.argument<Boolean>("isWifiOnly")!!) addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    }.build()
            val job =
                JobInfo
                    .Builder(JOB_ID, ComponentName(context, TransferJob::class.java))
                    .setUserInitiated(true)
                    .setRequiredNetwork(network)
                    .setExtras(
                        PersistableBundle().apply {
                            putLong(ENTRY_POINT, call.argument<Number>(ENTRY_POINT)!!.toLong())
                            putString(INPUT, call.argument<String>(INPUT)!!)
                            putString(NOTICE, call.argument<String>(NOTICE)!!)
                        },
                    ).build()
            val result = context.getSystemService(JobScheduler::class.java).schedule(job)
            return if (result == JobScheduler.RESULT_SUCCESS) "started" else "refused"
        }

        fun isScheduled(context: Context): Boolean =
            context.getSystemService(JobScheduler::class.java).getPendingJob(JOB_ID) != null

        fun stop(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
    }
}
