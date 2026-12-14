// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.ToolKind
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Frame times while drawing, zoomed in and not (issue #23 phase 4, #24).
 *
 * A measurement, not a check: it asserts nothing about the numbers and only runs
 * when asked (`-e frameBudget 1`), because what it needs is the real tablet at
 * 90 Hz. A pinch cannot be synthesised from the shell on that tablet, so the
 * zoom is made here, inside the app's own process, and `dumpsys gfxinfo` is read
 * back through UiAutomation. Run it with `am instrument`, never through Gradle's
 * connected task: that uninstalls the app, and with it the drawings.
 *
 * Output goes to the instrumentation status stream and to logcat under
 * `FRAMEBUDGET`.
 */
@RunWith(AndroidJUnit4::class)
class FrameBudgetOnDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var view: DrawingView
    private var downTime = 0L

    @Before
    fun setUp() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("frameBudget") == "1")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        view = findDrawingView()
        instrumentation.waitForIdleSync()
        SystemClock.sleep(500)
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun frameTimesWhileDrawing() {
        for (brush in listOf(BrushType.PEN, BrushType.PENCIL, BrushType.CHARCOAL)) {
            measure("$brush 1x", brush, zoomed = false, secondStroke = false)
            measure("$brush zoomed, sharp lines", brush, zoomed = true, secondStroke = false)
            // The worst case for the sharp render: a second stroke starts while the
            // render of the first is still running.
            measure("$brush zoomed, second stroke during the render", brush, zoomed = true, secondStroke = true)
        }
    }

    /**
     * The second-stroke case again, with the sharp render on and off, each twice:
     * the harness itself costs frames (every event is a runOnMainSync), so only a
     * comparison inside one run says anything about the render.
     */
    @Test
    fun secondStrokeWithAndWithoutTheSharpRender() {
        for (brush in listOf(BrushType.PEN, BrushType.PENCIL)) {
            for (round in 1..2) {
                for (sharp in listOf(true, false)) {
                    measure(
                        "$brush second stroke, sharp ${if (sharp) "ON" else "OFF"} (round $round)",
                        brush, zoomed = true, secondStroke = true, sharp = sharp, strokeMs = 3000,
                    )
                }
            }
        }
    }

    /** A rectangle and a triangle, then a line caught on a corner of each, captured mid-gesture. */
    @Test
    fun pointSnapScreenshot() {
        instrumentation.runOnMainSync {
            view.resetZoom()
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.pointSnappingEnabled = true
            view.snappingEnabled = false
        }
        SystemClock.sleep(300)
        fun shape(tool: ToolKind, x0: Float, y0: Float, x1: Float, y1: Float, release: Boolean = true) {
            instrumentation.runOnMainSync { view.tool = tool }
            send(MotionEvent.ACTION_DOWN, x0, y0)
            for (i in 1..10) send(MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / 10f, y0 + (y1 - y0) * i / 10f)
            if (release) { send(MotionEvent.ACTION_UP, x1, y1); SystemClock.sleep(400) }
        }
        val w = view.width.toFloat(); val h = view.height.toFloat()
        shape(ToolKind.RECTANGLE, w * .15f, h * .25f, w * .40f, h * .55f)
        shape(ToolKind.TRIANGLE, w * .55f, h * .25f, w * .80f, h * .55f)
        // The line starts near the rectangle's lower right corner and is dragged to
        // near the triangle's lower left corner; held, not released.
        shape(ToolKind.LINE, w * .40f + 14f, h * .55f + 10f, w * .55f - 12f, h * .55f - 8f, release = false)
        SystemClock.sleep(200)
        save("pointsnap.png", viewPixels())
        send(MotionEvent.ACTION_UP, w * .55f - 12f, h * .55f - 8f)
    }

    /**
     * Every paper pattern with a few strokes on it, and the rubber held down across the rule:
     * the preview must keep the rule under the rubber, as the committed erasure does.
     */
    @Test
    fun paperPatternScreenshots() {
        val w = view.width.toFloat(); val h = view.height.toFloat()
        for (pattern in com.erdlabs.penpop.document.PaperPattern.entries) {
            instrumentation.runOnMainSync {
                view.resetZoom()
                view.drawing = Drawing.createKidMode(view.width, view.height, 0xFFFFFFFF.toInt(), pattern)
                view.tool = ToolKind.BRUSH
                view.brushType = BrushType.PEN
            }
            SystemClock.sleep(300)
            send(MotionEvent.ACTION_DOWN, w * .2f, h * .3f)
            for (i in 1..40) send(MotionEvent.ACTION_MOVE, w * (.2f + .6f * i / 40f), h * .3f + 60f * Math.sin(i / 5.0).toFloat())
            send(MotionEvent.ACTION_UP, w * .8f, h * .3f)
            SystemClock.sleep(300)
            // The rubber, held down over empty rule and not released.
            instrumentation.runOnMainSync { view.tool = ToolKind.ERASER }
            send(MotionEvent.ACTION_DOWN, w * .2f, h * .6f)
            for (i in 1..20) send(MotionEvent.ACTION_MOVE, w * (.2f + .6f * i / 20f), h * .6f)
            SystemClock.sleep(200)
            val px = viewPixels()
            save("pattern-${pattern.name.lowercase()}.png", px)
            if (pattern != com.erdlabs.penpop.document.PaperPattern.NONE) {
                val rule = com.erdlabs.penpop.document.PaperPattern.ruleColour(0xFFFFFFFF.toInt())
                val band = (h * .6f - 20).toInt()..(h * .6f + 20).toInt()
                var found = 0
                for (y in band) for (x in (w * .3f).toInt()..(w * .7f).toInt()) {
                    // Allow for antialiasing: close to the rule colour, clearly not paper.
                    val c = px[y * view.width + x]
                    if (Math.abs((c and 0xFF) - (rule and 0xFF)) < 24 && (c and 0xFF) < 0xF0) found++
                }
                org.junit.Assert.assertTrue("rule gone under the rubber for $pattern", found > 0)
            }
            send(MotionEvent.ACTION_UP, w * .8f, h * .6f)
            SystemClock.sleep(200)
        }
    }

    /** Pencil and charcoal, each shaded twice, at 1x and zoomed in, saved for a human to look at. */
    @Test
    fun grainScreenshots() {
        instrumentation.runOnMainSync {
            view.resetZoom()
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.BRUSH
        }
        SystemClock.sleep(300)
        for ((row, brush) in listOf(BrushType.PENCIL, BrushType.CHARCOAL).withIndex()) {
            instrumentation.runOnMainSync { view.brushType = brush }
            val y = view.height * (0.465f + 0.07f * row) // close to the middle, where the zoom lands
            repeat(2) { pass ->
                val x0 = view.width * 0.2f
                val x1 = view.width * 0.8f
                send(MotionEvent.ACTION_DOWN, x0, y + pass * 8f)
                for (i in 1..80) send(MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / 80f, y + pass * 8f + 6f * Math.sin(i / 6.0).toFloat())
                send(MotionEvent.ACTION_UP, x1, y + pass * 8f)
                SystemClock.sleep(300)
            }
        }
        SystemClock.sleep(500)
        save("grain-1x.png", viewPixels())
        repeat(3) { pinchOut() }
        var waited = 0
        while (!instrumentation.runOnMainSyncResult { view.isSharpLineActive } && waited < 10_000) {
            SystemClock.sleep(100); waited += 100
        }
        save("grain-zoomed.png", viewPixels())
    }

    private fun viewPixels(): IntArray = instrumentation.runOnMainSyncResult {
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        IntArray(view.width * view.height).also { bmp.getPixels(it, 0, view.width, 0, 0, view.width, view.height) }
    }

    private fun save(name: String, pixels: IntArray) {
        val bmp = android.graphics.Bitmap.createBitmap(pixels, view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        java.io.File(instrumentation.targetContext.cacheDir, name).outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun measure(
        label: String,
        brush: BrushType,
        zoomed: Boolean,
        secondStroke: Boolean,
        sharp: Boolean = true,
        strokeMs: Int = 6000,
    ) {
        instrumentation.runOnMainSync {
            view.resetZoom()
            view.drawing = Drawing.createKidMode(view.width, view.height)
            view.tool = ToolKind.BRUSH
            view.brushType = brush
            view.sharpZoomEnabled = sharp
        }
        SystemClock.sleep(300)
        if (zoomed) {
            repeat(3) { pinchOut() }
            var waited = 0
            while (sharp && !instrumentation.runOnMainSyncResult { view.isSharpLineActive } && waited < 10_000) {
                SystemClock.sleep(100)
                waited += 100
            }
        }
        // The sharp render needs a log entry to describe: draw one short stroke first.
        if (secondStroke) {
            stroke(durationMs = 800)
            SystemClock.sleep(250) // the debounce has fired, the replay is running
        }
        shell("dumpsys gfxinfo ${instrumentation.targetContext.packageName} reset")
        stroke(durationMs = strokeMs)
        SystemClock.sleep(500)
        val stats = shell("dumpsys gfxinfo ${instrumentation.targetContext.packageName}")
            .lineSequence()
            .filter {
                it.contains("Total frames rendered") || it.contains("Janky frames") ||
                    it.contains("50th percentile") || it.contains("90th percentile") ||
                    it.contains("95th percentile") || it.contains("99th percentile")
            }
            .joinToString(" | ") { it.trim() }
        val line = "$label: $stats"
        Log.i("FRAMEBUDGET", line)
        instrumentation.sendStatus(0, Bundle().apply { putString("stream", "FRAMEBUDGET $line\n") })
    }

    /** One diagonal stylus stroke across the view, an event every ~4 ms (about 250 Hz). */
    private fun stroke(durationMs: Int) {
        val steps = durationMs / 4
        val x0 = view.width * 0.15f
        val y0 = view.height * 0.25f
        val x1 = view.width * 0.85f
        val y1 = view.height * 0.75f
        send(MotionEvent.ACTION_DOWN, x0, y0)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            // A gentle wave so the path is not a straight line (a straight one is cheaper).
            send(MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + 40f * Math.sin(t * 25.0).toFloat())
            SystemClock.sleep(4)
        }
        send(MotionEvent.ACTION_UP, x1, y1)
    }

    private fun send(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = now
        val e = pointer(action, now, arrayOf(Triple(0, x, y)), MotionEvent.TOOL_TYPE_STYLUS, 0.6f)
        instrumentation.runOnMainSync { view.onTouchEvent(e) }
        e.recycle()
    }

    private fun pinchOut() {
        val cx = view.width / 2f
        val cy = view.height / 2f
        fun two(action: Int, spread: Float) {
            val now = SystemClock.uptimeMillis()
            val e = pointer(action, now, arrayOf(Triple(0, cx - spread, cy), Triple(1, cx + spread, cy)), MotionEvent.TOOL_TYPE_FINGER, 1f)
            instrumentation.runOnMainSync { view.onTouchEvent(e) }
            e.recycle()
        }
        val down = SystemClock.uptimeMillis()
        downTime = down
        val first = pointer(MotionEvent.ACTION_DOWN, down, arrayOf(Triple(0, cx - 100f, cy)), MotionEvent.TOOL_TYPE_FINGER, 1f)
        instrumentation.runOnMainSync { view.onTouchEvent(first) }
        first.recycle()
        two(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 100f)
        for (step in 1..8) {
            two(MotionEvent.ACTION_MOVE, 100f + step * 40f)
            SystemClock.sleep(8)
        }
        two(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 420f)
        val up = SystemClock.uptimeMillis()
        val last = pointer(MotionEvent.ACTION_UP, up, arrayOf(Triple(0, cx - 420f, cy)), MotionEvent.TOOL_TYPE_FINGER, 1f)
        instrumentation.runOnMainSync { view.onTouchEvent(last) }
        last.recycle()
        SystemClock.sleep(200)
    }

    private fun pointer(
        action: Int,
        time: Long,
        pts: Array<Triple<Int, Float, Float>>,
        toolType: Int,
        pressure: Float,
    ): MotionEvent {
        val props = Array(pts.size) { i ->
            MotionEvent.PointerProperties().apply { id = pts[i].first; this.toolType = toolType }
        }
        val coords = Array(pts.size) { i ->
            MotionEvent.PointerCoords().apply { x = pts[i].second; y = pts[i].third; this.pressure = pressure; size = 1f }
        }
        return MotionEvent.obtain(downTime, time, action, pts.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
            .apply { source = if (toolType == MotionEvent.TOOL_TYPE_STYLUS) InputDevice.SOURCE_STYLUS else InputDevice.SOURCE_TOUCHSCREEN }
    }

    private fun shell(command: String): String {
        val fd = instrumentation.uiAutomation.executeShellCommand(command)
        return BufferedReader(InputStreamReader(android.os.ParcelFileDescriptor.AutoCloseInputStream(fd))).readText()
    }

    private fun <T> android.app.Instrumentation.runOnMainSyncResult(block: () -> T): T {
        var out: T? = null
        runOnMainSync { out = block() }
        @Suppress("UNCHECKED_CAST")
        return out as T
    }

    private fun findDrawingView(): DrawingView {
        repeat(60) {
            var found: DrawingView? = null
            scenario.onActivity { activity -> found = find(activity.window.decorView) }
            if (found != null) return found!!
            instrumentation.waitForIdleSync()
            SystemClock.sleep(100)
        }
        error("MainActivity did not compose a DrawingView")
    }

    private fun find(root: View): DrawingView? {
        if (root is DrawingView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) find(root.getChildAt(i))?.let { return it }
        return null
    }
}
