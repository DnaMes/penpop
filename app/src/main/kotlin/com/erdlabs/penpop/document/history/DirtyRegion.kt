// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import android.graphics.Rect

/**
 * Narrowing a whole-layer change down to the rectangle that actually moved.
 *
 * An operation whose extent is unknown until it has run — a flood fill, a
 * colour swap — has to snapshot the layer before it starts. Keeping that
 * snapshot would cost 32 MB per operation at the target resolution and breach
 * the memory ceiling after three of them, so the history entry is cropped to
 * the differing pixels instead.
 *
 * Extracted from `BucketTool`, which had it first; the recolour tool needs the
 * same two steps and a second copy is how they drift apart.
 */
object DirtyRegion {

    /** Bounding rectangle of the differing pixels, or null when nothing changed. */
    fun between(before: IntArray, after: IntArray, width: Int, height: Int): Rect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (before[row + x] != after[row + x]) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < 0) return null
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    /** Extracts [rect] from a full-layer buffer. */
    fun crop(source: IntArray, sourceWidth: Int, rect: Rect): IntArray {
        val out = IntArray(rect.width() * rect.height())
        for (y in 0 until rect.height()) {
            System.arraycopy(
                source,
                (rect.top + y) * sourceWidth + rect.left,
                out,
                y * rect.width(),
                rect.width(),
            )
        }
        return out
    }
}
