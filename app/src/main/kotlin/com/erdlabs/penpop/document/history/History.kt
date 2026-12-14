// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.Layer

/**
 * Undo/redo stack over [HistoryEntry] dirty-region snapshots.
 *
 * Bounded twice — by entry count and by total bytes — so a long session with
 * large fills degrades by dropping old history rather than by running out of
 * memory.
 */
class History(
    private val maxEntries: Int = 30,
    private val maxBytes: Long = 64L * 1024 * 1024,
) {
    private val undoStack = ArrayDeque<UndoableEdit>()
    private val redoStack = ArrayDeque<UndoableEdit>()

    var totalBytes: Long = 0L
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Reads the current pixels of a region, for use as an entry's `before`. */
    fun captureRegion(layer: Layer, x: Int, y: Int, w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        layer.bitmap.getPixels(out, 0, w, x, y, w, h)
        return out
    }

    /**
     * Records an already-applied action. Clears the redo stack, because the
     * timeline has branched.
     */
    fun record(entry: UndoableEdit) {
        // Only the thread running the group folds into it: a text commit or an
        // undo arriving from the main thread meanwhile is its own step, never a
        // stowaway in a stroke's.
        pendingGroup?.let { if (Thread.currentThread() === groupThread) { it.add(entry); return } }
        redoStack.forEach { totalBytes -= it.byteSize }
        redoStack.clear()

        undoStack.addLast(entry)
        totalBytes += entry.byteSize
        trim()
    }

    @Volatile private var pendingGroup: MutableList<UndoableEdit>? = null
    @Volatile private var groupThread: Thread? = null

    /**
     * Runs [block], and records everything it [record]s as ONE step.
     *
     * For a gesture that writes more than once, such as a mirrored stroke: the
     * child drew one line and expects one Back to take it away. Not reentrant,
     * and not thread-safe on its own: callers already serialise document work
     * behind the document gate.
     */
    fun grouped(block: () -> Unit) {
        check(pendingGroup == null) { "history groups do not nest" }
        val parts = ArrayList<UndoableEdit>()
        groupThread = Thread.currentThread()
        pendingGroup = parts
        try {
            block()
        } finally {
            pendingGroup = null
            groupThread = null
            // Even if the block threw, whatever it already applied to the layer
            // must stay undoable.
            when (parts.size) {
                0 -> Unit
                1 -> record(parts.single())
                else -> record(CompoundEdit(parts))
            }
        }
    }

    /**
     * Forgets everything.
     *
     * Required when the open drawing is swapped: every [HistoryEntry] holds a
     * reference to the layer it was recorded against, so an entry left over
     * from a previous drawing would, on undo, write that drawing's pixels into
     * a layer belonging to the new one.
     */
    fun clear() {
        undoStack.clear()
        redoStack.clear()
        totalBytes = 0L
    }

    fun undo(): Boolean {
        val entry = undoStack.removeLastOrNull() ?: return false
        entry.applyBefore()
        redoStack.addLast(entry)
        return true
    }

    fun redo(): Boolean {
        val entry = redoStack.removeLastOrNull() ?: return false
        entry.applyAfter()
        undoStack.addLast(entry)
        return true
    }

    /** Drops the oldest entries until both bounds are satisfied. */
    private fun trim() {
        while (undoStack.size > maxEntries) {
            val dropped = undoStack.removeFirst()
            totalBytes -= dropped.byteSize
        }
        while (totalBytes > maxBytes && undoStack.size > 1) {
            val dropped = undoStack.removeFirst()
            totalBytes -= dropped.byteSize
        }
    }
}
