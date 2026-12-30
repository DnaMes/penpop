// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.app.Application
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.persistence.AppPreferences
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController

/**
 * The splash's own decisions. Timing on a real device is in `SplashOnDeviceTest`;
 * the plan itself is in `LaunchPlanTest`. Here: reduce-motion skips, and the
 * erdlabs intro is used up when it starts.
 */
@RunWith(RobolectricTestRunner::class)
class SplashActivityTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun freshInstall() {
        AppPreferences(app).resetToDefaults()
        AppPreferences(app).erdlabsIntroShown = false
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    private fun launch(): ActivityController<SplashActivity> =
        Robolectric.buildActivity(SplashActivity::class.java).create().start().resume()

    @Test
    fun withSystemAnimationsRemoved_theSplashFinishesAtOnce() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

        val controller = launch()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(controller.get().isFinishing).isTrue()
    }

    @Test
    fun withSystemAnimationsRemoved_theIntroIsNotUsedUp() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

        launch()
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(AppPreferences(app).erdlabsIntroShown).isFalse()
    }

    @Test
    fun theFirstStartUsesUpTheIntroOnceItStarts() {
        // Checked before any frame runs: the skip decision is made in onCreate. After
        // frames, Robolectric's animators may finish the whole chain at once, so the
        // timing itself is checked on a device (SplashOnDeviceTest), not here.
        val controller = launch()
        assertThat(controller.get().isFinishing).isFalse()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        assertThat(AppPreferences(app).erdlabsIntroShown).isTrue()
    }

    @Test
    fun aLaterStartStillShowsThePenPopLogoRatherThanFinishingAtOnce() {
        AppPreferences(app).erdlabsIntroShown = true

        val controller = launch()

        assertThat(controller.get().isFinishing).isFalse()
        assertThat(AppPreferences(app).erdlabsIntroShown).isTrue()
    }

    /**
     * The launcher can start the splash on top of a running app (its intent differs
     * from the one the task was started with). Playing it there put a second
     * drawing screen over the first, which looked like a restart (issue #12).
     */
    @Test
    fun `on top of a running app the splash steps aside and starts nothing`() {
        val controller = org.robolectric.Robolectric.buildActivity(SplashActivity::class.java)
        org.robolectric.Shadows.shadowOf(controller.get()).setIsTaskRoot(false)
        controller.create()
        assertThat(controller.get().isFinishing).isTrue()
        assertThat(org.robolectric.Shadows.shadowOf(controller.get()).nextStartedActivity).isNull()
    }
}
