// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.util.Log

/**
 * Screen pinning, so a child handed the tablet cannot swipe out of the app
 * (issue #27).
 *
 * `startLockTask()` on an app a device owner has not whitelisted needs no
 * permission: the system asks the adult to confirm and then holds the app until
 * its own unpin gesture. There is deliberately no PIN of our own.
 *
 * The settings screen is reachable from inside the pinned app, so nothing the
 * app does while it is running may let go of the pin: switching the preference
 * off, pausing and resuming, and rotating all leave it alone. The one moment
 * the pin is brought in line with the preference is a **cold start** (see
 * [onColdStart]), which a child cannot cause from inside the app and which is
 * what un-strands an app that crashed while pinned.
 *
 * Full screen is the exception: it pins on entry and calls [unpin] on exit, and
 * its exit is a button that has to be held.
 */
object LockMode {

    enum class Action { PIN, UNPIN, NONE }

    /**
     * What a cold start must do, given the preference and the system's current
     * lock-task [mode] (an [ActivityManager] `LOCK_TASK_MODE_*` constant).
     *
     * Only *screen pinning* is ever released: `LOCKED` means a device owner is
     * running a kiosk, which is not ours to undo.
     */
    fun decide(wanted: Boolean, mode: Int): Action = when {
        wanted && mode == ActivityManager.LOCK_TASK_MODE_NONE -> Action.PIN
        !wanted && mode == ActivityManager.LOCK_TASK_MODE_PINNED -> Action.UNPIN
        else -> Action.NONE
    }

    private fun mode(activity: Activity): Int {
        val manager = activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return manager.lockTaskModeState
    }

    /** Asks the system to pin the app; a no-op if it already is. */
    fun pin(activity: Activity) {
        if (decide(wanted = true, mode = mode(activity)) == Action.PIN) start(activity)
    }

    /** Brings the pin in line with the preference when the app starts fresh. */
    fun onColdStart(activity: Activity, wanted: Boolean) {
        when (decide(wanted, mode(activity))) {
            Action.PIN -> start(activity)
            Action.UNPIN -> unpin(activity)
            Action.NONE -> Unit
        }
    }

    /** Releases our own pin; a device owner's kiosk lock stays. */
    fun unpin(activity: Activity) {
        if (decide(wanted = false, mode = mode(activity)) != Action.UNPIN) return
        runCatching { activity.stopLockTask() }
            .onFailure { Log.w(TAG, "Could not unpin", it) }
    }

    // startLockTask throws while the activity is not in a state to be pinned
    // (finishing, or mid-transition); losing a pin is better than a crash.
    private fun start(activity: Activity) {
        runCatching { activity.startLockTask() }
            .onFailure { Log.w(TAG, "Could not pin", it) }
    }

    private const val TAG = "LockMode"
}
