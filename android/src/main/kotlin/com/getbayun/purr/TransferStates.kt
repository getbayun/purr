// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.content.Context
import org.json.JSONObject

/**
 * Remembers where the last transfer is, also when the process dies, and tells the app.
 * The names are those of `TransferStatus` and `StopReason` in Dart.
 */
internal object TransferStates {
    const val STATUS = "status"
    const val WAITING = "waiting"
    const val RUNNING = "running"
    const val PAUSED = "paused"
    const val FAILED = "failed"
    const val STOPPED = "stopped"

    private const val FILE = "com.getbayun.purr"
    private const val KEY = "state"
    private const val PROGRESS = "progress"
    private const val REASON = "reason"

    private var last: JSONObject? = null
    private val listeners = mutableSetOf<(String) -> Unit>()

    fun listen(listener: (String) -> Unit) {
        listeners += listener
    }

    fun forget(listener: (String) -> Unit) {
        listeners -= listener
    }

    fun start(
        context: Context,
        id: String,
    ) = save(context, JSONObject().put("id", id).put(STATUS, WAITING))

    /** The progress stays as it was. */
    fun change(
        context: Context,
        status: String,
        reason: String? = null,
    ) {
        val state = saved(context) ?: return
        save(context, state.put(STATUS, status).put(REASON, reason ?: JSONObject.NULL))
    }

    /** Comes often, so it is saved and told only with what comes next. */
    fun progress(
        context: Context,
        progress: Double?,
    ) {
        val state = saved(context) ?: return
        // One that the app has just stopped can still have something to show.
        if (state.getString(STATUS) != RUNNING) return
        state.put(PROGRESS, progress ?: JSONObject.NULL)
    }

    fun read(
        context: Context,
        isScheduled: Boolean,
    ): String? {
        val state = saved(context) ?: return null
        val isActive = state.getString(STATUS) in listOf(WAITING, RUNNING)
        when {
            !isActive || TransferRun.current != null -> Unit

            // Someone stopped it in the settings of Android, which ends the process without a word.
            !isScheduled -> change(context, STOPPED, "unknown")

            state.getString(STATUS) == RUNNING -> change(context, WAITING, "system")
        }
        return last?.toString()
    }

    private fun saved(context: Context): JSONObject? {
        if (last == null) last = preferences(context).getString(KEY, null)?.let(::JSONObject)
        return last
    }

    private fun save(
        context: Context,
        state: JSONObject,
    ) {
        last = state
        preferences(context).edit().putString(KEY, state.toString()).apply()
        tell()
    }

    fun tell() {
        val state = last?.toString() ?: return
        listeners.toList().forEach { it(state) }
    }

    private fun preferences(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
