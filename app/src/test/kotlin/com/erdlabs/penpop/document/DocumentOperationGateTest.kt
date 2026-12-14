// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test

class DocumentOperationGateTest {

    @Test
    fun `a later operation waits until the current operation releases the document`() = runTest {
        val gate = DocumentOperationGate()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val order = mutableListOf<String>()

        val first = launch {
            gate.run {
                order += "first-start"
                entered.complete(Unit)
                release.await()
                order += "first-end"
            }
        }
        entered.await()

        val second = async {
            gate.run { order += "second" }
        }
        yield()

        assertThat(second.isCompleted).isFalse()
        release.complete(Unit)
        first.join()
        second.await()

        assertThat(order).containsExactly("first-start", "first-end", "second").inOrder()
    }
}
