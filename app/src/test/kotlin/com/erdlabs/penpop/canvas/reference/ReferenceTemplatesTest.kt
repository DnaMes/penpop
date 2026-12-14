// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas.reference

import android.graphics.Bitmap
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A template that touches its own edge reads as "cut off" on the paper: a
 * 7-year-old tester said so of many of the pages (issue #44). Every page must
 * leave a margin of blank canvas on all four sides.
 */
@RunWith(RobolectricTestRunner::class)
class ReferenceTemplatesTest {

    private val size = 800

    /** Smallest distance in px between any inked pixel and the canvas edge. */
    private fun margin(bitmap: Bitmap): Int {
        var left = bitmap.width
        var top = bitmap.height
        var right = 0
        var bottom = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if ((bitmap.getPixel(x, y) ushr 24) != 0) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        require(right >= left) { "template rendered nothing" }
        return minOf(left, top, bitmap.width - 1 - right, bitmap.height - 1 - bottom)
    }

    @Test
    fun `every template leaves a margin on all four sides`() {
        val tooTight = ReferenceTemplates.ALL
            .associate { it.id to margin(it.render(size, size)) }
            .filterValues { it < size * MIN_MARGIN_FRACTION }
        assertThat(tooTight).isEmpty()
    }

    @Test
    fun `template ids are unique`() {
        val ids = ReferenceTemplates.ALL.map { it.id }
        assertThat(ids).containsNoDuplicates()
    }

    @Test
    fun `withMargin centres the picture on a larger transparent canvas`() {
        val src = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888)
        src.eraseColor(0xFF000000.toInt())
        val padded = ReferenceImageHelper.withMargin(src, 0.1f)
        assertThat(padded.width).isEqualTo(120)
        assertThat(padded.height).isEqualTo(60)
        assertThat(padded.getPixel(0, 0) ushr 24).isEqualTo(0)
        assertThat(padded.getPixel(60, 30) ushr 24).isEqualTo(255)
    }

    @Test
    fun `sample size halves until both sides fit`() {
        assertThat(ReferenceImageHelper.sampleSizeFor(1000, 800, 2560)).isEqualTo(1)
        assertThat(ReferenceImageHelper.sampleSizeFor(4000, 3000, 2560)).isEqualTo(2)
        assertThat(ReferenceImageHelper.sampleSizeFor(12000, 3000, 2560)).isEqualTo(8)
    }

    private companion object {
        const val MIN_MARGIN_FRACTION = 0.04f
    }
}
