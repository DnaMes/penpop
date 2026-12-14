// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Matrix
import android.graphics.Path
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.EraserTool
import com.erdlabs.penpop.tools.RecolourResult
import com.erdlabs.penpop.tools.RecolourTool
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Recolouring ONE stroke, on a drawing whose log really describes it.
 *
 * Real Skia. Strokes are drawn live through the same calls `DrawingView` makes,
 * so the log is the log the app would have written.
 */
@RunWith(RobolectricTestRunner::class)
class StrokeRecolourTest {

    private val w = 220
    private val h = 160
    private val black = 0xFF000000.toInt()
    private val red = 0xFFE53935.toInt()
    private val blue = 0xFF1E88E5.toInt()

    private val drawing = Drawing.createKidMode(w, h)
    private val line: Layer get() = drawing.layerOf(LayerRole.LINE)
    private val history = History(maxEntries = 100, maxBytes = 256L * 1024 * 1024)
    private val drier = StrokeDrier()
    private val identity = Matrix()

    private fun draw(vararg xy: Float, colour: Int = black, width: Float = 8f) {
        val wet = WetStroke().apply {
            stabilizationLevel = 0f; this.width = width; this.colour = colour; brushType = BrushType.PEN
        }
        wet.start(xy[0], xy[1], 0.6f)
        for (i in 1 until xy.size / 2 - 1) wet.moveTo(xy[i * 2], xy[i * 2 + 1], 0.6f)
        wet.finish(xy[xy.size - 2], xy[xy.size - 1], 0.6f)
        val entry = StrokeRecording.freehand(wet.pointsSnapshot(), identity, colour, width, 1f, BrushType.PEN, true)
        drier.dryPath(
            Path(wet.pathForDrying()), line, identity, colour, width, history, BrushType.PEN, 1f,
            wet.buildRenderSegments(), drawing.strokeLog, entry,
        )
    }

    private fun pixel(x: Int, y: Int): Int = drawing.readPixels(line)[y * w + x]

    private fun tap(x: Int, y: Int, colour: Int = red): RecolourResult = runBlocking {
        RecolourTool().applyAt(drawing, x, y, colour, history, log = drawing.strokeLog)
    }

    /** Two strokes that cross: a horizontal one drawn first, a vertical one over it. */
    private fun cross() {
        draw(20f, 80f, 100f, 80f, 200f, 80f)      // horizontal, older
        draw(110f, 20f, 110f, 80f, 110f, 140f)    // vertical, newer, on top
    }

    /**
     * Within a few levels, not exact. A pen stroke at pressure 0.6 is about 88 %
     * opaque, and a bitmap stores premultiplied alpha, so reading a translucent
     * pixel back rounds each channel by one or two — the same drift the first
     * recolour test found. The point here is which stroke changed colour, not
     * the last bit of it.
     */
    private fun near(px: Int, colour: Int): Boolean {
        if ((px ushr 24) == 0) return false
        return listOf(16, 8, 0).all { shift ->
            kotlin.math.abs(((px shr shift) and 0xFF) - ((colour shr shift) and 0xFF)) <= 6
        }
    }

    private fun isRed(px: Int) = near(px, red)
    private fun isBlack(px: Int) = near(px, black)

    @Test
    fun `tapping one of two crossing strokes recolours only that stroke`() {
        cross()
        // The two strokes touch, so #33's patch swap would have turned BOTH red.
        val result = tap(110, 30)

        assertThat(result).isInstanceOf(RecolourResult.Recoloured::class.java)
        assertThat(isRed(pixel(110, 30))).isTrue()       // the vertical stroke, away from the crossing
        assertThat(isBlack(pixel(40, 80))).isTrue()      // the horizontal one is untouched
        assertThat(isBlack(pixel(180, 80))).isTrue()
    }

    @Test
    fun `at the crossing the stroke on top is the one that changes`() {
        cross()
        tap(110, 80)
        assertThat(isRed(pixel(110, 30))).isTrue()       // vertical, the newer
        assertThat(isBlack(pixel(40, 80))).isTrue()      // horizontal stays
    }

    @Test
    fun `the log holds the new colour and replaying it reproduces the layer`() {
        cross()
        tap(110, 30)

        assertThat(drawing.strokeLog.entries.map { it.colour }).containsExactly(black, red).inOrder()
        val replay = StrokeRecording.replayToPixels(drawing.strokeLog, w, h)
        assertThat(replay.toList()).isEqualTo(drawing.readPixels(line).toList())
    }

    @Test
    fun `strokes nobody touched stay byte for byte what they were`() {
        cross()
        val before = drawing.readPixels(line)
        tap(110, 30)
        val after = drawing.readPixels(line)

        // Far from the vertical stroke: the whole left part of the horizontal one.
        for (y in 0 until h) for (x in 0 until 90) {
            assertThat(after[y * w + x]).isEqualTo(before[y * w + x])
        }
    }

    @Test
    fun `undo puts back the pixels and the colour in the log together`() {
        cross()
        val before = drawing.readPixels(line).toList()
        tap(110, 30)

        history.undo()

        assertThat(drawing.readPixels(line).toList()).isEqualTo(before)
        assertThat(drawing.strokeLog.entries.map { it.colour }).containsExactly(black, black).inOrder()
        assertThat(StrokeRecording.replayToPixels(drawing.strokeLog, w, h).toList()).isEqualTo(before)
    }

    @Test
    fun `redo brings both back`() {
        cross()
        tap(110, 30)
        val recoloured = drawing.readPixels(line).toList()
        history.undo()
        history.redo()

        assertThat(drawing.readPixels(line).toList()).isEqualTo(recoloured)
        assertThat(drawing.strokeLog.entries.map { it.colour }).containsExactly(black, red).inOrder()
    }

    @Test
    fun `a stroke can be recoloured more than once`() {
        cross()
        tap(110, 30, red)
        tap(110, 30, blue)
        assertThat(drawing.strokeLog.entries.last().colour).isEqualTo(blue)
        assertThat(StrokeRecording.replayToPixels(drawing.strokeLog, w, h).toList())
            .isEqualTo(drawing.readPixels(line).toList())
    }

    @Test
    fun `a stroke recoloured to its own colour changes nothing`() {
        cross()
        assertThat(tap(110, 30, black)).isEqualTo(RecolourResult.NothingThere)
        assertThat(history.canUndo).isTrue() // the two strokes themselves
    }

    @Test
    fun `a stroke cut in two by the eraser recolours whole, and the cut stays cut`() {
        draw(20f, 80f, 100f, 80f, 200f, 80f)
        val flat = floatArrayOf(100f, 60f, 1f, 100f, 100f, 1f)
        val path = Path().apply { moveTo(100f, 60f); lineTo(100f, 100f) }
        EraserTool(20f).erase(drawing, path, history, drawing.strokeLog, StrokeRecording.erase(flat, 20f))

        tap(40, 80)

        assertThat(isRed(pixel(40, 80))).isTrue()
        assertThat(isRed(pixel(180, 80))).isTrue()   // the far piece, never tapped
        assertThat((pixel(100, 80) ushr 24)).isEqualTo(0) // the gap is still a gap
    }

    @Test
    fun `a shape is recoloured as one piece`() {
        val shape = VectorShape().apply { shapeType = ShapeType.RECTANGLE; snappingEnabled = false; width = 6f; colour = black }
        shape.start(30f, 30f); shape.moveTo(180f, 120f)
        val entry = StrokeRecording.shape(shape.resolvedGeometry()!!, identity, black, 6f, 1f, BrushType.PEN)
        drier.dryPath(Path(shape.pathForDrying()), line, identity, black, 6f, history, BrushType.PEN, 1f,
            log = drawing.strokeLog, logEntry = entry)

        tap(100, 30)

        assertThat(isRed(pixel(100, 30))).isTrue()
        assertThat(isRed(pixel(180, 75))).isTrue()
        assertThat(isRed(pixel(30, 75))).isTrue()
    }

    // ---- the safety net ------------------------------------------------------

    @Test
    fun `an incomplete log is never used, and the patch swap answers instead`() {
        cross()
        val legacy = Drawing.createKidMode(w, h)
        legacy.writePixels(legacy.layerOf(LayerRole.LINE), drawing.readPixels(line))
        legacy.strokeLog = StrokeLog(drawing.strokeLog.entries, complete = false)

        runBlocking { RecolourTool().applyAt(legacy, 110, 30, red, History(), log = legacy.strokeLog) }

        // The patch swap floods the connected patch, and the strokes touch.
        val px = legacy.readPixels(legacy.layerOf(LayerRole.LINE))
        assertThat(isRed(px[30 * w + 110])).isTrue()
        assertThat(isRed(px[80 * w + 40])).isTrue()
        // No stroke entry was touched. The fallback records what it did as a
        // RECOLOUR entry, which is correct and is not a change to a stroke.
        val strokes = legacy.strokeLog.entries.filter { it.kind.name == "STROKE" }
        assertThat(strokes.map { it.colour }).containsExactly(black, black)
        assertThat(legacy.strokeLog.entries.last().kind.name).isEqualTo("RECOLOUR")
    }

    @Test
    fun `a log that does not describe the pixels is refused, and nothing is lost`() {
        cross()
        // Ink the log knows nothing about: a big filled block written straight
        // into the layer, far more than the tolerance for rounding.
        val px = drawing.readPixels(line)
        for (y in 100 until 155) for (x in 10 until 200) px[y * w + x] = black
        drawing.writePixels(line, px)
        val before = drawing.readPixels(line).toList()

        val direct = StrokeRecolour.apply(drawing, drawing.strokeLog.entries.last(), red, history)

        assertThat(direct).isNull()
        assertThat(drawing.readPixels(line).toList()).isEqualTo(before)
    }

    @Test
    fun `a tap that hits no stroke falls back to the patch swap`() {
        cross()
        // Ink with no entry: drawn straight into the layer, small enough to pass
        // the trust check, so only the hit test can decline it.
        val px = drawing.readPixels(line)
        for (y in 130 until 136) for (x in 10 until 40) px[y * w + x] = black
        drawing.writePixels(line, px)

        val result = tap(20, 133)
        assertThat(result).isInstanceOf(RecolourResult.Recoloured::class.java)
        assertThat(isRed(pixel(20, 133))).isTrue()
    }
}
