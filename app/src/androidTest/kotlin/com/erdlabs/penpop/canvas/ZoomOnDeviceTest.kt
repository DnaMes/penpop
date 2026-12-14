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
 * Two-finger zoom, driven through the real view's MotionEvent stream (#17).
 *
 * On device rather than on the JVM because the gesture only exists as a
 * sequence of multi-pointer [MotionEvent]s through [DrawingView.onTouchEvent] —
 * [Viewport] and [PinchTracker] are unit-tested separately, and what these
 * tests add is that the view actually routes two fingers into them instead of
 * treating the second finger as a stroke.
 *
 * `adb shell sendevent` cannot stand in for this: the touchscreen node is
 * `root:input` under SELinux and a production build refuses `adb root`, so
 * synthetic multitouch from the shell is not available on this tablet at all.
 */
@RunWith(AndroidJUnit4::class)
class ZoomOnDeviceTest {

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
        instrumentation.waitForIdleSync()
        SystemClock.sleep(250)
        onMain { view.resetZoom() }
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun twoFingersSpreadingApartZoomIn() {
        val before = zoomPercent()
        assertThat(before).isEqualTo(100)

        pinchOut()

        assertThat(zoomPercent()).isGreaterThan(before)
    }

    @Test
    fun resetZoomReturnsToTheWholePicture() {
        pinchOut()
        assertThat(zoomPercent()).isGreaterThan(100)

        onMain { view.resetZoom() }

        assertThat(zoomPercent()).isEqualTo(100)
    }

    @Test
    fun zoomedInTheLinesAreRenderedSharpFromTheLogAndAZoomedOutViewDropsThem() {
        // Issue #23 phase 4.
        onMain {
            view.tool = ToolKind.BRUSH
            view.drawing = Drawing.createKidMode(view.width, view.height)
        }
        // A diagonal stroke through the middle of the view, where the zoom lands.
        val cx = view.width / 2f
        val cy = view.height / 2f
        dispatch(event(MotionEvent.ACTION_DOWN, Pointer(0, cx - 300f, cy - 200f)))
        for (i in 1..12) {
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(0, cx - 300f + i * 50f, cy - 200f + i * 33f)))
        }
        dispatch(event(MotionEvent.ACTION_UP, Pointer(0, cx + 300f, cy + 200f)))
        repeat(80) {
            if (onMainResult { view.drawing.strokeLog.entries.size } == 1) return@repeat
            instrumentation.waitForIdleSync(); SystemClock.sleep(100)
        }
        assertThat(onMainResult { view.isSharpLineActive }).isFalse() // not zoomed yet

        pinchOut(); pinchOut()
        assertThat(zoomPercent()).isAtLeast((1.5f * 100).toInt())
        val blurry = viewImage()

        // The render is debounced and off the main thread: wait for it.
        repeat(100) {
            if (onMainResult { view.isSharpLineActive }) return@repeat
            instrumentation.waitForIdleSync(); SystemClock.sleep(100)
        }
        assertThat(onMainResult { view.isSharpLineActive }).isTrue()
        val sharp = viewImage()
        saveImage("zoom-blurry.png", blurry)
        saveImage("zoom-sharp.png", sharp)

        // Same picture, different pixels: the lines moved onto a finer grid.
        assertThat(sharp.contentEquals(blurry)).isFalse()
        val inkedBlurry = blurry.count { (it ushr 24) != 0 && (it and 0xFFFFFF) < 0x404040 }
        val inkedSharp = sharp.count { (it ushr 24) != 0 && (it and 0xFFFFFF) < 0x404040 }
        assertThat(Math.abs(inkedSharp - inkedBlurry).toFloat() / inkedBlurry).isLessThan(0.25f)

        // Back to the whole picture: nothing sharp is kept or drawn.
        onMain { view.resetZoom() }
        repeat(20) { instrumentation.waitForIdleSync(); SystemClock.sleep(50) }
        assertThat(onMainResult { view.isSharpLineActive }).isFalse()
    }

    @Test
    fun aSavedAndReloadedDrawingStillZoomsSharp() {
        // Issue #23: the geometry survives persistence, so a drawing that went
        // through the store and back is still rendered sharp when zoomed.
        onMain {
            view.tool = ToolKind.BRUSH
            view.drawing = Drawing.createKidMode(view.width, view.height)
        }
        val cx = view.width / 2f
        val cy = view.height / 2f
        dispatch(event(MotionEvent.ACTION_DOWN, Pointer(0, cx - 300f, cy - 200f)))
        for (i in 1..12) {
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(0, cx - 300f + i * 50f, cy - 200f + i * 33f)))
        }
        dispatch(event(MotionEvent.ACTION_UP, Pointer(0, cx + 300f, cy + 200f)))
        repeat(80) {
            if (onMainResult { view.drawing.strokeLog.entries.size } == 1) return@repeat
            instrumentation.waitForIdleSync(); SystemClock.sleep(100)
        }

        val dir = java.io.File(instrumentation.targetContext.cacheDir, "reload-${System.nanoTime()}")
        val store = com.erdlabs.penpop.persistence.DrawingStore(dir)
        val reloaded = kotlinx.coroutines.runBlocking {
            store.save(onMainResult { view.drawing }, "d")
            store.load("d")
        }
        assertThat(reloaded).isNotNull()
        assertThat(reloaded!!.strokeLog.entries).hasSize(1)

        onMain { view.drawing = reloaded }
        pinchOut(); pinchOut()
        repeat(100) {
            if (onMainResult { view.isSharpLineActive }) return@repeat
            instrumentation.waitForIdleSync(); SystemClock.sleep(100)
        }
        assertThat(onMainResult { view.isSharpLineActive }).isTrue()
        dir.deleteRecursively()
    }

    @Test
    fun aDrawingWithoutAUsableLogStaysOnTheLayerBitmapWhenZoomed() {
        // A drawing made before the log existed has line pixels the log does not
        // know about: it must never be redrawn from the log.
        onMain {
            view.tool = ToolKind.BRUSH
            val d = Drawing.createKidMode(view.width, view.height)
            d.strokeLog = com.erdlabs.penpop.document.StrokeLog(complete = false)
            view.drawing = d
        }
        pinchOut(); pinchOut()
        repeat(15) { instrumentation.waitForIdleSync(); SystemClock.sleep(100) }
        assertThat(onMainResult { view.isSharpLineActive }).isFalse()
    }

    @Test
    fun zoomStopsAtTheMaximum() {
        // A child holding a pinch must not be able to drive the scale to
        // something unusable.
        repeat(6) { pinchOut() }
        assertThat(zoomPercent()).isAtMost((Viewport.MAX_SCALE * 100).toInt())
    }

    @Test
    fun aSecondFingerDoesNotLeaveAStrayMark() {
        // The reason the wet stroke is discarded rather than dried when the
        // zoom takes over: the child meant to zoom, and drying would leave an
        // unwanted line on the paper every single time.
        onMain {
            view.tool = ToolKind.BRUSH
            view.drawing = Drawing.createKidMode(view.width, view.height)
        }
        val untouched = countInk()

        // One finger starts a stroke, then a second finger arrives.
        dispatch(event(MotionEvent.ACTION_DOWN, Pointer(0, 400f, 400f)))
        dispatch(event(MotionEvent.ACTION_MOVE, Pointer(0, 460f, 430f)))
        dispatch(
            event(
                pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1),
                Pointer(0, 460f, 430f),
                Pointer(1, 700f, 430f),
            )
        )
        dispatch(
            event(
                MotionEvent.ACTION_MOVE,
                Pointer(0, 380f, 430f),
                Pointer(1, 820f, 430f),
            )
        )
        dispatch(
            event(
                pointerAction(MotionEvent.ACTION_POINTER_UP, 1),
                Pointer(0, 380f, 430f),
                Pointer(1, 820f, 430f),
            )
        )
        dispatch(event(MotionEvent.ACTION_UP, Pointer(0, 380f, 430f)))
        SystemClock.sleep(300)
        instrumentation.waitForIdleSync()

        assertThat(countInk()).isEqualTo(untouched)
    }

    @Test
    fun puttingThePenDownWhileZoomedDoesNotMoveThePicture() {
        // The rail slides out of the layout at pen-down, so the canvas widens
        // mid-stroke and Viewport.setSizes runs with a new baseline. Before the
        // fix that rescaled whatever the child was looking at: on this tablet
        // 2.85x jumped to 3.0x and the picture slid 106 px, at the exact moment
        // the pen touched the glass.
        pinchOut()
        val before = transformSnapshot()

        // Drive the same resize the rail hide produces.
        onMain {
            val narrower = view.width - RAIL_WIDTH_PX
            view.measure(
                View.MeasureSpec.makeMeasureSpec(narrower, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(view.height, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, narrower, view.height)
        }

        val after = transformSnapshot()
        assertThat(after.scale).isWithin(0.01f).of(before.scale)
        assertThat(after.offsetX).isWithin(1f).of(before.offsetX)
        assertThat(after.offsetY).isWithin(1f).of(before.offsetY)
    }

    private fun transformSnapshot(): CanvasTransform {
        lateinit var t: CanvasTransform
        onMain {
            val field = DrawingView::class.java.getDeclaredField("viewport")
            field.isAccessible = true
            t = (field.get(view) as Viewport).transform
        }
        return t
    }

    @Test
    fun oneFingerStillDraws() {
        // Zoom must not have stolen the single-pointer case: the child does not
        // always have the stylus to hand.
        var width = 0
        var height = 0
        onMain {
            view.tool = ToolKind.BRUSH
            view.brushColor = 0xFF000000.toInt()
            view.drawing = Drawing.createKidMode(view.width, view.height)
            width = view.width
            height = view.height
        }
        val before = countInk()

        // Fractions of the view, not the absolute 300..600 px this used to
        // stroke. Those coordinates assume a canvas at least 600 px wide: on
        // the CI emulator, which boots at 320x640 with no hardware profile,
        // almost the whole stroke fell outside the drawing and the test failed
        // with "expected to be greater than 0, but was 0" — a fact about the
        // screen, not about the code. Every emulator is 1080x1920, so
        // nothing local ever caught it.
        val y = height * 0.5f
        val startX = width * 0.25f
        val endX = width * 0.75f

        dispatch(event(MotionEvent.ACTION_DOWN, Pointer(0, startX, y)))
        var x = startX
        while (x < endX) {
            x += (endX - startX) / STROKE_STEPS
            dispatch(event(MotionEvent.ACTION_MOVE, Pointer(0, x, y)))
        }
        dispatch(event(MotionEvent.ACTION_UP, Pointer(0, endX, y)))
        SystemClock.sleep(400)
        instrumentation.waitForIdleSync()

        assertThat(countInk()).isGreaterThan(before)
    }

    /** Non-transparent pixels in the LINE layer. */
    private fun countInk(): Int {
        var count = 0
        onMain {
            val drawing = view.drawing
            val pixels = drawing.readPixels(drawing.layerOf(LayerRole.LINE))
            count = pixels.count { it != 0 }
        }
        return count
    }

    private fun zoomPercent(): Int {
        var percent = 0
        onMain {
            val field = DrawingView::class.java.getDeclaredField("viewport")
            field.isAccessible = true
            percent = (field.get(view) as Viewport).zoomPercent
        }
        return percent
    }

    /** One two-finger spread about the centre of the view. */
    private fun pinchOut() {
        val cx = view.width / 2f
        val cy = view.height / 2f
        dispatch(event(MotionEvent.ACTION_DOWN, Pointer(0, cx - 100f, cy)))
        dispatch(
            event(
                pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1),
                Pointer(0, cx - 100f, cy),
                Pointer(1, cx + 100f, cy),
            )
        )
        for (step in 1..8) {
            val spread = 100f + step * 40f
            dispatch(
                event(
                    MotionEvent.ACTION_MOVE,
                    Pointer(0, cx - spread, cy),
                    Pointer(1, cx + spread, cy),
                )
            )
        }
        dispatch(
            event(
                pointerAction(MotionEvent.ACTION_POINTER_UP, 1),
                Pointer(0, cx - 420f, cy),
                Pointer(1, cx + 420f, cy),
            )
        )
        dispatch(event(MotionEvent.ACTION_UP, Pointer(0, cx - 420f, cy)))
        instrumentation.waitForIdleSync()
    }

    private fun <T> onMainResult(block: () -> T): T {
        var out: T? = null
        instrumentation.runOnMainSync { out = block() }
        @Suppress("UNCHECKED_CAST")
        return out as T
    }

    /** What the view shows right now, as ARGB pixels. */
    private fun viewImage(): IntArray = onMainResult {
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        IntArray(view.width * view.height).also { bmp.getPixels(it, 0, view.width, 0, 0, view.width, view.height) }
    }

    /** Kept for a human to look at: pulled from the app's cache directory. */
    private fun saveImage(name: String, pixels: IntArray) {
        val bmp = android.graphics.Bitmap.createBitmap(pixels, view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        java.io.File(dir, name).outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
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

    private fun dispatch(event: MotionEvent) {
        onMain { view.onTouchEvent(event) }
        event.recycle()
    }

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
                // FINGER, not STYLUS: the zoom is explicitly a finger gesture,
                // and the stylus keeps drawing.
                toolType = MotionEvent.TOOL_TYPE_FINGER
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
        ).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
    }

    private fun pointerAction(action: Int, index: Int): Int =
        action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private companion object {
        /** The rail's 74 dp at this tablet's density, near enough for a resize. */
        const val RAIL_WIDTH_PX = 200

        /** Move events in the one-finger stroke; enough to dry into real ink. */
        const val STROKE_STEPS = 14
    }
}
