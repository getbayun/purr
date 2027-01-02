// SPDX-License-Identifier: Apache-2.0

package com.getbayun.purr

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import androidx.annotation.RequiresApi

/** Starts the guard of a transfer that Android has started again while nobody saw the app. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal object AppReturns : Application.ActivityLifecycleCallbacks {
    override fun onActivityResumed(activity: Activity) = TransferGuard.start(activity.applicationContext)

    override fun onActivityCreated(
        activity: Activity,
        savedInstanceState: Bundle?,
    ) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(
        activity: Activity,
        outState: Bundle,
    ) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
