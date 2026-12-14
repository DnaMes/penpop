// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import kotlin.math.abs

/**
 * Alpha-aware colour comparison for flood fill.
 *
 * Unlike Fossify's `isPixelColorWithinTolerance`, this compares the alpha
 * channel too. Antialiased edges are exactly where alpha varies, so ignoring
 * it misclassifies the pixels that matter most.
 */
object ColorMatch {

    /** True when every ARGB channel of [a] and [b] differs by at most [tolerance]. */
    fun matches(a: Int, b: Int, tolerance: Int): Boolean {
        val alphaA = (a ushr 24) and 0xFF
        val alphaB = (b ushr 24) and 0xFF
        if (abs(alphaA - alphaB) > tolerance) return false

        // Fully transparent pixels carry meaningless RGB — comparing it would
        // split a uniformly empty layer into arbitrary regions.
        if (alphaA == 0 && alphaB == 0) return true

        if (abs(((a ushr 16) and 0xFF) - ((b ushr 16) and 0xFF)) > tolerance) return false
        if (abs(((a ushr 8) and 0xFF) - ((b ushr 8) and 0xFF)) > tolerance) return false
        if (abs((a and 0xFF) - (b and 0xFF)) > tolerance) return false
        return true
    }
}
