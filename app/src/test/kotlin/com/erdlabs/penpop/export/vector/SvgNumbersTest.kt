// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale

class SvgNumbersTest {
    @Test
    fun `formatting is root locale with two decimals and no trailing zeros`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertThat(SvgNumbers.fmt(0.85f)).isEqualTo("0.85")
            assertThat(SvgNumbers.fmt(4f)).isEqualTo("4")
            assertThat(SvgNumbers.fmt(-0.0001f)).isEqualTo("0")
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `non finite values are rejected`() {
        assertThat(runCatching { SvgNumbers.fmt(Float.NaN) }.exceptionOrNull())
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThat(runCatching { SvgNumbers.fmt(Float.POSITIVE_INFINITY) }.exceptionOrNull())
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
