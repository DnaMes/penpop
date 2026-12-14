// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.Rect
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The live stroke must cost the same per frame at its first second and at its
 * tenth.
 *
 * Measured on the Lenovo (2560x1600, 90 Hz) with a synthetic swipe: the median
 * frame was 9 ms for a 1.5 s stroke and 14 ms for a 6 s one, over the 11.1 ms
 * budget, because every frame redrew every committed segment and repainted the
 * whole stroke's bounding box. That reads as the line trailing the pen, and
 * worse the faster and longer you draw. These tests pin the two changes that fix
 * it — frozen chunks of what is already committed, and a dirty rectangle limited to
 * what changed — and that neither alters a pixel of the result.
 */
@RunWith(RobolectricTestRunner::class)
class WetStrokeIncrementalTest {

    private val size = 600

    private fun point(i: Int): Pair<Float, Float> {
        val t = i / 12f
        return (300f + 240f * cos(t)) to (300f + 200f * sin(t * 0.8f))
    }

    private fun pressure(i: Int) = 0.3f + 0.6f * (0.5f + 0.5f * sin(i / 9f))

    private fun configured() = WetStroke().apply {
        width = 14f
        colour = Color.rgb(200, 30, 60)
        opacity = 0.6f
        brushType = BrushType.PEN
    }

    private fun feed(s: WetStroke, count: Int) {
        val (x0, y0) = point(0)
        s.start(x0, y0, pressure(0))
        for (i in 1 until count) {
            val (x, y) = point(i)
            s.moveTo(x, y, pressure(i))
        }
    }

    private fun blank() = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

    /**
     * Compares premultiplied colour and alpha, so a nearly transparent edge pixel
     * is not "different" merely because its unpremultiplied colour is noise.
     *
     * The tolerance covers what is not a bug: Skia rasterises anti-aliased edges
     * a few alpha levels differently next to a clip boundary, and 8-bit rounding
     * when translucent layers are composited in a different grouping. A missing
     * or doubled segment moves a pixel by well over 100.
     */
    private fun assertSamePixels(a: Bitmap, b: Bitmap, tolerance: Int = 40) {
        var worst = 0
        for (y in 0 until size) for (x in 0 until size) {
            val p = a.getPixel(x, y)
            val q = b.getPixel(x, y)
            val pa = Color.alpha(p)
            val qa = Color.alpha(q)
            val d = maxOf(
                abs(pa - qa),
                abs(Color.red(p) * pa / 255 - Color.red(q) * qa / 255),
                abs(Color.green(p) * pa / 255 - Color.green(q) * qa / 255),
                abs(Color.blue(p) * pa / 255 - Color.blue(q) * qa / 255),
            )
            if (d > worst) worst = d
        }
        assertThat(worst).isAtMost(tolerance)
    }

    @Test
    fun `a chunked stroke draws the same pixels as an uncached one`() {
        val plain = configured().also { feed(it, 220) }
        val chunkedStroke = configured().also { it.chunked = true; feed(it, 220) }

        val expected = blank().also { plain.drawInto(Canvas(it)) }
        val actual = blank().also { chunkedStroke.drawInto(Canvas(it)) }

        assertSamePixels(expected, actual)
    }

    @Test
    fun `repainting only the dirty rectangle each step reproduces the full stroke`() {
        val screen = blank()
        val canvas = Canvas(screen)
        val s = configured().also { it.chunked = true }

        val (x0, y0) = point(0)
        s.start(x0, y0, pressure(0))
        canvas.save()
        canvas.clipRect(s.takeDirty())
        s.drawInto(canvas)
        canvas.restore()

        // Three samples per "frame", like a stylus reporting faster than the display.
        var i = 1
        while (i < 220) {
            repeat(3) {
                if (i < 220) {
                    val (x, y) = point(i)
                    s.moveTo(x, y, pressure(i))
                    i++
                }
            }
            canvas.save()
            canvas.clipRect(s.takeDirty())
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            s.drawInto(canvas)
            canvas.restore()
        }

        val reference = configured().also { feed(it, 220) }
        val expected = blank().also { reference.drawInto(Canvas(it)) }

        assertSamePixels(expected, screen)
    }

    @Test
    fun `the dirty rectangle of a long stroke stays small`() {
        val s = configured().also { it.chunked = true }
        feed(s, 400)
        s.takeDirty()

        val (x, y) = point(401)
        s.moveTo(x, y, pressure(401))
        val dirty = Rect(s.takeDirty())
        val whole = Rect(s.bounds())

        val dirtyArea = dirty.width().toLong() * dirty.height()
        val wholeArea = whole.width().toLong() * whole.height()
        assertThat(dirtyArea * 8).isLessThan(wholeArea)
        // It still has to reach the newest point, or the tip would never appear.
        assertThat(dirty.contains(x.toInt(), y.toInt())).isTrue()
    }
}

/**
 * The pen tip is drawn where the pen is about to be, not where the last sample
 * says it was. The display shows a frame roughly one refresh after the input
 * arrived, so a stroke that ends at the last sample always looks like it trails
 * the pen by that much travel. The prediction is only ever drawn: it must not
 * become part of the stroke that is saved.
 */
@RunWith(RobolectricTestRunner::class)
class WetStrokePredictionTest {

    private fun stroke() = WetStroke().apply { width = 10f; colour = Color.BLACK; chunked = true }

    private fun bitmap() = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)

    private fun inkNear(bmp: Bitmap, x: Int, y: Int, r: Int = 3): Boolean =
        (x - r..x + r).any { xx -> (y - r..y + r).any { yy -> Color.alpha(bmp.getPixel(xx, yy)) > 40 } }

    @Test
    fun `a predicted tip is drawn ahead of the last sample`() {
        val s = stroke()
        s.start(50f, 100f)
        for (x in 60..120 step 10) s.moveTo(x.toFloat(), 100f)

        val before = bitmap().also { s.drawInto(Canvas(it)) }
        assertThat(inkNear(before, 150, 100)).isFalse()

        s.predictTo(160f, 100f, 0.5f)
        val after = bitmap().also { s.drawInto(Canvas(it)) }
        assertThat(inkNear(after, 150, 100)).isTrue()
    }

    @Test
    fun `clearing the prediction takes it off the screen again`() {
        val s = stroke()
        s.start(50f, 100f)
        for (x in 60..120 step 10) s.moveTo(x.toFloat(), 100f)
        s.predictTo(160f, 100f, 0.5f)
        s.clearPrediction()

        val bmp = bitmap().also { s.drawInto(Canvas(it)) }
        assertThat(inkNear(bmp, 150, 100)).isFalse()
    }

    @Test
    fun `a prediction never becomes part of the stroke that is saved`() {
        val s = stroke()
        s.start(50f, 100f)
        for (x in 60..120 step 10) s.moveTo(x.toFloat(), 100f)
        val pointsBefore = s.pointsSnapshot().size
        val segmentsBefore = s.buildRenderSegments().size

        s.predictTo(160f, 100f, 0.5f)

        assertThat(s.pointsSnapshot().size).isEqualTo(pointsBefore)
        assertThat(s.buildRenderSegments().size).isEqualTo(segmentsBefore)
    }

    @Test
    fun `the dirty rectangle reaches the predicted tip and the place it left`() {
        val s = stroke()
        s.start(50f, 100f)
        for (x in 60..120 step 10) s.moveTo(x.toFloat(), 100f)
        s.takeDirty()

        s.predictTo(160f, 100f, 0.5f)
        val first = Rect(s.takeDirty())
        assertThat(first.contains(160, 100)).isTrue()

        s.predictTo(200f, 100f, 0.5f)
        val second = Rect(s.takeDirty())
        assertThat(second.contains(200, 100)).isTrue()
        // The old predicted tip must be repainted, or a ghost is left behind.
        assertThat(second.contains(160, 100)).isTrue()
    }
}
