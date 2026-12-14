// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

/**
 * Something [History] can push, undo and redo.
 *
 * Exists because one user gesture does not always map to one layer: the eraser
 * clears LINE and PAINT together, and a child who presses undo once expects the
 * whole erasure back, not half of it. Rather than teaching [History] about
 * grouping, the grouping is an edit in its own right — see [CompoundEdit].
 */
interface UndoableEdit {

    /** Approximate heap cost, so [History] can bound its memory. */
    val byteSize: Int

    fun applyBefore()

    fun applyAfter()
}
