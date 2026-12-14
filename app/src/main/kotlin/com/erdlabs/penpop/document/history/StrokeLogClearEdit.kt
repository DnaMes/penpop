// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeLog

/**
 * An [UndoableEdit] that tracks clearing the [StrokeLog], allowing full canvas
 * clear operations to be undone and redone cleanly without losing sharp zoom.
 */
class StrokeLogClearEdit(
    private val log: StrokeLog,
    private val saved: List<StrokeEntry>,
) : UndoableEdit {

    override val byteSize: Int
        get() = saved.size * 64 + 64

    override fun applyBefore() {
        log.restoreAll(saved)
    }

    override fun applyAfter() {
        log.clear()
    }
}
