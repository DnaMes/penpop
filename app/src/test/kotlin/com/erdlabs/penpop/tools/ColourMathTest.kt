// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ColourMathTest {

    @Test
    fun `primary colours round trip through HSV`() {
        for (argb in listOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt())) {
            assertThat(ColourMath.toArgb(ColourMath.fromArgb(argb))).isEqualTo(argb)
        }
    }

    @Test
    fun `mixed HSV values produce an opaque ARGB colour`() {
        val argb = ColourMath.toArgb(HsvColour(hue = 210f, saturation = 0.6f, value = 0.8f))

        assertThat(argb ushr 24).isEqualTo(0xFF)
        assertThat(argb and 0x00FFFFFF).isNotEqualTo(0)
    }

    @Test
    fun `grey colours have zero saturation`() {
        assertThat(ColourMath.fromArgb(0xFF808080.toInt()).saturation).isEqualTo(0f)
    }
}
