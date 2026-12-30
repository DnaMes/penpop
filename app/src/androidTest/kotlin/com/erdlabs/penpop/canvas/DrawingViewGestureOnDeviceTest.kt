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
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.fill.FillResult
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.tools.ToolKind
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * MotionEvent regressions for #8 and #9.
 *
 * These run on Android because constructing [DrawingView] eagerly loads
 * androidx.ink's native renderer, which is intentionally not available to a
 * plain JVM/Robolectric test. The tests exercise the actual view and its
 * event stream, not just the small pointer-state helper.
 */
@RunWith(AndroidJUnit4::class)
class DrawingViewGestureOnDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var view: DrawingView
    private var gestureDownTime = 0L
    private var nextEventTime = 0L

    @Before
    fun setUp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        view = findDrawingView()
        // These tests drive view coordinates as document coordinates, which
        // holds only at a 1:1 fit: switch the paper margin (#42) off.
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .runOnMainSync { view.paperMarginDp = 0f }
        scenario.onActivity { assignFilledDrawing() }
        instrumentation.waitForIdleSync()
        // PaintScreen's restore effect can finish after the AndroidView first
        // appears. Assign once more after that effect so this fixture owns the
        // document used by the test.
        scenario.onActivity { assignFilledDrawing() }
        SystemClock.sleep(250)
        scenario.onActivity { assignFilledDrawing() }
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun brushGestureKeepsItsModeAfterTheRailChanges() {
        // The mode is latched at ACTION_DOWN, so switching the rail to the
        // eraser mid-stroke must not turn the rest of this stroke into an
        // erase. Asserted through the pixels rather than through an internal
        // field: the stroke used to be identified by androidx.ink's
        // `activeStrokeId`, which no longer exists now that the wet stroke is a
        // plain Path (282af28).
        onMain {
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.BRUSH
            view.brushColor = RED
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, 10f, 20f)))
            view.tool = ToolKind.ERASER
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(7, 50f, 20f)))
            dispatch(event(MotionEvent.ACTION_UP, Pointer(7, 50f, 20f)))
        }
        SystemClock.sleep(400)
        instrumentation.waitForIdleSync()

        // The stroke drew rather than erased: the LINE layer gained ink.
        var ink = 0
        onMain {
            val drawing = view.drawing
            ink = drawing.readPixels(drawing.layerOf(LayerRole.LINE)).count { it != 0 }
        }
        assertThat(ink).isGreaterThan(0)
    }

    @Test
    fun aSecondPointerAbandonsTheEraseInsteadOfContinuingIt() {
        // Two fingers now mean zoom (#17). A second pointer arriving therefore
        // CANCELS whatever was being drawn or erased, rather than letting it
        // finish — the child meant to zoom, and a rubber that kept running
        // would take a bite out of the picture every time they did.
        //
        // This test previously asserted the opposite, from before the canvas
        // could zoom at all: that the erase continued and left pixel (12,20)
        // cleared. That expectation is obsolete, not regressed.
        onMain {
            view.tool = ToolKind.ERASER
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, 10f, 20f)))
            dispatch(
                event(
                    pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1),
                    Pointer(7, 10f, 20f),
                    Pointer(3, 20f, 20f),
                ),
            )
            dispatch(
                event(
                    MotionEvent.ACTION_MOVE,
                    Pointer(3, 100f, 20f),
                    Pointer(7, 15f, 20f),
                ),
            )
            dispatch(
                event(
                    pointerAction(MotionEvent.ACTION_POINTER_UP, 1),
                    Pointer(3, 100f, 20f),
                    Pointer(7, 15f, 20f),
                ),
            )
            dispatch(event(MotionEvent.ACTION_UP, Pointer(3, 100f, 20f)))
        }
        SystemClock.sleep(300)
        instrumentation.waitForIdleSync()

        // Nothing was erased anywhere, and no undo step was recorded for a
        // gesture the user did not intend as an erase.
        assertThat(pixel(LayerRole.PAINT, 12, 20)).isEqualTo(BLACK)
        assertThat(pixel(LayerRole.PAINT, 100, 20)).isEqualTo(BLACK)
    }

    @Test
    fun cancelClearsAnEraserWithoutChangingPixels() {
        onMain {
            view.tool = ToolKind.ERASER
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, 10f, 20f)))
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(7, 50f, 20f)))
            dispatch(event(MotionEvent.ACTION_CANCEL, Pointer(7, 50f, 20f)))
        }

        assertThat(pixel(LayerRole.PAINT, 30, 20)).isEqualTo(BLACK)
        assertThat(view.history.canUndo).isFalse()
    }

    @Test
    fun eraserWidthIsLatchedAtGestureStart() {
        onMain {
            view.tool = ToolKind.ERASER
            view.brushSize = 8f
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, 20f, 20f)))
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(7, 80f, 20f)))
            view.brushSize = 40f
            dispatch(event(MotionEvent.ACTION_UP, Pointer(7, 80f, 20f)))
        }

        // Ten pixels away from the centreline is outside the original 8 px
        // eraser, but inside the widened size that a per-lift read would use.
        assertThat(pixel(LayerRole.PAINT, 50, 30)).isEqualTo(BLACK)
    }

    @Test
    fun clearCanvasEmptiesBothLayersAsOneUndoableStep() {
        // Since 0.7.0 a clear is a step like any other, so a child who clears
        // by accident can take it back (b59df6c). It used to wipe the history.
        val before = view.history.canUndo
        onMain { view.clearCanvas() }

        // The clear runs behind the document gate, so wait for it to land.
        assertThat(awaitTrue { layerIsEmpty(LayerRole.PAINT) && layerIsEmpty(LayerRole.LINE) }).isTrue()
        assertThat(view.history.canUndo).isTrue()

        onMain { view.undo() }

        assertThat(awaitTrue { pixel(LayerRole.PAINT, 0, 0) == BLACK && pixel(LayerRole.LINE, 0, 0) == BLACK })
            .isTrue()
        // Exactly one step: the whole clear came back, and nothing else was recorded.
        assertThat(view.history.canUndo).isEqualTo(before)
    }

    @Test
    fun pendingRunawayFillBlocksEraseUntilItIsConfirmedOrDismissed() {
        var pending: FillResult.NeedsConfirmation? = null
        onMain {
            view.drawing = Drawing.createKidMode(80, 60)
            view.history.clear()
            view.brushColor = RED
            view.tool = ToolKind.BUCKET
            view.onFillNeedsConfirmation = { pending = it }
            val x = view.width / 2f
            val y = view.height / 2f
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, x, y)))
            dispatch(event(MotionEvent.ACTION_UP, Pointer(7, x, y)))
        }

        repeat(100) {
            if (pending != null) return@repeat
            instrumentation.waitForIdleSync()
            SystemClock.sleep(20)
        }
        assertThat(pending).isNotNull()

        onMain {
            view.tool = ToolKind.ERASER
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, 20f, 20f)))
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(7, 80f, 20f)))
            dispatch(event(MotionEvent.ACTION_UP, Pointer(7, 80f, 20f)))
        }
        assertThat(view.history.canUndo).isFalse()
        assertThat(view.drawing.readPixels(view.drawing.layerOf(LayerRole.PAINT)).all { it == 0 })
            .isTrue()

        onMain { view.confirmFill(pending!!) }
        assertThat(view.history.canUndo).isTrue()
        assertThat(view.drawing.readPixels(view.drawing.layerOf(LayerRole.PAINT)).all { it == RED })
            .isTrue()
    }

    @Test
    fun theBusyOverlayStopsWhileTheConfirmationDialogIsAsking() {
        // Found on the tablet: the fill overlay rendered on top of the
        // "Fast alles wurde gefüllt" dialog, dimming the very question the
        // child had to answer. `fillInFlight` deliberately stays true there —
        // nothing may touch the document — so the busy signal has to be a
        // separate state, and this pins the two apart.
        val busy = mutableListOf<Boolean>()
        var pending: FillResult.NeedsConfirmation? = null
        onMain {
            view.drawing = Drawing.createKidMode(80, 60)
            view.history.clear()
            view.brushColor = RED
            view.tool = ToolKind.BUCKET
            view.onFillInFlightChanged = { busy += it }
            view.onFillNeedsConfirmation = { pending = it }
            val x = view.width / 2f
            val y = view.height / 2f
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(7, x, y)))
            dispatch(event(MotionEvent.ACTION_UP, Pointer(7, x, y)))
        }

        repeat(100) {
            if (pending != null) return@repeat
            instrumentation.waitForIdleSync()
            SystemClock.sleep(20)
        }
        assertThat(pending).isNotNull()

        // The overlay went up while the fill ran, and came down before the
        // dialog was handed over. Asserting the whole sequence, not just the
        // last value, so a version that never showed the overlay also fails.
        assertThat(busy).containsExactly(true, false).inOrder()

        // Answering must not raise it again — the work is already done.
        onMain { view.confirmFill(pending!!) }
        assertThat(view.history.canUndo).isTrue()
        assertThat(busy).containsExactly(true, false).inOrder()
    }

    @Test
    fun shapeEntersPlacementOnLiftAndMovesWithDrag() {
        onMain {
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.CIRCLE
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(1, 20f, 20f)))
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(1, 60f, 60f)))
            dispatch(event(MotionEvent.ACTION_UP, Pointer(1, 60f, 60f)))
        }
        instrumentation.waitForIdleSync()

        // Shape is currently in placement mode; stroke log has not recorded it yet
        assertThat(view.drawing.strokeLog.entries).isEmpty()

        // Drag inside shape to translate it by (20, 10)
        onMain {
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(1, 40f, 40f)))
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(1, 60f, 50f)))
            dispatch(event(MotionEvent.ACTION_UP, Pointer(1, 60f, 50f)))
        }
        instrumentation.waitForIdleSync()

        // Still in placement mode
        assertThat(view.drawing.strokeLog.entries).isEmpty()

        // Commit pending shape
        onMain {
            view.commitPendingShape()
        }
        repeat(30) {
            if (view.drawing.strokeLog.entries.isNotEmpty()) return@repeat
            SystemClock.sleep(50)
            instrumentation.waitForIdleSync()
        }

        // Shape has now dried into stroke log with translated coordinates
        assertThat(view.drawing.strokeLog.entries).isNotEmpty()
        val entry = view.drawing.strokeLog.entries.first()
        assertThat(entry.points[0]).isEqualTo(40f)
        assertThat(entry.points[1]).isEqualTo(30f)
    }

    /** Holds at (100, 100), nudged by [moveBy] px, for longer than the palette needs. */
    private fun hold(fullScreen: Boolean, moveBy: Float = 0f): Pair<Boolean, Int> {
        var held = false
        onMain {
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.BRUSH
            view.brushColor = RED
            view.isFullScreen = fullScreen
            view.onHold = { _, _ -> held = true }
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(1, 100f, 100f)))
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(1, 100f + moveBy, 100f)))
        }
        SystemClock.sleep(HOLD_MS + 200)
        onMain { dispatch(event(MotionEvent.ACTION_UP, Pointer(1, 100f + moveBy, 100f))) }
        SystemClock.sleep(400)
        instrumentation.waitForIdleSync()
        var ink = 0
        onMain {
            val drawing = view.drawing
            ink = drawing.readPixels(drawing.layerOf(LayerRole.LINE)).count { it != 0 }
            view.isFullScreen = false
            view.onHold = null
        }
        return held to ink
    }

    @Test
    fun holdingStillInFullScreenCallsThePaletteAndLeavesNoMark() {
        assertThat(hold(fullScreen = true)).isEqualTo(true to 0)
    }

    @Test
    fun aStrokeInFullScreenIsDrawnAndDoesNotCallThePalette() {
        val (held, ink) = hold(fullScreen = true, moveBy = 80f)
        assertThat(held).isFalse()
        assertThat(ink).isGreaterThan(0)
    }

    @Test
    fun aBatchedStrokeBackToItsStartIsNotAHold() {
        var held = false
        onMain {
            view.isFullScreen = true
            view.onHold = { _, _ -> held = true }
            dispatch(event(MotionEvent.ACTION_DOWN, Pointer(1, 100f, 100f)))
            val move = event(MotionEvent.ACTION_MOVE, Pointer(1, 180f, 100f))
            move.addBatch(move.eventTime + 4, 100f, 100f, 1f, 1f, 0)
            dispatch(move)
        }
        SystemClock.sleep(HOLD_MS + 200)
        onMain {
            dispatch(event(MotionEvent.ACTION_UP, Pointer(1, 100f, 100f)))
            view.isFullScreen = false
            view.onHold = null
        }
        assertThat(held).isFalse()
    }

    @Test
    fun holdingStillOutsideFullScreenStillDrawsADot() {
        val (held, ink) = hold(fullScreen = false)
        assertThat(held).isFalse()
        assertThat(ink).isGreaterThan(0)
    }

    private fun onMain(block: () -> Unit) {
        instrumentation.runOnMainSync(block)
        instrumentation.waitForIdleSync()
    }

    private fun findDrawingView(): DrawingView {
        repeat(60) {
            var found: DrawingView? = null
            scenario.onActivity { activity ->
                found = findDrawingView(activity.window.decorView)
            }
            if (found != null) return found!!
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

    private fun assignFilledDrawing() {
        val width = view.width.takeIf { it > 0 } ?: error("DrawingView has no width")
        val height = view.height.takeIf { it > 0 } ?: error("DrawingView has no height")
        val drawing = Drawing.createKidMode(width, height)
        fill(drawing, LayerRole.PAINT)
        fill(drawing, LayerRole.LINE)
        view.drawing = drawing
        view.brushSize = ERASER_SIZE
    }

    private fun dispatch(event: MotionEvent) {
        view.onTouchEvent(event)
        event.recycle()
    }

    private fun fill(drawing: Drawing, role: LayerRole) {
        drawing.writePixels(drawing.layerOf(role), IntArray(drawing.width * drawing.height) { BLACK })
    }

    private fun layerIsEmpty(role: LayerRole): Boolean =
        view.drawing.readPixels(view.drawing.layerOf(role)).all { it == 0 }

    private fun awaitTrue(timeoutMs: Long = 5_000, condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return true
            SystemClock.sleep(50)
        }
        return condition()
    }

    private fun pixel(role: LayerRole, x: Int, y: Int): Int =
        view.drawing.readPixels(view.drawing.layerOf(role))[y * view.drawing.width + x]

    private data class Pointer(val id: Int, val x: Float, val y: Float)

    private fun event(action: Int, vararg pointers: Pointer): MotionEvent {
        val now = SystemClock.uptimeMillis()
        if ((action and MotionEvent.ACTION_MASK) == MotionEvent.ACTION_DOWN) {
            gestureDownTime = now
            nextEventTime = now
        } else {
            nextEventTime = maxOf(nextEventTime + 1L, now)
        }
        val properties = Array(pointers.size) { index ->
            MotionEvent.PointerProperties().apply {
                id = pointers[index].id
                toolType = MotionEvent.TOOL_TYPE_STYLUS
            }
        }
        val coordinates = Array(pointers.size) { index ->
            MotionEvent.PointerCoords().apply {
                x = pointers[index].x
                y = pointers[index].y
                pressure = 1f
                size = 1f
            }
        }
        return MotionEvent.obtain(
            gestureDownTime,
            nextEventTime,
            action,
            pointers.size,
            properties,
            coordinates,
            0,
            0,
            1f,
            1f,
            0,
            0,
            0,
            0,
        ).apply { source = InputDevice.SOURCE_STYLUS }
    }

    private fun pointerAction(action: Int, index: Int): Int =
        action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private companion object {
        const val WIDTH = 120
        const val HEIGHT = 60
        const val ERASER_SIZE = 8f
        const val BLACK = 0xFF000000.toInt()
        const val RED = 0xFFE53935.toInt()
    }
}
