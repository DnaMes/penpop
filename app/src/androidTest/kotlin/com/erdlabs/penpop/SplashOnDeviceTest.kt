// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.app.Instrumentation
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.erdlabs.penpop.persistence.AppPreferences
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The start sequence: erdlabs (once per install), then PenPop on every start,
 * each fading in and out, then the drawing screen. These pin what a regression
 * would break quietly: the sequence has to END in the app, erdlabs must play
 * only the first time, and a tap has to skip it.
 */
@RunWith(AndroidJUnit4::class)
class SplashOnDeviceTest {

    // The sequence plays nothing with animations off, which is how the CI
    // emulator runs; these tests are about the sequence, so they turn it on.
    @get:Rule val animations = AnimationScaleRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun monitorForMain(): Instrumentation.ActivityMonitor =
        instrumentation.addMonitor(MainActivity::class.java.name, null, false)

    private fun setIntroShown(shown: Boolean) {
        AppPreferences(instrumentation.targetContext).erdlabsIntroShown = shown
    }

    @Test
    fun theFirstSequenceEndsInTheDrawingScreenAndUsesUpTheIntro() {
        setIntroShown(false)
        val monitor = monitorForMain()
        val started = System.currentTimeMillis()
        ActivityScenario.launch<SplashActivity>(Intent(instrumentation.targetContext, SplashActivity::class.java))

        val main = monitor.waitForActivityWithTimeout(10_000)
        val elapsed = System.currentTimeMillis() - started

        assertThat(main).isNotNull()
        // About 4.4 s of animation (3.0 erdlabs + 1.4 PenPop; the app starts at
        // the PenPop fade-out, about 4.0 s in); far less would mean a step was
        // skipped, far more that the app hangs behind the splash.
        assertThat(elapsed).isAtLeast(3_800)
        assertThat(elapsed).isAtMost(9_000)
        assertThat(AppPreferences(instrumentation.targetContext).erdlabsIntroShown).isTrue()
        main?.finish()
    }

    @Test
    fun laterStartsPlayOnlyThePenPopLogo() {
        setIntroShown(true)
        val monitor = monitorForMain()
        val started = System.currentTimeMillis()
        ActivityScenario.launch<SplashActivity>(Intent(instrumentation.targetContext, SplashActivity::class.java))

        val main = monitor.waitForActivityWithTimeout(10_000)
        val elapsed = System.currentTimeMillis() - started

        assertThat(main).isNotNull()
        // The app starts at the PenPop fade-out: about 1.0 s, never the 3 s+ of erdlabs.
        assertThat(elapsed).isAtLeast(700)
        assertThat(elapsed).isAtMost(2_800)
        main?.finish()
    }

    @Test
    fun aTapSkipsStraightToTheDrawingScreen() {
        setIntroShown(false)
        val monitor = monitorForMain()
        val scenario = ActivityScenario.launch<SplashActivity>(
            Intent(instrumentation.targetContext, SplashActivity::class.java),
        )
        // Let the first mark start fading in, then tap the root.
        Thread.sleep(700)
        val started = System.currentTimeMillis()
        var tapped = false
        scenario.onActivity { activity ->
            tapped = findClickable(activity.window.decorView)?.performClick() == true
        }
        assertThat(tapped).isTrue()

        val main = monitor.waitForActivityWithTimeout(5_000)

        assertThat(main).isNotNull()
        // Without the skip the app arrives about 3.3 s after this point (it starts
        // about 4.0 s into the sequence, and the tap is 0.7 s in); skipping has to
        // beat that clearly.
        assertThat(System.currentTimeMillis() - started).isAtMost(1_800)
        main?.finish()
    }

    private fun findClickable(root: View): View? {
        if (root.isClickable) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) findClickable(root.getChildAt(i))?.let { return it }
        return null
    }
}
