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
import com.erdlabs.penpop.tools.ToolKind
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The eyedropper (#15), driven through the real view and the real activity
 * wiring. Unit tests never construct a [DrawingView], and the interesting part
 * here is that a tap reaches a colour the whole app then draws with.
 */
@RunWith(AndroidJUnit4::class)
class EyedropperOnDeviceTest {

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
        // The restore effect can finish after the view first appears, so give
        // the fixture the last word, as the gesture tests do.
        instrumentation.waitForIdleSync()
        SystemClock.sleep(300)
        onMain { assignDrawing() }
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun aTapOnPaintPicksThePaintColour() {
        onMain { view.tool = ToolKind.EYEDROPPER }

        tap(PAINT_X, PAINT_Y)

        assertThat(view.brushColor).isEqualTo(PAINT_COLOUR)
    }

    @Test
    fun aTapOnAnOutlinePicksTheOutlineNotThePaperBehindIt() {
        onMain { view.tool = ToolKind.EYEDROPPER }

        tap(LINE_X, LINE_Y)

        assertThat(view.brushColor).isEqualTo(LINE_COLOUR)
    }

    @Test
    fun aTapOnBarePaperPicksThePaper() {
        onMain { view.tool = ToolKind.EYEDROPPER }

        tap(BARE_X, BARE_Y)

        assertThat(view.brushColor).isEqualTo(view.drawing.paper)
    }

    @Test
    fun theViewHandsBackToTheBrushAfterOneTap() {
        onMain { view.tool = ToolKind.EYEDROPPER }

        tap(PAINT_X, PAINT_Y)

        assertThat(view.tool).isEqualTo(ToolKind.BRUSH)
    }

    @Test
    fun pickingChangesNothingInTheDrawing() {
        val before = onMainResult {
            val d = view.drawing
            d.readPixels(d.layerOf(LayerRole.PAINT)).contentHashCode() xor
                d.readPixels(d.layerOf(LayerRole.LINE)).contentHashCode()
        }
        onMain { view.tool = ToolKind.EYEDROPPER }

        tap(PAINT_X, PAINT_Y)

        val after = onMainResult {
            val d = view.drawing
            d.readPixels(d.layerOf(LayerRole.PAINT)).contentHashCode() xor
                d.readPixels(d.layerOf(LayerRole.LINE)).contentHashCode()
        }
        assertThat(after).isEqualTo(before)
    }

    private fun assignDrawing() {
        val drawing = Drawing.createKidMode(view.width, view.height)
        drawing.layerOf(LayerRole.PAINT).bitmap.setPixel(PAINT_X, PAINT_Y, PAINT_COLOUR)
        // Paint beneath the line as well, so a naive single-layer read of PAINT
        // would return the wrong answer at this point.
        drawing.layerOf(LayerRole.PAINT).bitmap.setPixel(LINE_X, LINE_Y, PAINT_COLOUR)
        drawing.layerOf(LayerRole.LINE).bitmap.setPixel(LINE_X, LINE_Y, LINE_COLOUR)
        view.drawing = drawing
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

    private companion object {
        const val PAINT_X = 60
        const val PAINT_Y = 60
        const val LINE_X = 120
        const val LINE_Y = 60
        const val BARE_X = 200
        const val BARE_Y = 200
        val PAINT_COLOUR = 0xFFE53935.toInt()
        val LINE_COLOUR = 0xFF1E88E5.toInt()
    }
}
