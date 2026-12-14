// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.R
import com.erdlabs.penpop.canvas.DrawingView
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.persistence.CurrentDrawing
import com.erdlabs.penpop.persistence.DrawingStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The floating "Back" pill that follows a large fill goes away with the picture
 * it belongs to (#6). It used to hide only on undo, on a tap and on the next
 * stroke, so it floated over a brand new page.
 */
@RunWith(AndroidJUnit4::class)
class FloodUndoPillOnDeviceTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val root = File(context.cacheDir, "undo-pill-test")
    private lateinit var currentBefore: String
    private var askBefore = true
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        root.deleteRecursively()
        root.mkdirs()
        // Never the app's own drawings: the activity is pointed at a scratch folder.
        currentBefore = CurrentDrawing(context).get()
        askBefore = AppPreferences(context).askModeOnStartup
        AppPreferences(context).askModeOnStartup = false
        CurrentDrawing(context).set("undo-pill")
        MainActivity.storeFactory = { DrawingStore(root) }
    }

    @After
    fun tearDown() {
        scenario?.close()
        MainActivity.storeFactory = { DrawingStore(it) }
        CurrentDrawing(context).set(currentBefore)
        AppPreferences(context).askModeOnStartup = askBefore
        root.deleteRecursively()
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

    @Test
    fun the_pill_is_gone_after_starting_a_new_picture() {
        // A saved page bigger than any view, so it can be told from the blank one.
        runBlocking { DrawingStore(root).save(Drawing.createKidMode(seededWidth, 300), "undo-pill") }
        assertThat(DrawingStore(root).exists("undo-pill")).isTrue()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        // The page is told apart from the blank placeholder by its size; once it
        // is on screen the load has finished (and has cleared the pill).
        val end = SystemClock.uptimeMillis() + 30_000
        while (SystemClock.uptimeMillis() < end && drawingView()?.drawing?.width != seededWidth) {
            SystemClock.sleep(50)
        }
        assertThat(drawingView()?.drawing?.width).isEqualTo(seededWidth)
        // The pill is cleared just after the swap, not with it.
        SystemClock.sleep(2000)
        val view = drawingView()!!
        compose.runOnUiThread { view.onLargeFillApplied?.invoke() }
        compose.waitForIdle()
        val undo = context.getString(R.string.topbar_undo)
        compose.onNodeWithText(undo).assertIsDisplayed()

        compose.onNodeWithContentDescription(context.getString(R.string.topbar_new)).performClick()
        // The new page is paired asynchronously, and pairing is what clears the pill.
        val goneBy = SystemClock.uptimeMillis() + 30_000
        while (SystemClock.uptimeMillis() < goneBy && compose.onAllNodesWithText(undo).fetchSemanticsNodes().isNotEmpty()) {
            SystemClock.sleep(100)
        }
        assertThat(compose.onAllNodesWithText(undo).fetchSemanticsNodes()).isEmpty()
    }

    /** Wider than any view, so reopening it cannot grow it and it is told from the blank page. */
    private val seededWidth get() = context.resources.displayMetrics.widthPixels + 200
}
