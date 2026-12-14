// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

/**
 * Several edits that undo and redo as one step.
 *
 * The parts are undone in reverse order, the way a real transaction rolls back:
 * if two parts ever overlap on the same pixels, applying them backwards
 * restores the state that existed before the gesture, while applying them
 * forwards would leave the earlier part's `before` on top.
 */
class CompoundEdit(private val parts: List<UndoableEdit>) : UndoableEdit {

    init {
        require(parts.isNotEmpty()) { "a compound edit needs at least one part" }
    }

    override val byteSize: Int get() = parts.sumOf { it.byteSize }

    override fun applyBefore() {
        for (i in parts.indices.reversed()) parts[i].applyBefore()
    }

    override fun applyAfter() {
        for (part in parts) part.applyAfter()
    }
}
