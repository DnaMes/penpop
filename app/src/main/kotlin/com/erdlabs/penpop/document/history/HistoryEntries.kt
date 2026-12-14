// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.Layer

/**
 * Creates the appropriate [UndoableEdit] for a region of pixels: [HistoryEntry]
 * for small dirty regions (such as 1-px stroke segments) to avoid compression overhead,
 * and [CompressedHistoryEntry] for larger regions (such as fills or full-layer edits)
 * to keep memory footprint bounded.
 */
object HistoryEntries {

    const val COMPRESSION_PIXEL_THRESHOLD = 1024

    fun create(
        layer: Layer,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        before: IntArray,
        after: IntArray,
    ): UndoableEdit {
        return if (width * height >= COMPRESSION_PIXEL_THRESHOLD) {
            CompressedHistoryEntry(layer, x, y, width, height, before, after)
        } else {
            HistoryEntry(layer, x, y, width, height, before, after)
        }
    }
}
