// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Path
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.EraserTool
import com.erdlabs.penpop.tools.Recolour
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.math.sin

/**
 * The promise the stroke log makes: replaying it into an empty layer
 * reproduces the layer.
 *
 * Every test here draws LIVE, through the same calls `DrawingView` makes, with
 * the log recording; then replays the log into a fresh layer; then compares the
 * two bitmaps. If a tool ever writes to LINE without recording — or records
 * something that replays differently — this is where it shows.
 *
 * Real Skia (see robolectric.properties), so what is compared is what the
 * tablet would rasterise.
 */
@RunWith(RobolectricTestRunner::class)
class StrokeReplayTest {

    private val w = 240
    private val h = 160

    private val drawing = Drawing.createKidMode(w, h)
    private val line: Layer get() = drawing.layerOf(LayerRole.LINE)
    private val history = History(maxEntries = 500, maxBytes = 512L * 1024 * 1024)
    private val drier = StrokeDrier()
    private val identity = Matrix()

    /** What `DrawingView.dryWetStroke` does, minus the threading. */
    private fun drawStroke(
        samples: List<Triple<Float, Float, Float>>,
        brush: BrushType = BrushType.PEN,
        width: Float = 8f,
        colour: Int = 0xFF000000.toInt(),
        opacity: Float = 1f,
        stabilisation: Float = 0.5f,
        pressureEnabled: Boolean = true,
        transform: Matrix = identity,
    ) {
        val wet = WetStroke().apply {
            stabilizationLevel = stabilisation
            this.width = width
            this.colour = colour
            brushType = brush
            this.opacity = opacity
            this.pressureEnabled = pressureEnabled
        }
        val (x0, y0, p0) = samples.first()
        wet.start(x0, y0, p0)
        for (i in 1 until samples.size - 1) {
            val (x, y, p) = samples[i]
            wet.moveTo(x, y, p)
        }
        val (xl, yl, pl) = samples.last()
        wet.finish(xl, yl, pl)

        val entry = StrokeRecording.freehand(
            wet.pointsSnapshot(), transform, colour, width, opacity, brush, pressureEnabled,
        )
        drier.dryPath(
            viewPath = Path(wet.pathForDrying()),
            layer = line,
            transform = transform,
            colour = colour,
            width = width,
            history = history,
            brushType = brush,
            opacity = opacity,
            segments = wet.buildRenderSegments(),
            log = drawing.strokeLog,
            logEntry = entry,
        )
    }

    /** A wavy line with varying pressure, like a hand. */
    private fun wave(fromX: Float, y: Float, n: Int = 40): List<Triple<Float, Float, Float>> =
        List(n) { i ->
            val t = i.toFloat() / (n - 1)
            Triple(
                fromX + t * 180f,
                y + 14f * sin(t * 9f),
                0.2f + 0.7f * (0.5f + 0.5f * sin(t * 5f)),
            )
        }

    private fun pixelsOf(layer: Layer): IntArray {
        val out = IntArray(layer.width * layer.height)
        layer.bitmap.getPixels(out, 0, layer.width, 0, 0, layer.width, layer.height)
        return out
    }

    private fun replayed(): IntArray {
        val fresh = Layer(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), LayerRole.LINE, "replay")
        StrokeRecording.replayInto(fresh, drawing.strokeLog)
        return pixelsOf(fresh)
    }

    /** How many pixels differ, and by how much at worst. */
    private fun diff(a: IntArray, b: IntArray): Pair<Int, Int> {
        var count = 0
        var worst = 0
        for (i in a.indices) {
            if (a[i] == b[i]) continue
            count++
            for (shift in intArrayOf(0, 8, 16, 24)) {
                worst = maxOf(worst, abs(((a[i] ushr shift) and 0xFF) - ((b[i] ushr shift) and 0xFF)))
            }
        }
        return count to worst
    }

    private fun assertReplayMatches() {
        val live = pixelsOf(line)
        val (count, worst) = diff(live, replayed())
        assertThat(live.any { it != 0 }).isTrue()
        assertThat(count).isEqualTo(0)
        assertThat(worst).isEqualTo(0)
    }

    @Test
    fun `one freehand stroke replays to the same pixels`() {
        drawStroke(wave(20f, 80f))
        assertThat(drawing.strokeLog.entries).hasSize(1)
        assertReplayMatches()
    }

    @Test
    fun `every brush replays to the same pixels`() {
        BrushType.entries.forEachIndexed { i, brush ->
            drawStroke(wave(20f, 20f + i * 30f), brush = brush)
        }
        assertReplayMatches()
    }

    @Test
    fun `stabilisation off, and at full, both replay to the same pixels`() {
        drawStroke(wave(20f, 30f), stabilisation = 0f)
        drawStroke(wave(20f, 80f), stabilisation = 1f)
        assertReplayMatches()
    }

    @Test
    fun `a stroke drawn with pressure switched off replays to the same pixels`() {
        drawStroke(wave(20f, 80f), pressureEnabled = false)
        assertReplayMatches()
    }

    @Test
    fun `a translucent coloured stroke replays to the same pixels`() {
        drawStroke(wave(20f, 80f), colour = 0xFFE53935.toInt(), opacity = 0.6f)
        assertReplayMatches()
    }

    @Test
    fun `a tap, which is a stroke of two points, replays to the same pixels`() {
        drawStroke(listOf(Triple(100f, 80f, 0.5f), Triple(100f, 80f, 0.5f)))
        assertReplayMatches()
    }

    // ---- shapes ----------------------------------------------------------

    /** What `DrawingView.dryVectorShape` does. */
    private fun drawShape(
        type: ShapeType,
        from: Pair<Float, Float>,
        to: Pair<Float, Float>,
        snapping: Boolean = true,
        brush: BrushType = BrushType.PEN,
        width: Float = 6f,
        colour: Int = 0xFF1E88E5.toInt(),
        transform: Matrix = identity,
    ) {
        val shape = VectorShape().apply {
            shapeType = type
            snappingEnabled = snapping
            this.width = width
            this.colour = colour
            brushType = brush
        }
        shape.start(from.first, from.second)
        shape.moveTo(to.first, to.second)
        val resolved = shape.resolvedGeometry() ?: return
        val entry = StrokeRecording.shape(resolved, transform, colour, width, 1f, brush)
        drier.dryPath(
            viewPath = Path(shape.pathForDrying()),
            layer = line,
            transform = transform,
            colour = colour,
            width = width,
            history = history,
            brushType = brush,
            opacity = 1f,
            log = drawing.strokeLog,
            logEntry = entry,
        )
    }

    @Test
    fun `each shape replays to the same pixels`() {
        drawShape(ShapeType.LINE, 20f to 20f, 200f to 40f)
        drawShape(ShapeType.RECTANGLE, 30f to 60f, 110f to 140f)
        drawShape(ShapeType.CIRCLE, 130f to 60f, 220f to 150f)
        drawShape(ShapeType.TRIANGLE, 40f to 100f, 100f to 150f)
        assertReplayMatches()
    }

    @Test
    fun `a triangle dragged up points down, and replays to the same pixels`() {
        drawShape(ShapeType.TRIANGLE, 120f to 130f, 190f to 60f)
        assertReplayMatches()
    }

    @Test
    fun `a shape replays as it was snapped, not as it was dragged`() {
        // 3 degrees off horizontal snaps flat. Recording the raw pointer would
        // replay at whatever the thresholds make of it; recording the resolved
        // end point replays the line the child actually got.
        drawShape(ShapeType.LINE, 20f to 80f, 200f to 89f, snapping = true)
        val entry = drawing.strokeLog.entries.single()
        assertThat(entry.points[1]).isEqualTo(entry.points[4])
        assertReplayMatches()
    }

    @Test
    fun `a shape drawn with a soft brush replays with that brush`() {
        drawShape(ShapeType.RECTANGLE, 30f to 40f, 200f to 120f, brush = BrushType.CHARCOAL, width = 18f)
        assertReplayMatches()
    }

    // ---- erase -----------------------------------------------------------

    private fun erase(vararg xy: Float, size: Float = 22f) {
        val flat = FloatArray(xy.size / 2 * 3)
        val path = Path()
        for (i in 0 until xy.size / 2) {
            flat[i * 3] = xy[i * 2]
            flat[i * 3 + 1] = xy[i * 2 + 1]
            flat[i * 3 + 2] = 1f
            if (i == 0) path.moveTo(xy[0], xy[1]) else path.lineTo(xy[i * 2], xy[i * 2 + 1])
        }
        EraserTool(size).erase(
            drawing, path, history,
            log = drawing.strokeLog,
            logEntry = StrokeRecording.erase(flat, size),
        )
    }

    @Test
    fun `a stroke with a piece rubbed out replays to the same pixels`() {
        drawStroke(wave(20f, 80f))
        erase(90f, 60f, 100f, 100f, 110f, 60f)
        assertThat(drawing.strokeLog.entries.map { it.kind.name }).containsExactly("STROKE", "ERASE").inOrder()
        assertReplayMatches()
    }

    @Test
    fun `rubbing out colour alone leaves no trace in the log`() {
        // Only PAINT is under the eraser here, so nothing the log describes
        // changed; recording it would make a replay reproduce a no-op.
        val paint = IntArray(w * h) { 0xFF43A047.toInt() }
        drawing.writePixels(drawing.layerOf(LayerRole.PAINT), paint)
        erase(50f, 50f, 120f, 90f)
        assertThat(drawing.strokeLog.isEmpty).isTrue()
    }

    @Test
    fun `drawing over an erased gap replays in order`() {
        drawStroke(wave(20f, 60f))
        erase(80f, 40f, 130f, 90f)
        drawStroke(wave(20f, 65f), colour = 0xFFE53935.toInt())
        assertReplayMatches()
    }

    // ---- recolour --------------------------------------------------------

    @Test
    fun `a patch swap recorded as RECOLOUR replays as the colour it became`() {
        // Tapping a line on a trustworthy log now recolours that STROKE and
        // records no RECOLOUR entry. The patch swap is still what answers when
        // the log cannot be used, and it still writes a RECOLOUR entry that has
        // to replay — so this forces that path by marking the log incomplete.
        drawStroke(wave(20f, 40f))
        drawStroke(wave(20f, 120f))
        drawing.strokeLog = StrokeLog(drawing.strokeLog.entries, complete = false)
        val tapped = pixelsOf(line).indexOfFirst { it ushr 24 == 0xFF }
        runRecolour(tapped % w, tapped / w, 0xFFE53935.toInt())
        assertThat(drawing.strokeLog.entries.last().kind.name).isEqualTo("RECOLOUR")
        assertReplayMatches()
    }

    private fun runRecolour(x: Int, y: Int, colour: Int) {
        kotlinx.coroutines.runBlocking {
            com.erdlabs.penpop.tools.RecolourTool().applyAt(
                drawing, x, y, colour, history, log = drawing.strokeLog,
            )
        }
    }

    // ---- undo, redo, persistence ----------------------------------------

    @Test
    fun `undo takes the stroke out of the log with its pixels, and redo puts both back`() {
        drawStroke(wave(20f, 40f))
        drawStroke(wave(20f, 100f))
        assertThat(drawing.strokeLog.entries).hasSize(2)

        history.undo()
        assertThat(drawing.strokeLog.entries).hasSize(1)
        assertReplayMatches()

        history.redo()
        assertThat(drawing.strokeLog.entries).hasSize(2)
        assertReplayMatches()
    }

    @Test
    fun `undoing an erase brings the erased stroke back into the replay`() {
        drawStroke(wave(20f, 80f))
        erase(90f, 60f, 100f, 100f)
        history.undo()
        assertThat(drawing.strokeLog.entries.map { it.kind.name }).containsExactly("STROKE")
        assertReplayMatches()
    }

    @Test
    fun `a log that has been saved and loaded replays to the same pixels`() {
        drawStroke(wave(20f, 40f), brush = BrushType.PENCIL)
        drawShape(ShapeType.CIRCLE, 100f to 60f, 200f to 150f)
        erase(60f, 30f, 80f, 60f)

        val reloaded = StrokeLog.fromJson(drawing.strokeLog.toJson())!!
        val fresh = Layer(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), LayerRole.LINE, "replay")
        StrokeRecording.replayInto(fresh, reloaded)

        val (count, _) = diff(pixelsOf(line), pixelsOf(fresh))
        assertThat(count).isEqualTo(0)
    }

    @Test
    fun `an empty log replays to an empty layer`() {
        assertThat(replayed().all { it == 0 }).isTrue()
    }

    // ---- zoom ------------------------------------------------------------

    @Test
    fun `at another zoom the replay is close, and the difference is stated`() {
        // Not bit-exact: live scales the width after PressureDynamics has run
        // and replay scales it before, which is the same number arrived at by
        // different multiplications. What is asserted is that it is a rounding
        // difference at the antialiased edge and nothing more.
        val zoom = Matrix().apply { setScale(1.5f, 1.5f); postTranslate(7.25f, -3.5f) }
        val bigW = 400
        val bigH = 300
        val big = Drawing.createKidMode(bigW, bigH)
        val bigLine = big.layerOf(LayerRole.LINE)

        val wet = WetStroke().apply {
            stabilizationLevel = 0.5f; width = 6f; brushType = BrushType.PEN
        }
        val samples = wave(20f, 60f)
        wet.start(samples.first().first, samples.first().second, samples.first().third)
        for (i in 1 until samples.size - 1) wet.moveTo(samples[i].first, samples[i].second, samples[i].third)
        wet.finish(samples.last().first, samples.last().second, samples.last().third)
        val entry = StrokeRecording.freehand(wet.pointsSnapshot(), zoom, 0xFF000000.toInt(), 6f, 1f, BrushType.PEN, true)
        drier.dryPath(
            Path(wet.pathForDrying()), bigLine, zoom, 0xFF000000.toInt(), 6f, history,
            BrushType.PEN, 1f, wet.buildRenderSegments(), big.strokeLog, entry,
        )

        val fresh = Layer(Bitmap.createBitmap(bigW, bigH, Bitmap.Config.ARGB_8888), LayerRole.LINE, "replay")
        StrokeRecording.replayInto(fresh, big.strokeLog)

        val a = pixelsOf(bigLine)
        val b = pixelsOf(fresh)
        val (count, worst) = diff(a, b)
        val inked = a.count { it != 0 }
        // Measured at scale 1.5: 22 of 2857 inked pixels differ, by at most 5
        // alpha levels. The bounds below leave room for that and no more.
        assertThat(count.toFloat() / inked).isLessThan(0.05f)
        assertThat(worst).isLessThan(12)
    }

    @Test
    fun `a replay at screen scale is the same picture, only sharper`() {
        // #23 phase 4: the zoomed view renders the log at 3x into a bigger layer.
        // Averaged back down to document resolution it has to be the picture the
        // document-resolution replay draws: strokes, a shape and an erase, widths
        // scaled with the picture.
        drawStroke(wave(20f, 60f))
        drawShape(ShapeType.RECTANGLE, 30f to 90f, 150f to 140f)
        erase(80f, 50f, 90f, 80f, 100f, 50f)

        val scale = 3
        val big = Layer(Bitmap.createBitmap(w * scale, h * scale, Bitmap.Config.ARGB_8888), LayerRole.LINE, "sharp")
        StrokeRecording.replayInto(big, drawing.strokeLog, Matrix().apply { setScale(scale.toFloat(), scale.toFloat()) })
        val bigPx = pixelsOf(big)
        val base = replayed()

        var inked = 0
        var intersection = 0
        var union = 0
        var alphaGap = 0L
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0
                for (dy in 0 until scale) for (dx in 0 until scale) {
                    sum += bigPx[(y * scale + dy) * (w * scale) + x * scale + dx] ushr 24
                }
                val down = sum / (scale * scale)
                val ref = base[y * w + x] ushr 24
                if (ref > 0 || down > 0) { inked++; alphaGap += abs(down - ref).toLong() }
                if (ref > 127 || down > 127) union++
                if (ref > 127 && down > 127) intersection++
            }
        }
        assertThat(inked).isGreaterThan(200)
        assertThat(intersection.toFloat() / union).isGreaterThan(0.9f)
        assertThat(alphaGap.toFloat() / inked).isLessThan(30f)
    }

    @Test
    fun `a RECOLOUR entry refuses to be replayed at another scale`() {
        drawStroke(wave(20f, 60f))
        val entry = com.erdlabs.penpop.document.StrokeEntry(
            kind = com.erdlabs.penpop.document.StrokeEntryKind.RECOLOUR, tool = "RECOLOUR",
            colour = 0xFFE53935.toInt(), width = 0f, opacity = 1f, points = floatArrayOf(40f, 60f, 1f),
        )
        drawing.strokeLog.add(entry)
        val big = Layer(Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888), LayerRole.LINE, "sharp")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            StrokeRecording.replayInto(big, drawing.strokeLog, Matrix().apply { setScale(2f, 2f) })
        }
    }

    @Test
    fun `shading the same spot twice is darker than once, for both grain brushes`() {
        // #24: graphite and charcoal build up where strokes overlap. Compare the
        // mean ink alpha along the stroke after one pass and after a second.
        fun meanAlpha(): Double {
            val px = pixelsOf(line)
            var sum = 0.0
            var n = 0
            for (y in 70..90) for (x in 40..200) { sum += (px[y * w + x] ushr 24); n++ }
            return sum / n
        }
        for (brush in listOf(BrushType.PENCIL, BrushType.CHARCOAL)) {
            drawing.layerOf(LayerRole.LINE).bitmap.eraseColor(0)
            drawing.strokeLog.clear()
            drawStroke(wave(30f, 80f, n = 30), brush = brush, width = 10f, opacity = 0.5f)
            val once = meanAlpha()
            drawStroke(wave(30f, 80f, n = 30), brush = brush, width = 10f, opacity = 0.5f)
            val twice = meanAlpha()
            assertThat(twice).isGreaterThan(once * 1.15)
        }
    }
}
