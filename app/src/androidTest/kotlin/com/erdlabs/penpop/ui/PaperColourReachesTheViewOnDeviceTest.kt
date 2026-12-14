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
import com.erdlabs.penpop.persistence.PaperColour
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The stored paper colour has to reach the canvas.
 *
 * It did not. The setting was written by the settings screen and read back
 * correctly, while three separate places kept painting white from a constant:
 * the canvas background, the eraser — which rubs out by painting paper colour
 * rather than by clearing — and the exporter. Choosing cream changed nothing
 * on screen, which is the third setting in issue #11 with that shape.
 *
 * A unit test cannot catch this: both halves, the preference and the view,
 * were individually correct. Only the wiring between them was missing.
 *
 * What the setting *means* narrowed in #14. It now decides the paper a NEW
 * drawing starts on — [DrawingView.newDrawingPaper] — while an existing
 * drawing keeps its own, carried in the file. So these assert the seed rather
 * than [DrawingView.paperColour]: the view opens a restored drawing at launch,
 * and that drawing's paper is correctly what wins there.
 */
@RunWith(AndroidJUnit4::class)
class PaperColourReachesTheViewOnDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = AppPreferences(ApplicationProvider.getApplicationContext())
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun startClean() {
        // A surviving activity from an earlier test is reused with whatever
        // preferences it launched with, which made this suite flaky before.
        scenario?.close()
        scenario = null
        prefs.paperColour = PaperColour.WHITE
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        prefs.paperColour = PaperColour.WHITE
    }

    @Test
    fun a_new_drawing_would_start_on_the_stored_paper() {
        prefs.paperColour = PaperColour.CREAM

        assertThat(launchAndFindView().newDrawingPaper).isEqualTo(PaperColour.CREAM.argb)
    }

    @Test
    fun a_different_stored_paper_reaches_the_view_too() {
        // The counterpart, so the first cannot pass by the view happening to
        // sit at that colour for an unrelated reason.
        prefs.paperColour = PaperColour.BLUE

        assertThat(launchAndFindView().newDrawingPaper).isEqualTo(PaperColour.BLUE.argb)
    }

    @Test
    fun white_is_still_the_default() {
        assertThat(launchAndFindView().newDrawingPaper).isEqualTo(PaperColour.WHITE.argb)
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
        const val POLL_MS = 50L
    }
}
