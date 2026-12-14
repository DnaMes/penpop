// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)

package com.erdlabs.penpop.canvas

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import android.graphics.Color
import com.erdlabs.penpop.tools.ToolKind
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The text tool (#4), through the real view: a tap is reported in view
 * coordinates and draws nothing, and a committed word lands in TEXT where the
 * view point was, as one undo step.
 *
 * Font shapes are not asserted: they differ per device. Where ink landed is.
 */
@RunWith(AndroidJUnit4::class)
class TextToolOnDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var view: DrawingView
    private var gestureDownTime = 0L

    @Before
    fun setUp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        view = findDrawingView()
        // These tests drive view coordinates as document coordinates, which
        // holds only at a 1:1 fit: switch the paper margin (#42) off.
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .runOnMainSync { view.paperMarginDp = 0f }
        instrumentation.waitForIdleSync()
        SystemClock.sleep(300)
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height) }
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    // A drawing has no TEXT layer until a word is written: read blank until then,
    // rather than creating the layer as a side effect of looking.
    private fun paintPixels(): IntArray = onMainResult {
        val d = view.drawing
        d.layerOfOrNull(LayerRole.TEXT)?.let { d.readPixels(it) } ?: IntArray(d.width * d.height)
    }

    private fun linePixels(): IntArray = onMainResult {
        view.drawing.readPixels(view.drawing.layerOf(LayerRole.LINE))
    }

    @Test
    fun aTapWithTheTextToolIsReportedAndDrawsNothing() {
        var reported: Pair<Float, Float>? = null
        onMain {
            view.onTextTap = { x, y -> reported = x to y }
            view.tool = ToolKind.TEXT
        }
        val before = paintPixels().contentHashCode()

        tap(300, 400)

        assertThat(reported).isNotNull()
        assertThat(reported!!.first).isWithin(1.5f).of(300f)
        assertThat(reported!!.second).isWithin(1.5f).of(400f)
        assertThat(paintPixels().contentHashCode()).isEqualTo(before)
    }

    @Test
    fun aCommittedWordLandsInTextAtTheViewPointAndUndoesAsOneStep() {
        onMain { view.commitText("Anna", 200f, 300f, 40f, Color.BLACK) }
        SystemClock.sleep(500)
        instrumentation.waitForIdleSync()

        val w = view.width
        val paint = paintPixels()
        val ink = { x: Int, y: Int -> Color.alpha(paint[y * w + x]) != 0 }
        val inkRows = (0 until view.height).filter { y -> (0 until w).any { x -> ink(x, y) } }

        assertThat(inkRows).isNotEmpty()
        // The word starts at the tapped x and sits on the tapped baseline: some
        // ink just above it, none well below.
        assertThat((190 until 700).any { x -> (230 until 300).any { y -> ink(x, y) } }).isTrue()
        assertThat((0 until w).any { x -> (330 until view.height).any { y -> ink(x, y) } }).isFalse()
        assertThat(linePixels().count { Color.alpha(it) != 0 }).isEqualTo(0)

        onMain { view.undo() }
        assertThat(paintPixels().count { Color.alpha(it) != 0 }).isEqualTo(0)
    }

    private fun tap(x: Int, y: Int) {
        onMain {
            dispatch(event(MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat()))
            dispatch(event(MotionEvent.ACTION_UP, x.toFloat(), y.toFloat()))
        }
    }

    private fun onMain(block: () -> Unit) {
        instrumentation.runOnMainSync(block)
        instrumentation.waitForIdleSync()
    }

    private fun <T> onMainResult(block: () -> T): T {
        var result: T? = null
        onMain { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun findDrawingView(): DrawingView {
        repeat(60) {
            var found: DrawingView? = null
            scenario.onActivity { activity -> found = findDrawingView(activity.window.decorView) }
            found?.let { return it }
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        error("MainActivity did not compose a DrawingView")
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

    private fun dispatch(event: MotionEvent) {
        view.onTouchEvent(event)
        event.recycle()
    }

    private fun event(action: Int, x: Float, y: Float): MotionEvent {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) gestureDownTime = now
        val properties = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_STYLUS
            },
        )
        val coordinates = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = 1f
                size = 1f
            },
        )
        return MotionEvent.obtain(
            gestureDownTime, now, action, 1, properties, coordinates,
            0, 0, 1f, 1f, 0, 0, 0, 0,
        ).apply { source = InputDevice.SOURCE_STYLUS }
    }
}
