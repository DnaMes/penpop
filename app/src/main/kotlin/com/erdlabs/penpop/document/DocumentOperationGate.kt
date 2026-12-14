// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import kotlinx.coroutines.sync.Mutex

/**
 * Serializes every operation that can mutate a [Drawing] or its undo history.
 *
 * The fill's pixel work runs on a background dispatcher, while erasing, drying
 * strokes and undo normally start on the main thread. A single mutex keeps
 * those operations from observing or recording half of one another.
 */
internal class DocumentOperationGate {

    private val mutex = Mutex()

    suspend fun <T> run(block: suspend () -> T): T {
        mutex.lock()
        return try {
            block()
        } finally {
            mutex.unlock()
        }
    }
}
