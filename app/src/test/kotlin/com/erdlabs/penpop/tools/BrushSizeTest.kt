// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BrushSizeTest {

    @Test
    fun `the continuous range has a usable default`() {
        assertThat(BrushSize.MIN_DP).isLessThan(BrushSize.DEFAULT_DP)
        assertThat(BrushSize.DEFAULT_DP).isLessThan(BrushSize.MAX_DP)
    }

    @Test
    fun `the range is wide enough for detail and broad colouring`() {
        assertThat(BrushSize.MIN_DP).isAtMost(1f)
        assertThat(BrushSize.MAX_DP).isAtLeast(64f)
    }

    @Test
    fun `width is physical through density conversion`() {
        assertThat(BrushSize.toPx(10f, density = 2f)).isEqualTo(20f)
        assertThat(BrushSize.toPx(10f, density = 1f)).isEqualTo(10f)
    }

    @Test
    fun `invalid density falls back to dp`() {
        assertThat(BrushSize.toPx(10f, density = 0f)).isEqualTo(10f)
        assertThat(BrushSize.toPx(10f, density = -1f)).isEqualTo(10f)
    }
}
