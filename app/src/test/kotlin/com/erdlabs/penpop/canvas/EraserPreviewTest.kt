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
 * The eraser must show something while the pen is moving.
 *
 * Measured on the Lenovo with `dumpsys gfxinfo`, same swipe for both tools:
 *
 * | tool | frames rendered |
 * | --- | --- |
 * | brush | 364 |
 * | eraser | **2** |
 *
 * The eraser collected its path and applied the whole erasure on ACTION_UP, so
 * during the gesture nothing was drawn at all. That is not a slow erase — it is
 * an absent one, and it is why the eraser was reported as "extrem laggy" even
 * after coverage computation dropped from 959 ms to 2 ms. To a six-year-old,
 * "nothing happens while I rub" and "broken" are the same observation.
 *
 * [EraserPreview] is the counterpart to [WetStroke]: it draws the rubber's
 * track live, in view space, so the child sees the erasure follow the pen. The
 * committed erasure still happens on lift, against the layer bitmaps.
 */
@RunWith(RobolectricTestRunner::class)
class EraserPreviewTest {

    private fun preview() = EraserPreview().apply { width = 24f }

    @Test
    fun `a fresh preview has nothing to draw`() {
        assertThat(preview().isEmpty).isTrue()
    }

    @Test
    fun `starting the preview makes it drawable, so a tap shows a mark`() {
        val p = preview()
        p.start(10f, 10f)
        assertThat(p.isEmpty).isFalse()
    }

    @Test
    fun `reset clears the preview`() {
        val p = preview()
        p.start(10f, 10f)
        p.moveTo(50f, 50f)
        p.reset()
        assertThat(p.isEmpty).isTrue()
    }

    @Test
    fun `the preview paints along the rubber's track`() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // Paper under the rubber, so "erased" is visible as paint removed.
        canvas.drawColor(Color.BLACK)

        val p = preview().apply { paperColour = Color.WHITE }
        p.start(10f, 50f)
        p.moveTo(50f, 50f)
        p.moveTo(90f, 50f)
        p.drawInto(canvas)

        // Along the track the black artwork now shows paper white.
        val cleared = (20 until 80).count { x -> bitmap.getPixel(x, 50) == Color.WHITE }
        assertThat(cleared).isGreaterThan(30)
    }

    @Test
    fun `the preview leaves pixels outside its width alone`() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)

        val p = EraserPreview().apply { width = 10f; paperColour = Color.WHITE }
        p.start(10f, 50f)
        p.moveTo(90f, 50f)
        p.drawInto(canvas)

        // Well clear of a 10 px rubber centred on y=50.
        assertThat(bitmap.getPixel(50, 5)).isEqualTo(Color.BLACK)
        assertThat(bitmap.getPixel(50, 95)).isEqualTo(Color.BLACK)
    }

    @Test
    fun `bounds cover the track and grow with it`() {
        val p = preview()
        p.start(10f, 10f)
        p.moveTo(50f, 50f)
        val small = p.bounds()

        p.moveTo(90f, 90f)
        val large = p.bounds()

        assertThat(large.right).isAtLeast(small.right)
        // Padded by the rubber's own width so the redraw covers its round cap.
        assertThat(large.right).isAtLeast(70)
    }
}
