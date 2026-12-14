// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.canvas.DrawingView
import com.erdlabs.penpop.persistence.AppPreferences
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The stored smoothing level has to reach the canvas.
 *
 * It did not. `MainActivity` seeded `stabilizationLevel` from a literal `0.5f`
 * while the settings screen wrote `AppPreferences.stabilisation`, so moving the
 * slider was remembered and then ignored on the next launch — a control that
 * looks like it works and does not, which is worse than an absent one.
 *
 * A unit test cannot catch this: the defect is in the wiring between a
 * preference and a view, and both halves were individually correct.
 */
@RunWith(AndroidJUnit4::class)
class StabilisationSettingOnDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = AppPreferences(ApplicationProvider.getApplicationContext())
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun startClean() {
        scenario?.close()
        scenario = null
        prefs.stabilisation = DEFAULT
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        prefs.stabilisation = DEFAULT
    }

    @Test
    fun the_view_starts_at_the_stored_smoothing_level() {
        prefs.stabilisation = STORED

        assertThat(launchAndFindView().stabilizationLevel).isWithin(TOLERANCE).of(STORED)
    }

    @Test
    fun a_different_stored_level_reaches_the_view_too() {
        // The counterpart, so the first cannot pass by the view happening to
        // sit at that value for an unrelated reason.
        prefs.stabilisation = OTHER

        assertThat(launchAndFindView().stabilizationLevel).isWithin(TOLERANCE).of(OTHER)
    }

    private fun launchAndFindView(): DrawingView {
        val launched = ActivityScenario.launch(MainActivity::class.java)
        scenario = launched
        repeat(60) {
            var found: DrawingView? = null
            launched.onActivity { found = findDrawingView(it.window.decorView) }
            found?.let {
                instrumentation.waitForIdleSync()
                return it
            }
            instrumentation.waitForIdleSync()
            Thread.sleep(POLL_MS)
        }
        error("DrawingView never appeared")
    }

    private fun findDrawingView(view: View): DrawingView? = when (view) {
        is DrawingView -> view
        is ViewGroup -> (0 until view.childCount)
            .firstNotNullOfOrNull { findDrawingView(view.getChildAt(it)) }
        else -> null
    }

    private companion object {
        const val DEFAULT = 0.5f
        const val STORED = 0.9f
        const val OTHER = 0.1f
        const val TOLERANCE = 0.001f
        const val POLL_MS = 50L
    }
}
