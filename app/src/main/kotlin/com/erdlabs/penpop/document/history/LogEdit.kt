// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeLog

/**
 * One entry of the stroke log, undone and redone with the pixels it produced.
 *
 * The log is a parallel record of what happened to the LINE layer, and undo
 * restores pixels from snapshots. If the two moved separately, pressing undo
 * would take a stroke out of the picture and leave it in the log, and the next
 * feature to trust the log would resurrect it. So an entry travels in the same
 * [CompoundEdit] as the pixel change it describes.
 *
 * The edit is *already applied* when it is recorded — the caller adds the entry
 * to the log at the moment it draws — which is the same contract every other
 * [UndoableEdit] here follows.
 */
class LogEdit(
    private val log: StrokeLog,
    private val entry: StrokeEntry,
) : UndoableEdit {

    /** The points, at four bytes each, and a rounded allowance for the object. */
    override val byteSize: Int get() = entry.points.size * Float.SIZE_BYTES + 96

    override fun applyBefore() {
        log.remove(entry)
    }

    override fun applyAfter() {
        log.add(entry)
    }
}
