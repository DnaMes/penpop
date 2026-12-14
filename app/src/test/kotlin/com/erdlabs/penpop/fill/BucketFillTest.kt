// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import android.graphics.Bitmap
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.LayerRole
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BucketFillTest {

    private val red = 0xFFFF0000.toInt()
    private val black = 0xFF000000.toInt()
    private val transparent = 0x00000000

    /**
     * Builds a drawing whose LINE layer is described by rows of '#' and '.'.
     *
     * Only safe for tests that return before gap-closing matters (tapping on a
     * line, tapping out of bounds). Any test that actually floods must use
     * [boxOnLargeCanvas]: KID_DEFAULT.gapSize is 3, which on a fixture a few
     * rows tall dilates the fence straight over the seed.
     */
    private fun drawingWithLine(vararg rows: String): Drawing {
        val h = rows.size
        val w = rows[0].length
        val drawing = Drawing.createKidMode(w, h)
        val line = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            line[y * w + x] = if (rows[y][x] == '#') black else transparent
        }
        drawing.writePixels(drawing.layerOf(LayerRole.LINE), line)
        return drawing
    }

    private fun paintOf(d: Drawing) = d.readPixels(d.layerOf(LayerRole.PAINT))

    // A box that occupies a small part of a much larger canvas, so that
    // "filled the shape" and "leaked across the canvas" are far apart in
    // coverage and an assertion can distinguish them.
    private val CANVAS_W = 80
    private val CANVAS_H = 60
    private val BOX_L = 10
    private val BOX_T = 10
    private val BOX_R = 39   // inclusive
    private val BOX_B = 29   // inclusive
    private val BOX_SEED_X = 25
    private val BOX_SEED_Y = 20

    /**
     * Draws a rectangular outline on a large canvas, optionally omitting
     * [gapRows] rows from the right-hand wall to create an opening.
     */
    private fun boxOnLargeCanvas(gapRows: Int): Drawing {
        val d = Drawing.createKidMode(CANVAS_W, CANVAS_H)
        val line = IntArray(CANVAS_W * CANVAS_H)
        val gapFrom = BOX_T + 5
        val gapTo = gapFrom + gapRows - 1
        for (y in BOX_T..BOX_B) {
            for (x in BOX_L..BOX_R) {
                val onEdge = y == BOX_T || y == BOX_B || x == BOX_L || x == BOX_R
                if (!onEdge) continue
                val inGap = x == BOX_R && gapRows > 0 && y in gapFrom..gapTo
                if (!inGap) line[y * CANVAS_W + x] = black
            }
        }
        d.writePixels(d.layerOf(LayerRole.LINE), line)
        return d
    }

    /**
     * The same box, divided by an internal wall with a single opening
     * [openingHeight] pixels tall. Both chambers lie inside one closed outline,
     * so a correct fill seeded in the left chamber colours the right one too.
     *
     * This is the narrow-pocket case: gap bridging dilates the fence by
     * `gapSize` on each side, which seals any passage narrower than
     * `2 * gapSize + 1` and leaves everything behind it unfilled.
     */
    private fun boxWithInternalWall(openingHeight: Int): Drawing {
        val d = boxOnLargeCanvas(gapRows = 0)
        val line = d.readPixels(d.layerOf(LayerRole.LINE))
        val wallX = 30
        val openFrom = (BOX_T + BOX_B) / 2 - openingHeight / 2
        val openTo = openFrom + openingHeight - 1
        for (y in (BOX_T + 1) until BOX_B) {
            if (y in openFrom..openTo) continue
            line[y * CANVAS_W + wallX] = black
        }
        d.writePixels(d.layerOf(LayerRole.LINE), line)
        return d
    }

    /** Coloured pixels in the chamber to the right of the internal wall. */
    private fun colouredBehindWall(paint: IntArray): Int {
        var n = 0
        for (y in (BOX_T + 1) until BOX_B) {
            for (x in 31 until BOX_R) {
                if (paint[y * CANVAS_W + x] == red) n++
            }
        }
        return n
    }

    /** Count of coloured pixels lying outside the box outline. */
    private fun colouredOutsideBox(paint: IntArray): Int {
        var n = 0
        for (y in 0 until CANVAS_H) {
            for (x in 0 until CANVAS_W) {
                val inside = x in BOX_L..BOX_R && y in BOX_T..BOX_B
                if (!inside && paint[y * CANVAS_W + x] == red) n++
            }
        }
        return n
    }

    @Test
    fun `fill lands on the PAINT layer`() = runTest {
        // Uses the large-canvas fixture: KID_DEFAULT.gapSize is 3, which on a
        // fixture only a few rows tall would dilate the fence over the seed
        // itself and fill nothing.
        val d = boxOnLargeCanvas(gapRows = 0)
        val result = BucketFill(FillConfig.KID_DEFAULT.copy(dilation = 0))
            .fill(d, docX = BOX_SEED_X, docY = BOX_SEED_Y, colorArgb = red)
        assertThat(result).isInstanceOf(FillResult.Filled::class.java)
        assertThat(paintOf(d)[BOX_SEED_Y * CANVAS_W + BOX_SEED_X]).isEqualTo(red)
    }

    @Test
    fun `fill never modifies the LINE layer`() = runTest {
        // The structural guarantee. Fossify cannot make this claim.
        val d = boxOnLargeCanvas(gapRows = 0)
        val lineBefore = d.readPixels(d.layerOf(LayerRole.LINE))
        BucketFill(FillConfig.KID_DEFAULT).fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        assertThat(d.readPixels(d.layerOf(LayerRole.LINE)).toList())
            .isEqualTo(lineBefore.toList())
    }

    @Test
    fun `fill stays inside a closed outline`() = runTest {
        val d = boxOnLargeCanvas(gapRows = 0)
        BucketFill(FillConfig.KID_DEFAULT).fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        val paint = paintOf(d)
        // Interior filled.
        assertThat(paint[BOX_SEED_Y * CANVAS_W + BOX_SEED_X]).isEqualTo(red)
        // The far corner of the canvas is untouched.
        assertThat(paint[0]).isEqualTo(transparent)
    }

    @Test
    fun `gap closing keeps the fill inside a shape with a small hole`() = runTest {
        // Scenario B from the spec: a hand-drawn shape with a small opening.
        // Without gap closing this floods the whole canvas.
        //
        // The canvas is deliberately much larger than the shape. On a canvas
        // that barely contains the shape, "filled correctly" and "leaked
        // everywhere" differ by only a few percent, so the assertion cannot
        // tell them apart.
        val d = boxOnLargeCanvas(gapRows = 2)
        val config = FillConfig(tolerance = 48, gapSize = 3, dilation = 0, runawayThreshold = 0.5f)
        val result = BucketFill(config).fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        assertThat(result).isInstanceOf(FillResult.Filled::class.java)

        val paint = paintOf(d)
        // The interior is coloured.
        assertThat(paint[BOX_SEED_Y * CANVAS_W + BOX_SEED_X]).isEqualTo(red)
        // Nothing escaped: no coloured pixel outside the box bounds.
        assertThat(colouredOutsideBox(paint)).isEqualTo(0)
    }

    @Test
    fun `gap closing fills the same area as an equivalent closed shape`() = runTest {
        // The strongest statement of correctness: bridging a gap must produce
        // exactly the result the shape would have had if it were closed.
        val config = FillConfig(tolerance = 48, gapSize = 3, dilation = 0, runawayThreshold = 0.5f)

        val closed = boxOnLargeCanvas(gapRows = 0)
        BucketFill(config).fill(closed, BOX_SEED_X, BOX_SEED_Y, red)

        val gapped = boxOnLargeCanvas(gapRows = 2)
        BucketFill(config).fill(gapped, BOX_SEED_X, BOX_SEED_Y, red)

        assertThat(paintOf(gapped).count { it == red })
            .isEqualTo(paintOf(closed).count { it == red })
    }

    @Test
    fun `a gap wider than the configured gap size triggers the runaway guard`() = runTest {
        // The opening is wider than gapSize can bridge, so the fill escapes and
        // floods the canvas. On a large canvas that is unambiguously over the
        // threshold, which is what makes this assertion meaningful.
        val config = FillConfig(tolerance = 48, gapSize = 2, dilation = 0, runawayThreshold = 0.5f)
        val d = boxOnLargeCanvas(gapRows = 10)
        val result = BucketFill(config).fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        assertThat(result).isInstanceOf(FillResult.NeedsConfirmation::class.java)
    }

    @Test
    fun `the runaway guard does not apply the fill until confirmed`() = runTest {
        val config = FillConfig(tolerance = 48, gapSize = 0, dilation = 0, runawayThreshold = 0.5f)
        val d = drawingWithLine(
            "....",
            "....",
        )
        val result = BucketFill(config).fill(d, 1, 1, red)
        assertThat(result).isInstanceOf(FillResult.NeedsConfirmation::class.java)

        // Nothing changed yet.
        assertThat(paintOf(d).none { it == red }).isTrue()

        // Applying it does change the layer.
        (result as FillResult.NeedsConfirmation).apply()
        assertThat(paintOf(d).any { it == red }).isTrue()
    }

    @Test
    fun `dilation extends the fill under the line to remove halos`() = runTest {
        val noDilation = FillConfig(tolerance = 0, gapSize = 0, dilation = 0, runawayThreshold = 1f)
        val withDilation = FillConfig(tolerance = 0, gapSize = 0, dilation = 1, runawayThreshold = 1f)

        val plain = boxOnLargeCanvas(gapRows = 0)
        BucketFill(noDilation).fill(plain, BOX_SEED_X, BOX_SEED_Y, red)
        val plainCount = paintOf(plain).count { it == red }

        val grown = boxOnLargeCanvas(gapRows = 0)
        BucketFill(withDilation).fill(grown, BOX_SEED_X, BOX_SEED_Y, red)
        val grownCount = paintOf(grown).count { it == red }

        assertThat(grownCount).isGreaterThan(plainCount)
    }

    @Test
    fun `tapping outside the document returns OutOfBounds`() = runTest {
        val d = drawingWithLine("....", "....")
        val result = BucketFill(FillConfig.KID_DEFAULT).fill(d, docX = 99, docY = 0, colorArgb = red)
        assertThat(result).isEqualTo(FillResult.OutOfBounds)
    }

    @Test
    fun `tapping directly on a line fills nothing`() = runTest {
        val d = drawingWithLine(
            "####",
            "#..#",
            "####",
        )
        val result = BucketFill(FillConfig.KID_DEFAULT).fill(d, docX = 0, docY = 0, colorArgb = red)
        assertThat(result).isEqualTo(FillResult.NothingToFill)
    }

    @Test
    fun `filling an already identical colour reports nothing to fill`() = runTest {
        val d = boxOnLargeCanvas(gapRows = 0)
        val fill = BucketFill(FillConfig.KID_DEFAULT)
        fill.fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        val second = fill.fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        assertThat(second).isEqualTo(FillResult.NothingToFill)
    }

    @Test
    fun `a full canvas fill completes in reasonable time`() = runTest {
        // 1600x2560 is the target device resolution.
        val d = Drawing(
            width = 1600,
            height = 2560,
            layers = mutableListOf(
                Layer(
                    Bitmap.createBitmap(1600, 2560, Bitmap.Config.ARGB_8888),
                    LayerRole.PAINT, "Farbe",
                ),
                Layer(
                    Bitmap.createBitmap(1600, 2560, Bitmap.Config.ARGB_8888),
                    LayerRole.LINE, "Linien",
                ),
            ),
        )
        val config = FillConfig(tolerance = 48, gapSize = 0, dilation = 0, runawayThreshold = 1f)
        val elapsed = kotlin.system.measureTimeMillis {
            BucketFill(config).fill(d, 800, 1280, red)
        }
        // Generous: Robolectric is far slower than the device. This is a
        // regression guard against accidental per-pixel JNI, not a benchmark.
        assertThat(elapsed).isLessThan(10_000L)
    }

    @Test
    fun `a narrow opening inside a closed outline is filled through`() = runTest {
        // The reported defect: the bucket colours "98 to 99 percent" and leaves
        // small white patches. Gap bridging dilates the fence by gapSize on
        // each side, so a passage narrower than 2 * gapSize + 1 is sealed and
        // the area behind it is never reached. KID_DEFAULT.gapSize is 3, so
        // anything under 7 px used to be lost.
        // dilation 0: stage 4 deliberately grows the region 2 px past the
        // outline so colour slides under the antialiased fringe, and on a
        // 1 px test outline that legitimately lands outside the box bounds.
        // Switching it off is what lets "nothing escaped" mean what it says.
        val d = boxWithInternalWall(openingHeight = 3)
        val result = BucketFill(FillConfig.KID_DEFAULT.copy(dilation = 0))
            .fill(d, BOX_SEED_X, BOX_SEED_Y, red)
        assertThat(result).isInstanceOf(FillResult.Filled::class.java)

        val paint = paintOf(d)
        // Seeded chamber is coloured.
        assertThat(paint[BOX_SEED_Y * CANVAS_W + BOX_SEED_X]).isEqualTo(red)
        // And so is the chamber behind the narrow opening.
        assertThat(colouredBehindWall(paint)).isGreaterThan(0)
        // Nothing escaped the outline.
        assertThat(colouredOutsideBox(paint)).isEqualTo(0)
    }

    @Test
    fun `a narrow opening fills the same area as a wide one`() = runTest {
        // Stronger than "some pixels behind the wall": the width of the
        // opening must not change the outcome at all.
        val narrow = boxWithInternalWall(openingHeight = 1)
        BucketFill(FillConfig.KID_DEFAULT).fill(narrow, BOX_SEED_X, BOX_SEED_Y, red)

        val wide = boxWithInternalWall(openingHeight = 11)
        BucketFill(FillConfig.KID_DEFAULT).fill(wide, BOX_SEED_X, BOX_SEED_Y, red)

        assertThat(colouredBehindWall(paintOf(narrow)))
            .isEqualTo(colouredBehindWall(paintOf(wide)))
    }

    @Test
    fun `tapping close to a line still fills`() = runTest {
        // A consequence of fencing on the real outline rather than the dilated
        // one: a tap within gapSize of a line used to land inside the dilated
        // fence and fill nothing at all.
        val d = boxOnLargeCanvas(gapRows = 0)
        val result = BucketFill(FillConfig.KID_DEFAULT)
            .fill(d, docX = BOX_L + 1, docY = BOX_SEED_Y, colorArgb = red)
        assertThat(result).isInstanceOf(FillResult.Filled::class.java)
        assertThat(paintOf(d)[BOX_SEED_Y * CANVAS_W + BOX_SEED_X]).isEqualTo(red)
    }

    @Test
    fun `bucket fill fences against background template ink lines`() = runTest {
        val d = Drawing.createKidMode(CANVAS_W, CANVAS_H)
        val bgBitmap = Bitmap.createBitmap(CANVAS_W, CANVAS_H, Bitmap.Config.ARGB_8888)
        val bgPixels = IntArray(CANVAS_W * CANVAS_H) { transparent }
        for (x in BOX_L..BOX_R) {
            bgPixels[BOX_T * CANVAS_W + x] = 0xFF334155.toInt()
            bgPixels[BOX_B * CANVAS_W + x] = 0xFF334155.toInt()
        }
        for (y in BOX_T..BOX_B) {
            bgPixels[y * CANVAS_W + BOX_L] = 0xFF334155.toInt()
            bgPixels[y * CANVAS_W + BOX_R] = 0xFF334155.toInt()
        }
        bgBitmap.setPixels(bgPixels, 0, CANVAS_W, 0, 0, CANVAS_W, CANVAS_H)
        d.setBackgroundReference(bgBitmap, name = "Template", opacity = 0.5f)

        val result = BucketFill(FillConfig.KID_DEFAULT.copy(dilation = 0))
            .fill(d, docX = BOX_SEED_X, docY = BOX_SEED_Y, colorArgb = red)

        assertThat(result).isInstanceOf(FillResult.Filled::class.java)
        val paint = paintOf(d)
        assertThat(paint[BOX_SEED_Y * CANVAS_W + BOX_SEED_X]).isEqualTo(red)
        assertThat(colouredOutsideBox(paint)).isEqualTo(0)
    }
}
