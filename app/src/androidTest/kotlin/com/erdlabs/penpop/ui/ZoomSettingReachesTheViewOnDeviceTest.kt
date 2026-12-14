// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.os.SystemClock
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
 * The zoom setting has to reach the real view, not just the preferences file.
 *
 * `ZoomDisabledOnDeviceTest` already proves the guard inside [DrawingView]
 * works when the flag is set by hand. What it cannot prove is the wiring: that
 * the switch in settings, which writes only to [AppPreferences], actually
 * arrives at the view the child is touching. Those are separate failures — a
 * preference that is written and never read looks identical to a working
 * setting from the file's point of view.
 *
 * This is written from measured behaviour: toggling the switch off on the test
 * emulator turned five unrelated zoom tests red, because they launch the real
 * activity and it had genuinely started with zoom disabled. That was the
 * wiring working. This test pins it deliberately instead of by accident.
 */
@RunWith(AndroidJUnit4::class)
class ZoomSettingReachesTheViewOnDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs =
        AppPreferences(ApplicationProvider.getApplicationContext())
    private var scenario: ActivityScenario<MainActivity>? = null

    /**
     * Start from a known state rather than inheriting one.
     *
     * The view reads `zoomEnabled` when it is created, so a MainActivity left
     * alive by an earlier test can be reused with the previous test's value
     * still in it. Closing any survivor here — not only in tearDown — is what
     * makes these two independent of the order they run in. Observed as a
     * failure that moved between tests from run to run; see issue #12.
     */
    @Before
    fun startClean() {
        scenario?.close()
        scenario = null
        prefs.zoomEnabled = true
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        // Leave the flag at its default: the other on-device zoom tests launch
        // the same activity and would read whatever is left behind here.
        prefs.zoomEnabled = true
    }

    @Test
    fun the_view_starts_with_zoom_off_when_the_setting_is_off() {
        prefs.zoomEnabled = false

        assertThat(launchAndFindView().zoomEnabled).isFalse()
    }

    @Test
    fun the_view_starts_with_zoom_on_when_the_setting_is_on() {
        prefs.zoomEnabled = true

        assertThat(launchAndFindView().zoomEnabled).isTrue()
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
            SystemClock.sleep(100)
        }
        error("DrawingView never appeared")
    }

    private fun findDrawingView(root: View): DrawingView? {
        if (root is DrawingView) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findDrawingView(root.getChildAt(index))?.let { return it }
            }
        }
        return null
    }
}
