// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.canvas.DrawingView
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Reopening a saved drawing must not change the size of its paper (#5).
 *
 * A new drawing is sized to the view (the window only when the menus step aside
 * while drawing). The reload path grew every opened drawing to the full display
 * width instead, so a picture filled to the paper edge came back with a blank,
 * unfilled strip along the right side. Only the activity wires both halves.
 */
@RunWith(AndroidJUnit4::class)
class ReopenKeepsPaperSizeOnDeviceTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val root = File(context.cacheDir, "reopen-size-test")
    private lateinit var currentBefore: String
    private lateinit var modeBefore: Pair<Boolean, Boolean>
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        root.deleteRecursively()
        root.mkdirs()
        // Never the app's own drawings: the activity is pointed at a scratch folder.
        currentBefore = CurrentDrawing(context).get()
        val prefs = AppPreferences(context)
        modeBefore = prefs.askModeOnStartup to prefs.hideMenusWhileDrawing
        prefs.askModeOnStartup = false
        prefs.hideMenusWhileDrawing = false
        CurrentDrawing(context).set("reopen-size")
        MainActivity.storeFactory = { DrawingStore(root) }
    }

    @After
    fun tearDown() {
        scenario?.close()
        MainActivity.storeFactory = { DrawingStore(it) }
        CurrentDrawing(context).set(currentBefore)
        AppPreferences(context).apply {
            askModeOnStartup = modeBefore.first
            hideMenusWhileDrawing = modeBefore.second
        }
        root.deleteRecursively()
    }

    private fun until(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return true
            SystemClock.sleep(50)
        }
        return condition()
    }

    private fun drawingView(): DrawingView? {
        var found: DrawingView? = null
        scenario!!.onActivity { found = find(it.window.decorView) }
        return found
    }

    private fun find(v: View): DrawingView? = when (v) {
        is DrawingView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    private fun paperWidth(): Int {
        var width = 0
        scenario!!.onActivity { activity -> width = find(activity.window.decorView)?.drawing?.width ?: 0 }
        return width
    }

    @Test
    fun a_reopened_drawing_keeps_the_width_it_was_made_at() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        // The blank page is made at the view's own width once the view is laid out.
        assertThat(until(10_000) { drawingView()?.let { it.width > 0 && it.drawing.width == it.width } == true })
            .isTrue()
        // Let the first load finish before it is saved.
        SystemClock.sleep(1500)
        val madeAt = paperWidth()
        scenario!!.moveToState(Lifecycle.State.STARTED) // onPause saves
        assertThat(until(10_000) { DrawingStore(root).exists("reopen-size") }).isTrue()
        scenario!!.close()

        scenario = ActivityScenario.launch(MainActivity::class.java)
        assertThat(until(10_000) { paperWidth() > 0 }).isTrue()
        // The reload replaces the placeholder asynchronously; give it time to land.
        SystemClock.sleep(2000)

        assertThat(paperWidth()).isEqualTo(madeAt)
    }
}
