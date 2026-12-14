// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.erdlabs.penpop.export.vector.GrainTone
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GrainTest {

    /** The mean alpha the mask leaves on a fully opaque patch. */
    private fun meanAlpha(brush: BrushType): Double {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), Grain.maskPaint(brush, Matrix())!!)
        val px = IntArray(size * size)
        bmp.getPixels(px, 0, size, 0, 0, size, size)
        return px.sumOf { (it ushr 24).toDouble() } / px.size / 255.0
    }

    @Test
    fun `the export's tone constants are the mean of the masks`() {
        // If a tile is retuned these fail, and the SVG export would no longer sit
        // at the tone of the screen.
        assertThat(meanAlpha(BrushType.PENCIL)).isWithin(0.01).of(GrainTone.PENCIL.toDouble())
        assertThat(meanAlpha(BrushType.CHARCOAL)).isWithin(0.01).of(GrainTone.CHARCOAL.toDouble())
    }

    @Test
    fun `only pencil and charcoal have a grain`() {
        assertThat(Grain.has(BrushType.PENCIL)).isTrue()
        assertThat(Grain.has(BrushType.CHARCOAL)).isTrue()
        assertThat(Grain.has(BrushType.PEN)).isFalse()
        assertThat(Grain.has(BrushType.FOUNTAIN_PEN)).isFalse()
        assertThat(Grain.maskPaint(BrushType.PEN, Matrix())).isNull()
    }

    @Test
    fun `the grain is deterministic and the same mask lands on the same paper spot at any scale`() {
        // A drawing's replay must reproduce it (the log's promise): two renders of
        // the same stroke must agree, and the pattern must be anchored to the paper
        // rather than to the canvas, so a 2x render holds the same mask values.
        fun render(scale: Float): IntArray {
            val size = (64 * scale).toInt()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.BLACK)
            c.drawRect(0f, 0f, size.toFloat(), size.toFloat(),
                Grain.maskPaint(BrushType.PENCIL, Matrix().apply { setScale(scale, scale) })!!)
            return IntArray(size * size).also { bmp.getPixels(it, 0, size, 0, 0, size, size) }
        }
        assertThat(render(1f)).isEqualTo(render(1f))
        val one = render(1f)
        val two = render(2f)
        // Each document pixel's mask value equals the 2x pixels covering it (nearest sampling
        // would; bilinear blurs slightly) within a small tolerance.
        var gap = 0L
        for (y in 0 until 64) for (x in 0 until 64) {
            gap += kotlin.math.abs((one[y * 64 + x] ushr 24) - (two[y * 2 * 128 + x * 2] ushr 24))
        }
        assertThat(gap.toFloat() / (64 * 64)).isLessThan(40f)
    }

    @Test
    fun `the same brush, colour and matrix reuse one shader, and any change builds a new one`() {
        val a = Paint(); val b = Paint(); val c = Paint(); val d = Paint()
        val m = Matrix().apply { setScale(0.95f, 0.95f) }
        Grain.apply(a, BrushType.PENCIL, Color.BLACK, m)
        Grain.apply(b, BrushType.PENCIL, Color.BLACK, Matrix(m))
        assertThat(b.shader).isSameInstanceAs(a.shader)

        Grain.apply(c, BrushType.PENCIL, Color.RED, m)
        assertThat(c.shader).isNotSameInstanceAs(a.shader)
        Grain.apply(d, BrushType.PENCIL, Color.RED, Matrix().apply { setScale(2f, 2f) })
        assertThat(d.shader).isNotSameInstanceAs(c.shader)
    }
}
