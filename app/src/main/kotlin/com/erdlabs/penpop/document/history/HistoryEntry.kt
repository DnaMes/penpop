// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.Layer

/**
 * One undoable action, stored as the before and after pixels of the rectangle
 * it touched.
 *
 * Storing whole layers would cost about 16 MB per step at the target
 * resolution; a typical brush stroke touches a few percent of the canvas, so
 * the dirty-region form is one to two orders of magnitude smaller.
 */
class HistoryEntry(
    val layer: Layer,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val before: IntArray,
    val after: IntArray,
) : UndoableEdit {
    init {
        require(width > 0 && height > 0) { "invalid region ${width}x$height" }
        require(before.size == width * height) { "before size mismatch" }
        require(after.size == width * height) { "after size mismatch" }
    }

    /** Approximate heap cost of this entry. */
    override val byteSize: Int get() = (before.size + after.size) * Int.SIZE_BYTES

    override fun applyBefore() {
        layer.bitmap.setPixels(before, 0, width, x, y, width, height)
    }

    override fun applyAfter() {
        layer.bitmap.setPixels(after, 0, width, x, y, width, height)
    }
}
