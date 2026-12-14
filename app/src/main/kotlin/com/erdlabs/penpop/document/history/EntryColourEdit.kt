// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeLog

/**
 * A stroke's colour changing in the log, undone and redone with the pixels that
 * changed with it.
 *
 * The same reason as [LogEdit]: the log and the bitmap must not be able to
 * disagree. Undoing a recolour has to put the old colour back in both, or the
 * next feature to read the log would replay a stroke the child had already
 * un-recoloured.
 *
 * Already applied when recorded, like every other [UndoableEdit] here.
 */
class EntryColourEdit(
    private val log: StrokeLog,
    private val old: StrokeEntry,
    private val new: StrokeEntry,
) : UndoableEdit {

    override val byteSize: Int get() = 128

    override fun applyBefore() {
        log.replace(new, old)
    }

    override fun applyAfter() {
        log.replace(old, new)
    }
}
