// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MorphologyTest {

    /** Builds a mask from rows of '#' (true) and '.' (false). */
    private fun maskOf(vararg rows: String): Triple<BooleanArray, Int, Int> {
        val h = rows.size
        val w = rows[0].length
        val mask = BooleanArray(w * h)
        for (y in 0 until h) for (x in 0 until w) mask[y * w + x] = rows[y][x] == '#'
        return Triple(mask, w, h)
    }

    private fun render(mask: BooleanArray, w: Int, h: Int): List<String> =
        (0 until h).map { y ->
            (0 until w).map { x -> if (mask[y * w + x]) '#' else '.' }.joinToString("")
        }

    @Test
    fun `radius zero returns an equal mask`() {
        val (mask, w, h) = maskOf(
            ".....",
            "..#..",
            ".....",
        )
        val out = Morphology.dilate(mask, w, h, radius = 0)
        assertThat(render(out, w, h)).containsExactly(".....", "..#..", ".....").inOrder()
    }

    @Test
    fun `radius one grows a single pixel into a plus shape`() {
        val (mask, w, h) = maskOf(
            ".....",
            "..#..",
            ".....",
        )
        val out = Morphology.dilate(mask, w, h, radius = 1)
        // Chebyshev (square) structuring element — a 3x3 block.
        assertThat(render(out, w, h)).containsExactly(".###.", ".###.", ".###.").inOrder()
    }

    @Test
    fun `dilation bridges a one pixel gap in a line`() {
        // This is the mechanism behind gap closing.
        val (mask, w, h) = maskOf("##.##")
        val out = Morphology.dilate(mask, w, h, radius = 1)
        assertThat(render(out, w, h)).containsExactly("#####")
    }

    @Test
    fun `dilation does not bridge a gap wider than twice the radius`() {
        val (mask, w, h) = maskOf("#....#")
        val out = Morphology.dilate(mask, w, h, radius = 1)
        assertThat(render(out, w, h)).containsExactly("##..##")
    }

    @Test
    fun `dilation clamps at the edges without wrapping`() {
        val (mask, w, h) = maskOf(
            "#..",
            "...",
            "...",
        )
        val out = Morphology.dilate(mask, w, h, radius = 1)
        // Must not wrap around to the right column or the bottom row.
        assertThat(render(out, w, h)).containsExactly("##.", "##.", "...").inOrder()
    }

    @Test
    fun `input mask is not mutated`() {
        val (mask, w, h) = maskOf("..#..")
        val before = mask.copyOf()
        Morphology.dilate(mask, w, h, radius = 2)
        assertThat(mask).isEqualTo(before)
    }

    @Test
    fun `empty mask stays empty`() {
        val (mask, w, h) = maskOf("...", "...")
        val out = Morphology.dilate(mask, w, h, radius = 3)
        assertThat(out.any { it }).isFalse()
    }
}
