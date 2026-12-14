// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ColorMatchTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `identical colors match at zero tolerance`() {
        val c = argb(255, 10, 20, 30)
        assertThat(ColorMatch.matches(c, c, tolerance = 0)).isTrue()
    }

    @Test
    fun `colors differing by less than tolerance match`() {
        val a = argb(255, 100, 100, 100)
        val b = argb(255, 110, 100, 100)
        assertThat(ColorMatch.matches(a, b, tolerance = 16)).isTrue()
    }

    @Test
    fun `colors differing by more than tolerance do not match`() {
        val a = argb(255, 100, 100, 100)
        val b = argb(255, 140, 100, 100)
        assertThat(ColorMatch.matches(a, b, tolerance = 16)).isFalse()
    }

    @Test
    fun `alpha difference alone blocks a match`() {
        // This is Fossify defect 2: it masks only RGB, so these compare equal
        // and antialiased edge pixels are misclassified.
        val opaque = argb(255, 0, 0, 0)
        val transparent = argb(0, 0, 0, 0)
        assertThat(ColorMatch.matches(opaque, transparent, tolerance = 16)).isFalse()
    }

    @Test
    fun `fully transparent pixels match each other regardless of rgb`() {
        // Transparent pixels carry meaningless RGB; an empty PAINT layer is
        // all zeros but imported content may leave stale RGB behind.
        val a = argb(0, 255, 0, 0)
        val b = argb(0, 0, 0, 255)
        assertThat(ColorMatch.matches(a, b, tolerance = 0)).isTrue()
    }

    @Test
    fun `tolerance is applied per channel not summed`() {
        // 10 per channel must pass a tolerance of 16, even though the sum is 30.
        val a = argb(255, 100, 100, 100)
        val b = argb(255, 110, 110, 110)
        assertThat(ColorMatch.matches(a, b, tolerance = 16)).isTrue()
    }

    @Test
    fun `kid default tolerance absorbs a typical antialiased edge step`() {
        // An antialiased ramp steps roughly 30-60 per pixel across a 2-4px edge.
        val a = argb(255, 200, 200, 200)
        val b = argb(255, 170, 170, 170)
        assertThat(ColorMatch.matches(a, b, FillConfig.KID_DEFAULT.tolerance)).isTrue()
    }
}
