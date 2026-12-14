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
import android.graphics.Bitmap
import com.erdlabs.penpop.document.Layer
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The stroke log, driven through the real view (#23).
 *
 * Unit tests never construct a [DrawingView], so they cannot see the part that
 * matters here: that a tap reaches the tool, that it recolours the layer the
 * tap landed on rather than the one underneath, and that the result is one step
 * of Back. The recolour runs off the main thread behind the document gate, so
 * each assertion waits for it rather than assuming it finished.
 */
@RunWith(AndroidJUnit4::class)
class StrokeLogOnDeviceTest {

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
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }


    @Test
    fun aDrawnStrokeIsRecordedAndReplaysToTheSamePixels() {
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }

        drag(listOf(100f to 200f, 180f to 240f, 260f to 200f, 340f to 260f, 420f to 220f))
        awaitLog(1)

        assertReplayMatchesLine()
    }

    @Test
    fun aStrokeStartedOffThePageReachesTheEdgeOfThePaper() {
        // Issue #42: the paper sits inside a margin, so a stroke can begin on
        // the backdrop and run across the page edge instead of having to start
        // on the screen's last pixel.
        onMain { view.paperMarginDp = 20f }
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }
        val docW = onMainResult { view.drawing.width }
        val docH = onMainResult { view.drawing.height }
        val y = view.height / 2f

        drag(listOf(2f to y, view.width / 4f to y, view.width / 2f to y, view.width * 3f / 4f to y, view.width - 2f to y))
        awaitLog(1)

        assertThat(isBlackish(awaitPixelValue(LayerRole.LINE, 1, docH / 2))).isTrue()
        assertThat(isBlackish(awaitPixelValue(LayerRole.LINE, docW - 2, docH / 2))).isTrue()
        assertReplayMatchesLine()
    }

    private fun awaitPixelValue(role: LayerRole, x: Int, y: Int): Int {
        repeat(50) {
            val px = pixel(role, x, y)
            if (px != 0) return px
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        return pixel(role, x, y)
    }

    @Test
    fun aMirroredStrokeIsTwoLogEntriesOneUndoStepAndMirrorImagePixels() {
        // Issue #32. The view is 1:1 here (margin off), so the paper's middle is
        // the middle of the view.
        onMain {
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.BRUSH
            view.symmetryEnabled = true
        }
        val docW = onMainResult { view.drawing.width }
        val docH = onMainResult { view.drawing.height }

        drag(listOf(100f to 200f, 180f to 260f, 260f to 200f, 340f to 300f, 420f to 220f))
        awaitLog(2)

        val line = onMainResult { view.drawing.readPixels(view.drawing.layerOf(LayerRole.LINE)) }
        var inked = 0
        var mismatched = 0
        for (y in 0 until docH) {
            for (x in 0 until docW) {
                val a = line[y * docW + x]
                val b = line[y * docW + (docW - 1 - x)]
                if (a != 0) inked++
                // Antialiased edges round differently on the two sides by a few
                // alpha levels; only a real displacement shows as a big gap.
                if (Math.abs((a ushr 24) - (b ushr 24)) > 48) mismatched++
            }
        }
        assertThat(inked).isGreaterThan(0)
        assertThat(mismatched.toFloat() / inked).isLessThan(0.02f)

        onMain { view.undo() }
        awaitLog(0)
        assertThat(onMainResult { view.drawing.readPixels(view.drawing.layerOf(LayerRole.LINE)).all { it == 0 } }).isTrue()
        assertReplayMatchesLine(expectInk = false)
    }

    @Test
    fun aStrokeOnAUserLayerLeavesLineAndTheLogAloneAndUndoesAsOneStep() {
        // Issue #37.
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }
        val user = onMainResult { view.addUserLayer("U") }!!
        assertThat(onMainResult { view.activeLayer === user }).isTrue()

        drag(listOf(100f to 200f, 180f to 240f, 260f to 200f, 340f to 260f, 420f to 220f))
        // The stroke is not logged, so there is no log entry to wait for: poll the layer.
        val inked = { onMainResult { view.drawing.readPixels(user).count { it ushr 24 != 0 } } }
        repeat(80) { if (inked() == 0) { instrumentation.waitForIdleSync(); SystemClock.sleep(100) } }
        assertThat(inked()).isGreaterThan(0)

        val lineInk = onMainResult { view.drawing.readPixels(view.drawing.layerOf(LayerRole.LINE)).count { it ushr 24 != 0 } }
        assertThat(lineInk).isEqualTo(0)
        assertThat(onMainResult { view.drawing.strokeLog.isEmpty }).isTrue()

        onMain { view.undo() }
        assertThat(inked()).isEqualTo(0)
    }

    @Test
    fun aTriangleIsRecordedAsOneStepAndReplaysToTheSamePixels() {
        // Issue #46.
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.TRIANGLE }

        dragShape(listOf(300f to 250f, 380f to 330f, 460f to 420f))
        awaitLog(1)

        val entry = onMainResult { view.drawing.strokeLog.entries.single() }
        assertThat(entry.kind.name).isEqualTo("SHAPE")
        assertThat(entry.tool).isEqualTo("TRIANGLE")
        assertReplayMatchesLine()

        onMain { view.undo() }
        awaitLog(0)
        assertReplayMatchesLine(expectInk = false)
    }

    @Test
    fun aLineStartedNearTheEndOfAnotherCatchesOnIt_andNotWithTheSwitchOff() {
        // Issue #47.
        onMain {
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.LINE
            view.snappingEnabled = false
            view.pointSnappingEnabled = true
        }
        dragShape(listOf(200f to 300f, 300f to 300f, 400f to 300f))
        awaitLog(1)
        val first = onMainResult { view.drawing.strokeLog.entries.first() }
        val endX = first.points[3]
        val endY = first.points[4]

        // Start 12 px from that end, in screen terms well inside the reach.
        dragShape(listOf(400f + 12f to 300f + 9f, 450f to 400f, 500f to 500f))
        awaitLog(2)
        val second = onMainResult { view.drawing.strokeLog.entries[1] }
        assertThat(second.points[0]).isWithin(0.01f).of(endX)
        assertThat(second.points[1]).isWithin(0.01f).of(endY)

        onMain { view.pointSnappingEnabled = false }
        dragShape(listOf(400f + 12f to 300f + 9f, 450f to 400f, 500f to 500f))
        awaitLog(3)
        val third = onMainResult { view.drawing.strokeLog.entries[2] }
        // Not caught: it starts where the finger went down, not on the point.
        assertThat(Math.abs(third.points[0] - endX) + Math.abs(third.points[1] - endY)).isGreaterThan(5f)
    }

    @Test
    fun theEndOfALineThatWasRubbedOutOffersNoCatch() {
        // Issue #47: the log remembers an erased line, but there is nothing to join to.
        onMain {
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.LINE
            view.snappingEnabled = false
            view.pointSnappingEnabled = true
        }
        dragShape(listOf(200f to 300f, 300f to 300f, 400f to 300f))
        awaitLog(1)
        onMain { view.tool = ToolKind.ERASER }
        drag(listOf(150f to 300f, 300f to 300f, 450f to 300f))
        awaitLog(2)
        onMain { view.tool = ToolKind.LINE }

        dragShape(listOf(400f + 12f to 300f + 9f, 450f to 400f, 500f to 500f))
        awaitLog(3)
        val third = onMainResult { view.drawing.strokeLog.entries[2] }
        // Started where the finger went down: no invisible point pulled it.
        assertThat(Math.abs(third.points[0] - 400f) + Math.abs(third.points[1] - 300f)).isGreaterThan(5f)
    }

    @Test
    fun aShapeAndAnEraseAreRecordedInOrder() {
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height) }

        onMain { view.tool = ToolKind.RECTANGLE }
        dragShape(listOf(120f to 300f, 360f to 460f))
        awaitLog(1)

        onMain { view.tool = ToolKind.ERASER }
        drag(listOf(200f to 290f, 210f to 480f))
        awaitLog(2)

        val kinds = onMainResult { view.drawing.strokeLog.entries.map { it.kind.name } }
        assertThat(kinds).containsExactly("SHAPE", "ERASE").inOrder()
        assertReplayMatchesLine()
    }

    @Test
    fun undoTakesTheStrokeOutOfTheLogWithItsPixels() {
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }

        drag(listOf(100f to 200f, 260f to 240f, 420f to 200f))
        awaitLog(1)
        onMain { view.undo() }
        awaitLog(0)

        assertThat(onMainResult { view.drawing.strokeLog.isEmpty }).isTrue()
        // Both are empty now: the stroke left the log and the layer together.
        assertReplayMatchesLine(expectInk = false)
    }

    @Test
    fun aSavedAndReloadedDrawingKeepsItsLog() {
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }
        drag(listOf(100f to 200f, 260f to 240f, 420f to 200f))
        awaitLog(1)

        val json = onMainResult { view.drawing.strokeLog.toJson() }
        val back = com.erdlabs.penpop.document.StrokeLog.fromJson(json)
        assertThat(back).isNotNull()
        assertThat(back!!.entries).hasSize(1)
        // Real Android floats through the real ICU-backed runtime, not the JVM's.
        assertThat(back.entries.single().pointCount).isGreaterThan(2)
    }

    @Test
    fun tappingOneOfTwoCrossingStrokesRecoloursOnlyThatStroke() {
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }

        drag(listOf(100f to 300f, 200f to 300f, 300f to 300f, 400f to 300f, 500f to 300f))
        awaitLog(1)
        drag(listOf(300f to 150f, 300f to 250f, 300f to 350f, 300f to 450f))
        awaitLog(2)

        onMain { view.tool = ToolKind.RECOLOUR; view.brushColor = 0xFFE53935.toInt() }
        drag(listOf(300f to 180f, 300f to 180f))
        awaitPixel(LayerRole.LINE, 300, 180) { isRed(it) }
        // The recolour writes the pixels first and replaces the log entry after
        // it (StrokeRecolour.apply), so a red pixel does not mean the log is
        // done: wait until the view no longer counts the recolour as in flight.
        awaitDocumentIdle()

        assertThat(isRed(pixel(LayerRole.LINE, 300, 180))).isTrue()   // the tapped, vertical stroke
        assertThat(isBlackish(pixel(LayerRole.LINE, 150, 300))).isTrue()  // the horizontal one, untouched
        val colours = onMainResult { view.drawing.strokeLog.entries.map { it.colour } }
        assertThat(colours[0]).isEqualTo(0xFF000000.toInt())
        assertThat(colours[1]).isEqualTo(0xFFE53935.toInt())
        assertReplayMatchesLine()
    }

    /**
     * The vector export, on the real Skia and the real ICU (#20): a drawing made
     * through the view is trusted by the export gate, its SVG is written with
     * paths and masks, and the result is well-formed XML. The unit tests prove the
     * geometry on the JVM; this proves the gate does not refuse a real device's
     * replay, which differs from the JVM's by a hair.
     */
    @Test
    fun aDrawingMadeOnTheDeviceExportsAsVectorLines() {
        onMain { view.drawing = Drawing.createKidMode(view.width, view.height); view.tool = ToolKind.BRUSH }
        drag(listOf(100f to 200f, 180f to 240f, 260f to 200f, 340f to 260f, 420f to 220f))
        awaitLog(1)
        onMain { view.tool = ToolKind.RECTANGLE }
        dragShape(listOf(120f to 300f, 360f to 460f))
        awaitLog(2)
        onMain { view.tool = ToolKind.ERASER }
        drag(listOf(240f to 180f, 240f to 280f))
        awaitLog(3)

        val export = onMainResult {
            com.erdlabs.penpop.export.DrawingExporter.generateSvgReport(view.drawing)
        }

        assertThat(export.lineMode).isEqualTo(com.erdlabs.penpop.export.LineMode.VECTOR)
        assertThat(export.svg).contains("<path")
        assertThat(export.svg).contains("<rect")
        assertThat(export.svg).contains("<mask")
        // Well-formed, parsed by the platform's own XML parser.
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(java.io.ByteArrayInputStream(export.svg.toByteArray(Charsets.UTF_8)))
    }

    private fun isRed(px: Int) = (px ushr 24) != 0 && ((px shr 16) and 0xFF) > 180 && (px and 0xFF) < 100
    private fun isBlackish(px: Int) = (px ushr 24) != 0 && ((px shr 16) and 0xFF) < 60

    /** Waits until no fill, recolour, erase or stroke is still being applied. */
    private fun awaitDocumentIdle() {
        repeat(80) {
            if (onMainResult { view.canChangeDocument() }) return
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        error("the view never finished applying the last operation")
    }

    private fun awaitPixel(role: LayerRole, x: Int, y: Int, ok: (Int) -> Boolean) {
        repeat(80) {
            if (ok(pixel(role, x, y))) return
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        error("pixel ($x,$y) never became what was expected")
    }

    /** Replays the recorded log into a blank layer and compares it with LINE. */
    private fun assertReplayMatchesLine(expectInk: Boolean = true) {
        val (live, replayed) = onMainResult {
            val d = view.drawing
            val line = d.layerOf(LayerRole.LINE)
            val fresh = Layer(
                Bitmap.createBitmap(line.width, line.height, Bitmap.Config.ARGB_8888),
                LayerRole.LINE, "replay",
            )
            StrokeRecording.replayInto(fresh, d.strokeLog)
            fun px(l: Layer) = IntArray(l.width * l.height).also {
                l.bitmap.getPixels(it, 0, l.width, 0, 0, l.width, l.height)
            }
            px(line) to px(fresh)
        }
        // The tablet's own Skia, not Robolectric's. Bit-exact on the JVM; allow
        // a rounding whisper here rather than fail on hardware differences.
        var differing = 0
        var inked = 0
        for (i in live.indices) {
            if (live[i] != 0) inked++
            if (live[i] != replayed[i]) differing++
        }
        if (expectInk) assertThat(inked).isGreaterThan(0) else assertThat(inked).isEqualTo(0)
        assertThat(differing.toFloat() / maxOf(inked, 1)).isLessThan(0.02f)
    }

    /** Pen down, through the points, pen up — the way a hand does it. */
    private fun drag(points: List<Pair<Float, Float>>) {
        onMain {
            dispatch(event(MotionEvent.ACTION_DOWN, points.first().first, points.first().second))
            for (p in points.drop(1).dropLast(1)) dispatch(event(MotionEvent.ACTION_MOVE, p.first, p.second))
            dispatch(event(MotionEvent.ACTION_UP, points.last().first, points.last().second))
        }
    }

    /**
     * A shape is not final when the finger lifts: since 0.7.0 it stays movable
     * until it is confirmed, and only then does it dry into the layer and the
     * stroke log. This drags it and confirms it, the way tapping the tick does.
     */
    private fun dragShape(points: List<Pair<Float, Float>>) {
        drag(points)
        onMain { view.commitPendingShape() }
    }

    private fun awaitLog(count: Int) {
        repeat(80) {
            if (onMainResult { view.drawing.strokeLog.entries.size } == count) return
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        error("the log never reached $count entries: " +
            onMainResult { view.drawing.strokeLog.entries.map { it.kind.name } })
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

}
