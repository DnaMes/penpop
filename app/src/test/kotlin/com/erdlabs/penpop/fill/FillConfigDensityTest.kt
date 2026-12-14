// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Density scaling of the spatial fill parameters.
 *
 * [FillConfig.gapSize] and [FillConfig.dilation] are pixel counts. Calibrated
 * once on a 320 dpi tablet and then shipped unchanged, they close a physically
 * smaller gap on a denser screen — so a drawing whose outline gaps close on one
 * device can leak on another. That is exactly the failure this project exists
 * to remove, which makes this scaling a correctness concern, not polish.
 *
 * [FillConfig.tolerance] is a colour-channel distance and [runawayThreshold] a
 * fraction of area. Neither is spatial and neither may be scaled.
 */
class FillConfigDensityTest {

    @Test
    fun `at the reference density the calibrated values are unchanged`() {
        val c = FillConfig.forDensity(FillConfig.REFERENCE_DENSITY_DPI.toFloat())
        assertThat(c).isEqualTo(FillConfig.KID_DEFAULT)
    }

    @Test
    fun `a coarser screen needs fewer pixels for the same physical gap`() {
        // 213 dpi (Fire HD 8) against the 320 dpi reference: ratio 0.666.
        val c = FillConfig.forDensity(213f)
        assertThat(c.gapSize).isLessThan(FillConfig.KID_DEFAULT.gapSize)
        assertThat(c.dilation).isAtMost(FillConfig.KID_DEFAULT.dilation)
    }

    @Test
    fun `a denser screen needs more pixels for the same physical gap`() {
        val c = FillConfig.forDensity(640f)
        assertThat(c.gapSize).isGreaterThan(FillConfig.KID_DEFAULT.gapSize)
        assertThat(c.dilation).isGreaterThan(FillConfig.KID_DEFAULT.dilation)
    }

    @Test
    fun `the physical gap stays within half a pixel across real device densities`() {
        // The point of the exercise: the same physical opening, whatever the
        // screen. 3 px at 320 dpi is 0.238 mm.
        val referenceMm = FillConfig.KID_DEFAULT.gapSize * 25.4f /
            FillConfig.REFERENCE_DENSITY_DPI
        for (dpi in listOf(160f, 213f, 240f, 320f, 420f, 480f, 640f)) {
            val mm = FillConfig.forDensity(dpi).gapSize * 25.4f / dpi
            val toleranceMm = 0.5f * 25.4f / dpi   // half a pixel, in mm
            assertThat(Math.abs(mm - referenceMm)).isLessThan(toleranceMm + 1e-4f)
        }
    }

    @Test
    fun `gap closing never rounds away to nothing`() {
        // gapSize 0 disables gap bridging entirely, which would silently turn
        // off the feature on very coarse screens rather than degrade it.
        for (dpi in listOf(80f, 120f, 160f)) {
            assertThat(FillConfig.forDensity(dpi).gapSize).isAtLeast(1)
        }
    }

    @Test
    fun `tolerance and the runaway threshold are never scaled`() {
        for (dpi in listOf(120f, 213f, 320f, 640f)) {
            val c = FillConfig.forDensity(dpi)
            assertThat(c.tolerance).isEqualTo(FillConfig.KID_DEFAULT.tolerance)
            assertThat(c.runawayThreshold).isEqualTo(FillConfig.KID_DEFAULT.runawayThreshold)
        }
    }

    @Test
    fun `a nonsensical density falls back to the calibrated defaults`() {
        // DisplayMetrics has been seen reporting 0 on some emulators; dividing
        // by it would produce a zero or infinite gapSize.
        assertThat(FillConfig.forDensity(0f)).isEqualTo(FillConfig.KID_DEFAULT)
        assertThat(FillConfig.forDensity(-1f)).isEqualTo(FillConfig.KID_DEFAULT)
    }
}
