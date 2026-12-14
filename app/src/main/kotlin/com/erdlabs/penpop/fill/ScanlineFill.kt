// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

/**
 * Queue-based scanline flood fill.
 *
 * Scanline rather than per-pixel BFS: roughly 4 reads per pixel instead of a
 * push/pop each, and no recursion, so a full-canvas fill cannot overflow the
 * stack. Operates on a flat [IntArray] — never on a Bitmap directly, because
 * `Bitmap.getPixel` costs a JNI crossing per pixel.
 */
object ScanlineFill {

    /**
     * Floods outward from ([startX], [startY]) across pixels matching the seed
     * colour within [tolerance].
     *
     * @param blocked optional fence. Where `true`, the flood may not enter,
     *   regardless of colour. This is how the LINE layer constrains a fill on
     *   the PAINT layer.
     * @return a mask of the filled region, same length as [pixels].
     */
    fun fill(
        pixels: IntArray,
        width: Int,
        height: Int,
        startX: Int,
        startY: Int,
        tolerance: Int,
        blocked: BooleanArray?,
        /**
         * What counts as "the same colour". The default is the fill's own
         * alpha-aware comparison, where the antialiased ramp IS the region
         * boundary. The recolour tool passes its own, which matches on RGB and
         * ignores alpha, so a stroke's soft edge travels with the stroke
         * instead of stopping the walk. One flood, two questions — a second
         * implementation is how the two would drift apart.
         */
        matches: (pixel: Int, seed: Int, tolerance: Int) -> Boolean = ColorMatch::matches,
    ): BooleanArray {
        require(pixels.size == width * height) {
            "pixels size ${pixels.size} does not match ${width}x$height"
        }
        require(blocked == null || blocked.size == pixels.size) {
            "blocked size ${blocked?.size} does not match pixels size ${pixels.size}"
        }

        val result = BooleanArray(width * height)
        if (startX !in 0 until width || startY !in 0 until height) return result

        val seedIndex = startY * width + startX
        if (blocked != null && blocked[seedIndex]) return result
        val seedColor = pixels[seedIndex]

        fun canFill(index: Int): Boolean =
            !result[index] &&
                (blocked == null || !blocked[index]) &&
                matches(pixels[index], seedColor, tolerance)

        // Each queued entry is the start of a horizontal run to expand.
        val queueX = ArrayDeque<Int>()
        val queueY = ArrayDeque<Int>()
        queueX.addLast(startX)
        queueY.addLast(startY)

        while (queueX.isNotEmpty()) {
            val y = queueY.removeLast()
            val seed = queueX.removeLast()
            val row = y * width
            if (!canFill(row + seed)) continue

            var left = seed
            while (left > 0 && canFill(row + left - 1)) left--
            var right = seed
            while (right < width - 1 && canFill(row + right + 1)) right++

            for (x in left..right) result[row + x] = true

            // Scan the rows above and below for new runs, queueing only the
            // first pixel of each contiguous span.
            for (ny in intArrayOf(y - 1, y + 1)) {
                if (ny !in 0 until height) continue
                val nrow = ny * width
                var x = left
                while (x <= right) {
                    if (canFill(nrow + x)) {
                        queueX.addLast(x)
                        queueY.addLast(ny)
                        while (x <= right && canFill(nrow + x)) x++
                    } else {
                        x++
                    }
                }
            }
        }
        return result
    }
}
