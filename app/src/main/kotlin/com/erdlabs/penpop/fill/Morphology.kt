// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

/**
 * Morphological operations over boolean masks.
 *
 * Used twice in [BucketFill]: to close small gaps in the line-art fence before
 * flooding, and to grow the finished fill region under the antialiased line
 * fringe so no bright halo remains.
 */
object Morphology {

    /**
     * Grows every set pixel in [mask] by [radius] using a square (Chebyshev)
     * structuring element. Returns a new array; [mask] is not modified.
     *
     * Implemented as two separable 1-D passes (horizontal then vertical), which
     * is O(w*h*radius) rather than the O(w*h*radius^2) of a naive 2-D window.
     */
    fun dilate(mask: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray {
        require(mask.size == width * height) {
            "mask size ${mask.size} does not match ${width}x$height"
        }
        if (radius <= 0) return mask.copyOf()

        val horizontal = BooleanArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (!mask[row + x]) continue
                val from = maxOf(0, x - radius)
                val to = minOf(width - 1, x + radius)
                for (nx in from..to) horizontal[row + nx] = true
            }
        }

        val result = BooleanArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (!horizontal[row + x]) continue
                val from = maxOf(0, y - radius)
                val to = minOf(height - 1, y + radius)
                for (ny in from..to) result[ny * width + x] = true
            }
        }
        return result
    }
}
