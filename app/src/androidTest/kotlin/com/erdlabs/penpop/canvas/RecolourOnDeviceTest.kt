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
 * Swapping a colour after the fact (#21), driven through the real view.
 *
 * Unit tests never construct a [DrawingView], so they cannot see the part that
 * matters here: that a tap reaches the tool, that it recolours the layer the
 * tap landed on rather than the one underneath, and that the result is one step
 * of Back. The recolour runs off the main thread behind the document gate, so
 * each assertion waits for it rather than assuming it finished.
 */
@RunWith(AndroidJUnit4::class)
class RecolourOnDeviceTest {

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
        onMain { assignDrawing() }
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun aTapOnAnOutlineRecoloursOnlyThatPatch() {
        // #33: the swap is scoped to the connected patch under the tap. The two
        // outline pixels here are 140 px apart with paper between them — two
        // separate things of the same colour — so only the tapped one changes.
        // This test asserted the opposite until the behaviour was changed on
        // a maintainer's request; a black house must not turn red because the
        // black flower beside it was tapped.
        onMain {
            view.tool = ToolKind.RECOLOUR
            view.brushColor = NEW_COLOUR
        }

        tap(LINE_X, LINE_Y)
        awaitRecolour { pixel(LayerRole.LINE, LINE_X, LINE_Y) == NEW_COLOUR }

        assertThat(pixel(LayerRole.LINE, LINE_X, LINE_Y)).isEqualTo(NEW_COLOUR)
        assertThat(pixel(LayerRole.LINE, FAR_LINE_X, LINE_Y)).isEqualTo(LINE_COLOUR)
    }

    @Test
    fun aTapOnAnOutlineLeavesTheColourUnderneathAlone() {
        onMain {
            view.tool = ToolKind.RECOLOUR
            view.brushColor = NEW_COLOUR
        }

        tap(LINE_X, LINE_Y)
        awaitRecolour { pixel(LayerRole.LINE, LINE_X, LINE_Y) == NEW_COLOUR }

        assertThat(pixel(LayerRole.PAINT, LINE_X, LINE_Y)).isEqualTo(PAINT_COLOUR)
    }

    @Test
    fun aTapOnAFilledAreaRecoloursThePaintLayer() {
        onMain {
            view.tool = ToolKind.RECOLOUR
            view.brushColor = NEW_COLOUR
        }

        tap(PAINT_X, PAINT_Y)
        awaitRecolour { pixel(LayerRole.PAINT, PAINT_X, PAINT_Y) == NEW_COLOUR }

        assertThat(pixel(LayerRole.PAINT, PAINT_X, PAINT_Y)).isEqualTo(NEW_COLOUR)
        assertThat(pixel(LayerRole.LINE, LINE_X, LINE_Y)).isEqualTo(LINE_COLOUR)
    }

    @Test
    fun oneTapIsOneStepOfBack() {
        onMain {
            view.tool = ToolKind.RECOLOUR
            view.brushColor = NEW_COLOUR
        }

        tap(LINE_X, LINE_Y)
        awaitRecolour { pixel(LayerRole.LINE, LINE_X, LINE_Y) == NEW_COLOUR }

        // The pixel is written before the recolour has finished: the view drops an
        // undo while it still counts the recolour as in flight, as it does for a
        // fill. A fast device has finished by now; a slow emulator has not.
        awaitRecolour { onMainResult { view.canChangeDocument() } }
        onMain { view.undo() }
        // Undo runs behind the document gate, like the recolour: wait for it.
        awaitRecolour { pixel(LayerRole.LINE, LINE_X, LINE_Y) == LINE_COLOUR }
        assertThat(pixel(LayerRole.LINE, LINE_X, LINE_Y)).isEqualTo(LINE_COLOUR)
        assertThat(pixel(LayerRole.LINE, FAR_LINE_X, LINE_Y)).isEqualTo(LINE_COLOUR)
    }

    @Test
    fun aTapOnBarePaperChangesNothing() {
        val before = onMainResult {
            val d = view.drawing
            d.readPixels(d.layerOf(LayerRole.PAINT)).contentHashCode() xor
                d.readPixels(d.layerOf(LayerRole.LINE)).contentHashCode()
        }
        onMain {
            view.tool = ToolKind.RECOLOUR
            view.brushColor = NEW_COLOUR
        }

        tap(BARE_X, BARE_Y)
        SystemClock.sleep(300)
        instrumentation.waitForIdleSync()

        val after = onMainResult {
            val d = view.drawing
            d.readPixels(d.layerOf(LayerRole.PAINT)).contentHashCode() xor
                d.readPixels(d.layerOf(LayerRole.LINE)).contentHashCode()
        }
        assertThat(after).isEqualTo(before)
    }

    private fun assignDrawing() {
        val drawing = Drawing.createKidMode(view.width, view.height)
        val line = drawing.layerOf(LayerRole.LINE).bitmap
        line.setPixel(LINE_X, LINE_Y, LINE_COLOUR)
        line.setPixel(FAR_LINE_X, LINE_Y, LINE_COLOUR)
        // Paint beneath the outline as well, so recolouring the line cannot be
        // confused with recolouring whatever sits under it.
        drawing.layerOf(LayerRole.PAINT).bitmap.setPixel(LINE_X, LINE_Y, PAINT_COLOUR)
        drawing.layerOf(LayerRole.PAINT).bitmap.setPixel(PAINT_X, PAINT_Y, PAINT_COLOUR)
        view.drawing = drawing
    }

    private fun pixel(role: LayerRole, x: Int, y: Int): Int =
        onMainResult { view.drawing.layerOf(role).bitmap.getPixel(x, y) }

    /** The tool runs on a background dispatcher; poll rather than guess a delay. */
    private fun awaitRecolour(done: () -> Boolean) {
        repeat(50) {
            if (done()) return
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        error("the recolour did not land within five seconds")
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
        const val LINE_X = 120
        const val FAR_LINE_X = 260
        const val LINE_Y = 60
        const val PAINT_X = 60
        const val PAINT_Y = 60
        const val BARE_X = 200
        const val BARE_Y = 200
        val LINE_COLOUR = 0xFF000000.toInt()
        val PAINT_COLOUR = 0xFF1E88E5.toInt()
        val NEW_COLOUR = 0xFFE53935.toInt()
    }
}
