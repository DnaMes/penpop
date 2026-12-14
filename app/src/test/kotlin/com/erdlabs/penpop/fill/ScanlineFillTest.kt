// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ScanlineFillTest {

    private fun countTrue(mask: BooleanArray) = mask.count { it }

    @Test
    fun `fill stays inside a closed box`() {
        val pixels = FillFixtures.closedBox()
        val mask = ScanlineFill.fill(
            pixels, width = 8, height = 8,
            startX = 4, startY = 4, tolerance = 0, blocked = null,
        )
        // 6x6 interior
        assertThat(countTrue(mask)).isEqualTo(36)
        assertThat(FillFixtures.render(mask, 8)).containsExactly(
            "........",
            ".######.",
            ".######.",
            ".######.",
            ".######.",
            ".######.",
            ".######.",
            "........",
        ).inOrder()
    }

    @Test
    fun `fill leaks out through a gap when nothing blocks it`() {
        // Baseline: this is the failure mode gap closing exists to prevent.
        val pixels = FillFixtures.boxWithGap()
        val mask = ScanlineFill.fill(
            pixels, width = 8, height = 8,
            startX = 4, startY = 4, tolerance = 0, blocked = null,
        )
        // Escapes through row 3 and floods the surrounding white.
        assertThat(countTrue(mask)).isGreaterThan(36)
    }

    @Test
    fun `a blocked mask fences the fill even without matching colours`() {
        val pixels = IntArray(8 * 8) { FillFixtures.WHITE }
        val blocked = BooleanArray(8 * 8)
        // Vertical wall down column 4.
        for (y in 0 until 8) blocked[y * 8 + 4] = true

        val mask = ScanlineFill.fill(
            pixels, width = 8, height = 8,
            startX = 1, startY = 1, tolerance = 0, blocked = blocked,
        )
        // Columns 0..3 only, all 8 rows.
        assertThat(countTrue(mask)).isEqualTo(32)
        for (y in 0 until 8) {
            assertThat(mask[y * 8 + 3]).isTrue()
            assertThat(mask[y * 8 + 4]).isFalse()
            assertThat(mask[y * 8 + 5]).isFalse()
        }
    }

    @Test
    fun `starting on a blocked pixel fills nothing`() {
        val pixels = IntArray(4 * 4) { FillFixtures.WHITE }
        val blocked = BooleanArray(4 * 4) { true }
        val mask = ScanlineFill.fill(
            pixels, width = 4, height = 4,
            startX = 2, startY = 2, tolerance = 0, blocked = blocked,
        )
        assertThat(countTrue(mask)).isEqualTo(0)
    }

    @Test
    fun `out of bounds seed fills nothing instead of crashing`() {
        val pixels = IntArray(4 * 4) { FillFixtures.WHITE }
        assertThat(
            countTrue(ScanlineFill.fill(pixels, 4, 4, -1, 2, 0, null))
        ).isEqualTo(0)
        assertThat(
            countTrue(ScanlineFill.fill(pixels, 4, 4, 2, 99, 0, null))
        ).isEqualTo(0)
    }

    @Test
    fun `tolerance zero stops at an antialiased edge leaving a halo`() {
        // Documents the Fossify failure: with no tolerance the grey ramp is a
        // wall, so the fill stops one ring short of the line.
        val pixels = FillFixtures.antialiasedBox()
        val mask = ScanlineFill.fill(pixels, 8, 8, 4, 4, tolerance = 0, blocked = null)
        assertThat(countTrue(mask)).isEqualTo(16) // 4x4 core only
    }

    @Test
    fun `sufficient tolerance absorbs the antialiased ramp`() {
        val pixels = FillFixtures.antialiasedBox()
        // Grey 0x80 vs white 0xFF differ by 127 per channel.
        val mask = ScanlineFill.fill(pixels, 8, 8, 4, 4, tolerance = 130, blocked = null)
        assertThat(countTrue(mask)).isEqualTo(36) // interior + the grey ring
    }

    @Test
    fun `filling a large uniform buffer completes without stack overflow`() {
        // Recursive implementations die here; the scanline one must not.
        val w = 1000
        val h = 1000
        val pixels = IntArray(w * h) { FillFixtures.WHITE }
        val mask = ScanlineFill.fill(pixels, w, h, 500, 500, 0, null)
        assertThat(countTrue(mask)).isEqualTo(w * h)
    }
}
