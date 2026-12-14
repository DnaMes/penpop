// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.content.res.Resources
import android.util.DisplayMetrics

/**
 * One side of the app window, in pixels.
 *
 * The app is not pinned to landscape any more (issue #67), so it can run in a
 * portrait tablet or in a split-screen window, where the display is the whole
 * tablet and the window is a part of it. Sizes that follow the window (the
 * paper, the splash marks) read it here instead of from the display.
 */
object WindowSize {

    /**
     * The window side of [sideDp] dp, capped at the display side [displayPx].
     *
     * @param sideDp `Configuration.screenWidthDp` or `screenHeightDp`; 0 when unknown.
     * @param densityDpi `Configuration.densityDpi`; 0 when unknown.
     * @param fallbackDensity `DisplayMetrics.density`, used when [densityDpi] is unknown.
     * @param displayPx the matching side of the display; also the answer when [sideDp] is unknown.
     */
    fun sidePx(sideDp: Int, densityDpi: Int, fallbackDensity: Float, displayPx: Int): Int {
        if (sideDp <= 0) return displayPx
        val density =
            if (densityDpi > 0) densityDpi / DisplayMetrics.DENSITY_DEFAULT.toFloat() else fallbackDensity
        // Android reports whole dp, rounded down: a full-screen side comes back
        // a pixel or two short, which would leave a hairline at the edge.
        if (sideDp >= (displayPx / density).toInt()) return displayPx
        return (sideDp * density).toInt()
    }

    /**
     * Width of the paper a drawing gets: the view's own width, grown to the
     * window only when the menus leave the layout while drawing (the view is
     * then narrower than the paper will be). One rule for a new drawing and for
     * a reopened one, so a saved picture never changes size when it is loaded.
     */
    fun paperWidthPx(viewWidth: Int, windowWidth: Int, menusResizeCanvas: Boolean): Int =
        maxOf(viewWidth, if (menusResizeCanvas) windowWidth else 0)

    fun widthPx(resources: Resources): Int = resources.configuration.let { c ->
        val m = resources.displayMetrics
        sidePx(c.screenWidthDp, c.densityDpi, m.density, m.widthPixels)
    }

    fun heightPx(resources: Resources): Int = resources.configuration.let { c ->
        val m = resources.displayMetrics
        sidePx(c.screenHeightDp, c.densityDpi, m.density, m.heightPixels)
    }
}
