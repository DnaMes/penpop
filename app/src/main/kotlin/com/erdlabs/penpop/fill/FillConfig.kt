// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

/**
 * Tuning for [BucketFill].
 *
 * @param tolerance per-channel ARGB difference still considered "the same colour",
 *   0..255. Fossify hardcodes 1, which stops at the first antialiased ramp pixel.
 * @param gapSize how many pixels of opening in the line art the fill may bridge.
 *   Implemented as dilation of the fence mask before flooding.
 * @param dilation how far the finished fill region grows so the colour slides
 *   under the antialiased line fringe, removing halos.
 * @param runawayThreshold fraction of canvas area above which a fill is treated
 *   as a probable leak and must be confirmed by the user.
 */
data class FillConfig(
    val tolerance: Int,
    val gapSize: Int,
    val dilation: Int,
    val runawayThreshold: Float,
) {
    init {
        require(tolerance in 0..255) { "tolerance must be 0..255, was $tolerance" }
        require(gapSize >= 0) { "gapSize must be >= 0, was $gapSize" }
        require(dilation >= 0) { "dilation must be >= 0, was $dilation" }
        require(runawayThreshold in 0f..1f) {
            "runawayThreshold must be 0..1, was $runawayThreshold"
        }
    }

    companion object {
        /**
         * Starting point for kid mode.
         *
         * [tolerance] was calibrated against [FillFixtures.antialiasedBox] by
         * sweeping tolerance 0..160 through [ScanlineFill.fill]: filled area
         * stayed at 16 (the white interior only) through tolerance 126, then
         * jumped to 36 (interior + the full mid-grey antialiased ring) at
         * tolerance 127 and stayed there through 160. White (0xFFFFFFFF) and
         * the ring's grey (0xFF808080) differ by exactly 127 per channel, so
         * 127 is the smallest tolerance that bridges the ramp without missing
         * it — not an approximation, the exact channel delta. 48 (the prior
         * provisional value) filled only the interior and left the grey ring
         * unfilled, which is precisely the antialiasing gap this project
         * exists to fix.
         *
         * [runawayThreshold] was lowered from 0.80 to 0.50 after simulation
         * showed real runaway fills frequently landing near 78% coverage,
         * under the old threshold, so the guard would not have fired.
         */
        val KID_DEFAULT = FillConfig(
            tolerance = 127,
            gapSize = 3,
            dilation = 2,
            runawayThreshold = 0.50f,
        )

        /**
         * The screen [KID_DEFAULT] was calibrated on: the Lenovo TB336FU, whose
         * physical density is 320 dpi.
         */
        const val REFERENCE_DENSITY_DPI = 320

        /**
         * [KID_DEFAULT] rescaled so its spatial parameters keep the same
         * *physical* size on a screen of [densityDpi].
         *
         * [gapSize] and [dilation] are pixel counts, so shipping the calibrated
         * numbers unchanged means a denser screen bridges a physically smaller
         * gap: a drawing whose outline gaps close on one tablet can leak on
         * another. Across the two test devices the density ratio is 1.5x
         * (320 vs 213 dpi), which is more than enough to change the outcome.
         *
         * [tolerance] is deliberately NOT scaled — it is a per-channel colour
         * distance, and the white-to-mid-grey delta is 127 on every screen.
         * [runawayThreshold] is a fraction of area and is likewise unaffected.
         * Scaling either would break the calibration rather than preserve it.
         *
         * This lives here, as pure arithmetic, rather than reading
         * `DisplayMetrics` directly: the fill package has no Android imports at
         * all, which is what lets its tests run on the JVM without a device.
         * The caller resolves the density and passes the number in.
         *
         * A non-positive [densityDpi] returns [KID_DEFAULT] unchanged —
         * `DisplayMetrics` has been observed reporting 0, and dividing by it
         * would yield a zero or infinite gap.
         */
        fun forDensity(densityDpi: Float): FillConfig {
            if (densityDpi <= 0f) return KID_DEFAULT
            val scale = densityDpi / REFERENCE_DENSITY_DPI

            // Round to nearest, but never to zero: gapSize 0 disables gap
            // bridging outright, which would silently switch the feature off on
            // a coarse screen instead of degrading it gracefully.
            fun scalePixels(value: Int, floor: Int): Int =
                if (value == 0) 0 else Math.round(value * scale).coerceAtLeast(floor)

            return KID_DEFAULT.copy(
                gapSize = scalePixels(KID_DEFAULT.gapSize, floor = 1),
                dilation = scalePixels(KID_DEFAULT.dilation, floor = 1),
            )
        }
    }
}
