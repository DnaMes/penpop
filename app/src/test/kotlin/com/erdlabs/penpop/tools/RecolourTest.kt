// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The flower is drawn in black and should become red, edges and all.
 */
class RecolourTest {

    private val black = 0xFF000000.toInt()
    private val red = 0xFFE53935.toInt()
    private val transparent = 0x00000000
    private val halfBlack = 0x80000000.toInt()

    @Test
    fun `a solid stroke takes the new colour`() {
        val pixels = intArrayOf(black, black, transparent)
        val changed = Recolour.replace(pixels, sample = black, replacement = red)
        assertThat(changed).isEqualTo(2)
        assertThat(pixels.toList()).containsExactly(red, red, transparent).inOrder()
    }

    @Test
    fun `a soft edge keeps its own alpha`() {
        // The whole point. A stroke is one RGB at many alphas — pressure varies
        // opacity along it and the antialiased edge is a ramp. Matching on
        // alpha too would recolour the core and leave the edge behind.
        val edge = 0x33000000
        val pixels = intArrayOf(black, halfBlack, edge)
        Recolour.replace(pixels, sample = black, replacement = red)

        assertThat(pixels[0] ushr 24).isEqualTo(0xFF)
        assertThat(pixels[1] ushr 24).isEqualTo(0x80)
        assertThat(pixels[2] ushr 24).isEqualTo(0x33)
        pixels.forEach { assertThat(it and 0x00FFFFFF).isEqualTo(red and 0x00FFFFFF) }
    }

    @Test
    fun `a fully transparent pixel is never touched`() {
        val pixels = intArrayOf(transparent)
        assertThat(Recolour.replace(pixels, sample = transparent, replacement = red)).isEqualTo(0)
        assertThat(pixels[0]).isEqualTo(transparent)
    }

    @Test
    fun `another colour in the same layer is left alone`() {
        val blue = 0xFF1E88E5.toInt()
        val pixels = intArrayOf(black, blue)
        Recolour.replace(pixels, sample = black, replacement = red)
        assertThat(pixels[1]).isEqualTo(blue)
    }

    @Test
    fun `the tolerance is tight enough to keep neighbouring colours apart`() {
        // The fill's tolerance of 127 would sweep both of these into one.
        val red1 = 0xFFE53935.toInt()
        val red2 = 0xFFC62828.toInt()
        assertThat(Recolour.matches(red2, red1)).isFalse()
    }

    @Test
    fun `the tolerance still covers two near-identical composited pixels`() {
        val almostBlack = 0xFF0A0A0A.toInt()
        assertThat(Recolour.matches(almostBlack, black)).isTrue()
    }

    @Test
    fun `replacing a colour with itself changes nothing`() {
        val pixels = intArrayOf(black, halfBlack)
        assertThat(Recolour.replace(pixels, sample = black, replacement = black)).isEqualTo(0)
    }

    @Test
    fun `sampling reads the stored value, not what the eye sees`() {
        val pixels = intArrayOf(halfBlack)
        assertThat(Recolour.sampleAt(pixels, width = 1, height = 1, x = 0, y = 0))
            .isEqualTo(halfBlack)
    }

    @Test
    fun `sampling empty space returns null`() {
        val pixels = intArrayOf(transparent)
        assertThat(Recolour.sampleAt(pixels, 1, 1, 0, 0)).isNull()
    }

    @Test
    fun `sampling outside the document returns null`() {
        val pixels = intArrayOf(black)
        assertThat(Recolour.sampleAt(pixels, 1, 1, 5, 0)).isNull()
    }

    /** A 6x1 strip: two black blobs with a gap of paper between them. */
    private fun twoBlobs() = intArrayOf(black, black, transparent, transparent, black, black)

    @Test
    fun `only the patch under the tap changes colour`() {
        // The defect this replaced: tapping a black flower recoloured the black
        // house beside it too.
        val pixels = twoBlobs()
        val changed = Recolour.replaceRegion(pixels, width = 6, height = 1, x = 0, y = 0, replacement = red)

        assertThat(changed).isEqualTo(2)
        assertThat(pixels.toList())
            .containsExactly(red, red, transparent, transparent, black, black)
            .inOrder()
    }

    @Test
    fun `the other patch recolours on its own tap`() {
        val pixels = twoBlobs()
        Recolour.replaceRegion(pixels, 6, 1, x = 5, y = 0, replacement = red)
        assertThat(pixels.toList())
            .containsExactly(black, black, transparent, transparent, red, red)
            .inOrder()
    }

    @Test
    fun `a soft edge travels with its stroke instead of leaving a halo`() {
        // The edge is the same RGB at lower alpha. A walk that stopped at it
        // would recolour the core and leave the old colour ringing the shape.
        val edge = 0x33000000
        val pixels = intArrayOf(edge, black, black, edge)
        Recolour.replaceRegion(pixels, width = 4, height = 1, x = 1, y = 0, replacement = red)

        pixels.forEach { assertThat(it and 0x00FFFFFF).isEqualTo(red and 0x00FFFFFF) }
        assertThat(pixels[0] ushr 24).isEqualTo(0x33)
        assertThat(pixels[3] ushr 24).isEqualTo(0x33)
    }

    @Test
    fun `two strokes that touch are one patch`() {
        // Stated so the behaviour is a decision rather than a surprise: telling
        // them apart needs per-stroke geometry, which the document does not keep.
        val pixels = intArrayOf(black, black, black, black)
        val changed = Recolour.replaceRegion(pixels, 4, 1, x = 0, y = 0, replacement = red)
        assertThat(changed).isEqualTo(4)
    }

    @Test
    fun `tapping bare paper changes nothing`() {
        val pixels = intArrayOf(transparent, black)
        assertThat(Recolour.replaceRegion(pixels, 2, 1, x = 0, y = 0, replacement = red)).isEqualTo(0)
        assertThat(pixels[1]).isEqualTo(black)
    }

    @Test
    fun `a patch of another colour inside the region is left alone`() {
        val blue = 0xFF1E88E5.toInt()
        val pixels = intArrayOf(black, blue, black)
        Recolour.replaceRegion(pixels, 3, 1, x = 0, y = 0, replacement = red)
        assertThat(pixels.toList()).containsExactly(red, blue, black).inOrder()
    }
}
