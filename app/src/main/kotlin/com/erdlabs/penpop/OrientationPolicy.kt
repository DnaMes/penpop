// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

/**
 * Whether the system still honours a requested screen orientation.
 *
 * Android 16 (API 36) ignores orientation, resizability and aspect-ratio
 * requests on displays with a smallest width of 600 dp or more, for apps that
 * target API 36 and are not games. PenPop targets 36 and is not a game, so on
 * a tablet the "rotate" setting would silently do nothing.
 *
 * The old workaround — the `PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY`
 * opt-out — only postpones the problem: Google Play requires API 37 from
 * August 2027, and the opt-out is ignored there. So the app adapts to the
 * window instead (issue #67), and the setting is hidden where the request
 * would be dropped rather than left there as a control that does nothing.
 */
object OrientationPolicy {

    /** Android 16. */
    const val ANDROID_16 = 36

    /** The smallest width from which the platform ignores the request. */
    const val LARGE_SCREEN_SW_DP = 600

    /**
     * The smallest side of the display, in dp, from its size in pixels.
     *
     * Takes the display, never the window: in split screen the window can be
     * under 600 dp on a tablet that the platform still treats as large.
     * [fallbackDp] is the answer when the density is unknown.
     */
    fun smallestSideDp(widthPx: Int, heightPx: Int, densityDpi: Int, fallbackDp: Int): Int =
        // Configuration.densityDpi is 0 when unknown; dividing by it would throw.
        if (densityDpi <= 0) fallbackDp else minOf(widthPx, heightPx) * DENSITY_BASELINE_DPI / densityDpi

    /**
     * True when a requested orientation is still carried out.
     *
     * @param sdkInt the platform version the app runs on.
     * @param displaySmallestWidthDp the smallest side of the display (not the
     *   window), in dp; see [smallestSideDp].
     */
    fun orientationRequestsHonoured(sdkInt: Int, displaySmallestWidthDp: Int): Boolean =
        sdkInt < ANDROID_16 || displaySmallestWidthDp < LARGE_SCREEN_SW_DP

    private const val DENSITY_BASELINE_DPI = 160
}
