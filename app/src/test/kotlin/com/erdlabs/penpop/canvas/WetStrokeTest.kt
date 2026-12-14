// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The in-progress stroke, as a plain [android.graphics.Path].
 *
 * This replaces androidx.ink's front-buffered `InProgressStrokesView` for the
 * WET portion of a stroke only. Measured on the Lenovo with the same synthetic
 * swipe through both apps:
 *
 * | | Fossify Paint | PenPop with ink |
 * | --- | --- | --- |
 * | frames rendered | 364 | 7 |
 * | janky | 0 % | 43 % |
 * | median frame | 5 ms | 22 ms |
 *
 * Ink was not dropping input — the stylus delivered 268 Hz and ink rendered
 * 265 Hz of it, reporting 2-5 ms input-to-view. The frames were lost after its
 * draw calls, inside the front-buffered path, which an app cannot reach.
 * Fossify, Simple Draw and dsandler/markers are all smooth on this hardware and
 * none of them uses ink, a front buffer, or motion prediction.
 *
 * Dried strokes still go into the layer bitmaps, so the bucket fill, the eraser
 * and the save format are untouched. Only the live stroke changes.
 */
@RunWith(RobolectricTestRunner::class)
class WetStrokeTest {

    private fun stroke() = WetStroke().apply { width = 6f; colour = Color.BLACK }

    @Test
    fun `a stroke starts empty and reports nothing to draw`() {
        assertThat(stroke().isEmpty).isTrue()
    }

    @Test
    fun `moving after a start makes the stroke drawable`() {
        val s = stroke()
        s.start(10f, 10f)
        s.moveTo(40f, 40f)
        assertThat(s.isEmpty).isFalse()
    }

    @Test
    fun `a started but unmoved stroke still draws, so a dot appears`() {
        // A child tapping without dragging expects a dot, not nothing. Fossify
        // handles this by seeding the path with a tiny segment on down.
        val s = stroke()
        s.start(10f, 10f)
        assertThat(s.isEmpty).isFalse()
    }

    @Test
    fun `reset clears the stroke`() {
        val s = stroke()
        s.start(10f, 10f)
        s.moveTo(40f, 40f)
        s.reset()
        assertThat(s.isEmpty).isTrue()
    }

    @Test
    fun `drawing a stroke marks pixels along its path`() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = stroke()
        s.start(10f, 50f)
        s.moveTo(50f, 50f)
        s.moveTo(90f, 50f)

        s.drawInto(canvas)

        // quadTo smooths through midpoints, so the line lands near y=50 across
        // the middle of the bitmap rather than exactly on the sampled points.
        val painted = (20 until 80).count { x ->
            (45..55).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(painted).isGreaterThan(30)
    }

    @Test
    fun `the drawn stroke uses the configured colour`() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = WetStroke().apply { width = 10f; colour = Color.RED }
        s.start(10f, 50f)
        s.moveTo(90f, 50f)

        s.drawInto(canvas)

        val hit = (20 until 80).firstNotNullOfOrNull { x ->
            (45..55).map { y -> bitmap.getPixel(x, y) }.firstOrNull { it != 0 }
        }
        assertThat(hit).isNotNull()
        assertThat(Color.red(hit!!)).isGreaterThan(200)
        assertThat(Color.green(hit)).isLessThan(80)
    }

    @Test
    fun `bounds cover the stroke and grow with it`() {
        val s = stroke()
        s.start(10f, 10f)
        s.moveTo(50f, 50f)
        val small = s.bounds()

        s.moveTo(90f, 90f)
        val large = s.bounds()

        assertThat(large.width()).isAtLeast(small.width())
        assertThat(large.right).isAtLeast(small.right)

        // NOT 90: quadTo ends each segment at the MIDPOINT toward the new
        // sample, using the previous one as the control point, so the path
        // trails the pen by half a segment. The final point lands once the next
        // sample arrives, or on lift. This is the smoothing working as
        // intended, and it is bounded by the sample interval - at the 268 Hz
        // this stylus delivers, half a segment is well under a millimetre.
        assertThat(large.right).isAtLeast(70)
    }

    /**
     * The drawn stroke must reach the pen, not stop half a segment behind it.
     *
     * quadTo ends each segment at the MIDPOINT toward the newest sample, using
     * the previous sample as the control point. That is what makes the curve
     * smooth, and it also means the committed path always trails the pen by
     * half a segment. At a slow hand that is invisible; at speed the samples
     * are far apart and the gap becomes the "not synchronous with the pen" the
     * user reported. Fossify has the identical behaviour, which is why it was
     * described as feeling similar.
     *
     * The fix is to draw the smoothed path AND a straight line from its end to
     * the live pen position, so the visible stroke ends under the tip. The
     * straight tail is replaced by real curve on the next sample and never
     * reaches the dried stroke.
     */
    @Test
    fun `the stroke reaches the newest sample, not the midpoint before it`() {
        val bitmap = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = WetStroke().apply { width = 8f; colour = Color.BLACK }

        // Widely spaced samples, as a fast hand produces.
        s.start(10f, 50f)
        s.moveTo(90f, 50f)
        s.moveTo(170f, 50f)
        s.drawInto(canvas)

        // There must be ink near the newest sample. Without the live tail the
        // path stops at x=130, the midpoint between 90 and 170.
        val atTip = (160..175).any { x ->
            (44..56).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(atTip).isTrue()
    }

    @Test
    fun `bounds include the live tip`() {
        val s = stroke()
        s.start(10f, 10f)
        s.moveTo(90f, 90f)
        assertThat(s.bounds().right).isAtLeast(90)
    }

    @Test
    fun `straight line mode ignores the path between down and up`() {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = WetStroke().apply { width = 6f; colour = Color.BLACK; straightLine = true }

        // A wandering hand: down at the left, a detour upward, up at the right.
        s.start(20f, 100f)
        s.moveTo(60f, 20f)
        s.moveTo(120f, 180f)
        s.moveTo(180f, 100f)
        s.drawInto(canvas)

        // Ink on the straight anchor-to-tip line.
        val onLine = (30 until 170).count { x ->
            (94..106).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(onLine).isGreaterThan(100)

        // Nothing where the hand actually wandered.
        assertThat(bitmap.getPixel(60, 20)).isEqualTo(0)
        assertThat(bitmap.getPixel(120, 180)).isEqualTo(0)
    }

    @Test
    fun `turning straight line off restores freehand smoothing`() {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = WetStroke().apply { width = 6f; colour = Color.BLACK; straightLine = false }

        s.start(20f, 100f)
        s.moveTo(100f, 30f)
        s.moveTo(180f, 100f)
        s.drawInto(canvas)

        // The detour is part of the stroke again.
        val nearDetour = (90..110).any { x ->
            (25..75).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(nearDetour).isTrue()
    }

    /**
     * Guards the incremental build in `commitSegment`.
     *
     * An earlier version of the pressure work rebuilt every segment of the
     * stroke inside `drawInto`, allocating one Path per point pair on every
     * frame: O(n) per frame and O(n²) of garbage across a stroke, which is the
     * jank the table above records being removed. The cost is invisible to a
     * correctness test — the picture looks identical — so this measures the
     * work instead: segment count must track points consumed, not points
     * multiplied by frames drawn.
     */
    @Test
    fun `redrawing a stroke does not rebuild segments already committed`() {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = stroke()

        s.start(10f, 10f)
        repeat(40) { i -> s.moveTo(10f + i * 8f, 10f + i * 4f) }

        val afterFirstDraw = s.buildRenderSegments().size
        repeat(30) { s.drawInto(canvas) }
        val afterManyDraws = s.buildRenderSegments().size

        // Thirty more frames add no segments: drawing consumes, never rebuilds.
        assertThat(afterManyDraws).isEqualTo(afterFirstDraw)

        // And the count stays proportional to the input, not to input x frames.
        assertThat(afterFirstDraw).isAtMost(42)
    }

    @Test
    fun `a stroke still renders after being redrawn many times`() {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = stroke()

        s.start(20f, 100f)
        s.moveTo(100f, 100f)
        s.moveTo(180f, 100f)
        repeat(10) { s.drawInto(canvas) }

        val onLine = (20..180).count { x ->
            (90..110).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(onLine).isGreaterThan(100)
    }

    @Test
    fun `a tap that never moves still draws a dot`() {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = stroke()

        s.start(100f, 100f)
        s.drawInto(canvas)

        val marked = (90..110).any { x ->
            (90..110).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(marked).isTrue()
    }
}
