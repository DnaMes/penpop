// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LogTrustTest {
    @Test fun `identical arrays explain`() {
        assertThat(LogTrust.explains(intArrayOf(1, 2), intArrayOf(1, 2))).isTrue()
    }

    @Test fun `blank arrays explain`() {
        assertThat(LogTrust.explains(IntArray(100), IntArray(100))).isTrue()
    }

    @Test fun `six percent differing does not explain`() {
        val actual = IntArray(100) { 0xFF000000.toInt() }
        val replayed = actual.copyOf().also { for (i in 0 until 6) it[i] = 0 }
        assertThat(LogTrust.explains(replayed, actual)).isFalse()
    }

    @Test fun `four percent differing explains`() {
        val actual = IntArray(100) { 0xFF000000.toInt() }
        val replayed = actual.copyOf().also { for (i in 0 until 4) it[i] = 0 }
        assertThat(LogTrust.explains(replayed, actual)).isTrue()
    }
}
