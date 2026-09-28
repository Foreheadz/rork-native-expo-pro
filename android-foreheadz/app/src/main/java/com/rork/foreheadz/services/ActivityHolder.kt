package com.rork.foreheadz.services

import android.app.Activity
import java.lang.ref.WeakReference

/** Weak handle on the foreground activity, needed to present purchase sheets and full-screen ads. */
object ActivityHolder {
    private var ref: WeakReference<Activity>? = null

    val current: Activity?
        get() = ref?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    fun set(activity: Activity) {
        ref = WeakReference(activity)
    }

    fun clear(activity: Activity) {
        if (ref?.get() === activity) ref = null
    }
}
