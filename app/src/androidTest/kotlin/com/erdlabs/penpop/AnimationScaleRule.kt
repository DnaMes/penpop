// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Sets the system's animator scale for one test and puts the old value back.
 *
 * The launch sequence deliberately plays nothing when animations are off, so a
 * test of the sequence cannot run on an emulator started with them disabled
 * (the CI job does that to keep its UI tests steady). The shell command is the
 * same one a person would type, run with the instrumentation's shell rights.
 */
class AnimationScaleRule(private val scale: String = "1") : TestWatcher() {

    private var before: String? = null

    private fun shell(command: String): String {
        val fd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use { it.readText() }
    }

    override fun starting(description: Description) {
        before = shell("settings get global $KEY").trim()
        shell("settings put global $KEY $scale")
    }

    override fun finished(description: Description) {
        val old = before
        if (old == null || old == "null" || old.isEmpty()) shell("settings delete global $KEY")
        else shell("settings put global $KEY $old")
    }

    private companion object {
        const val KEY = "animator_duration_scale"
    }
}
