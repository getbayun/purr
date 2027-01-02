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
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.PersistableBundle
import androidx.annotation.RequiresApi
import io.flutter.plugin.common.MethodCall
import org.json.JSONObject

/**
 * The one long task, which owns the one notification. Android starts it again with the same
 * extras after the network was gone or the process died.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class TransferJob : JobService() {
    private var run: TransferRun? = null
    private var network: Network? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val notice = params.extras.getString(NOTICE)!!
        val run =
            TransferRun(
                applicationContext,
                show = { show(params, it) },
                end = { status, last -> finish(params, status, last) },
            )
        this.run = run
        network = params.network
        // Android wants it within 10 seconds, so it doesn't wait for Dart.
        show(params, Notice.build(this, notice))
        TransferGuard.start(this)
        TransferStates.change(this, TransferStates.RUNNING)
        run.start(
            params.extras.getLong(ENTRY_POINT),
            listOf(ID, INPUT).associateWith { params.extras.getString(it)!! },
        )
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        val reason =
            when (params.stopReason) {
                JobParameters.STOP_REASON_CANCELLED_BY_APP -> "app"
                JobParameters.STOP_REASON_CONSTRAINT_CONNECTIVITY -> "network"
                JobParameters.STOP_REASON_USER -> "unknown"
                else -> "system"
            }
        run?.stop(reason)
        run = null
        TransferGuard.stop(this)
        val comesBack = reason == "network" || reason == "system"
        // The app's own stop is there already, and a new transfer can be there too.
        if (reason != "app") {
            TransferStates.change(this, if (comesBack) TransferStates.WAITING else TransferStates.STOPPED, reason)
        }
        return comesBack
    }

    /** The task goes on, but connections of the network before are often dead without an error. */
    override fun onNetworkChanged(params: JobParameters) {
        // Android also calls this for the same network, or for none just before it stops the task.
        val now = params.network
        if (now == null || now == network) return
        network = now
        run?.changeNetwork()
    }

    private fun show(
        params: JobParameters,
        notification: Notification,
    ) {
        TransferGuard.notification = notification
        setNotification(params, Notice.RUNNING_ID, notification, JOB_END_NOTIFICATION_POLICY_REMOVE)
    }

    private fun finish(
        params: JobParameters,
        status: String,
        last: Notification?,
    ) {
        run = null
        TransferGuard.stop(this)
        TransferStates.change(this, status)
        jobFinished(params, false)
        // Another id, because the system removes the first one together with the task.
        if (last != null) getSystemService(NotificationManager::class.java).notify(Notice.FINISHED_ID, last)
    }

    companion object {
        private const val JOB_ID = 0x70757272
        private const val TIME_TO_COME_BACK_MS = 10_000L
        private const val ENTRY_POINT = "entryPoint"
        private const val ID = "id"
        private const val INPUT = "input"
        private const val NOTICE = "notice"

        fun start(
            context: Context,
            call: MethodCall,
        ): String {
            val network = network(call.argument<Boolean>("isWifiOnly")!!)
            // Scheduling it again would stop the one that runs.
            if (isScheduled(context) && !isHeldBack(context) && !waitsForAnother(context, network)) {
                return "alreadyRunning"
            }
            Notice.createChannel(context, call.argument<String>("channelName")!!)
            context.getSystemService(NotificationManager::class.java).cancel(Notice.FINISHED_ID)
            val job =
                JobInfo
                    .Builder(JOB_ID, ComponentName(context, TransferJob::class.java))
                    .setUserInitiated(true)
                    .setRequiredNetwork(network)
                    // The shortest that Android allows. Some phones end the process each time the app
                    // is closed, and the usual wait doubles with every one of them.
                    .setBackoffCriteria(TIME_TO_COME_BACK_MS, JobInfo.BACKOFF_POLICY_LINEAR)
                    .setExtras(
                        PersistableBundle().apply {
                            putLong(ENTRY_POINT, call.argument<Number>(ENTRY_POINT)!!.toLong())
                            putString(ID, call.argument<String>(ID)!!)
                            putString(INPUT, call.argument<String>(INPUT)!!)
                            putString(NOTICE, call.argument<String>(NOTICE)!!)
                        },
                    ).build()
            val result = context.getSystemService(JobScheduler::class.java).schedule(job)
            val isStarted = result == JobScheduler.RESULT_SUCCESS
            if (isStarted) TransferStates.start(context, call.argument<String>(ID)!!)
            return if (isStarted) "started" else "refused"
        }

        fun isScheduled(context: Context): Boolean = scheduled(context) != null

        fun stop(
            context: Context,
            id: String,
        ) {
            val isScheduled = scheduled(context)?.extras?.getString(ID) == id
            if (!isScheduled && !isPaused(context, id)) return
            // What a paused one has left.
            context.getSystemService(NotificationManager::class.java).cancel(Notice.FINISHED_ID)
            context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
            TransferStates.change(context, TransferStates.STOPPED, "app")
        }

        /**
         * Android waits longer after every time that it has stopped the task. A person who is back
         * in the app shouldn't wait, and a new task has no such past.
         */
        private fun isHeldBack(context: Context): Boolean {
            val state = JSONObject(TransferStates.read(context, isScheduled = true) ?: return false)
            return TransferRun.current == null &&
                state.getString(TransferStates.STATUS) == TransferStates.WAITING &&
                state.optString(TransferStates.REASON) == "system"
        }

        /** For example one from before a change of the settings or an update of the app. */
        private fun waitsForAnother(
            context: Context,
            network: NetworkRequest,
        ): Boolean {
            val before = scheduled(context)?.requiredNetwork ?: return false
            val isSame =
                before.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ==
                    network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                    before.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) ==
                    network.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            return TransferRun.current == null && !isSame
        }

        private fun network(isWifiOnly: Boolean): NetworkRequest =
            NetworkRequest
                .Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                // Android gives the task the network that the app uses. With a VPN that is the VPN, and
                // a request without this line would never accept it.
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .apply { if (isWifiOnly) addTransportType(NetworkCapabilities.TRANSPORT_WIFI) }
                .build()

        private fun isPaused(
            context: Context,
            id: String,
        ): Boolean {
            val state = JSONObject(TransferStates.read(context, isScheduled = false) ?: return false)
            return state.getString(ID) == id && state.getString(TransferStates.STATUS) == TransferStates.PAUSED
        }

        private fun scheduled(context: Context): JobInfo? =
            context.getSystemService(JobScheduler::class.java).getPendingJob(JOB_ID)
    }
}
