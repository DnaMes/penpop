// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.tools.ColourMath
import com.erdlabs.penpop.tools.ColourNamer
import com.erdlabs.penpop.tools.HsvColour
import com.erdlabs.penpop.tools.Palette
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColourPickerTest {

    private fun resources() = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun `hex representation correctly formats 6 digit rgb`() {
        val argb = 0xFFFF5722.toInt()
        val hex = String.format("%06X", argb and 0xFFFFFF)
        assertThat(hex).isEqualTo("FF5722")
    }

    @Test
    fun `hex parsing converts correctly to opaque argb`() {
        val hexStr = "4CAF50"
        val parsedArgb = (0xFF shl 24) or hexStr.toInt(16)
        val r = (parsedArgb shr 16) and 0xFF
        val g = (parsedArgb shr 8) and 0xFF
        val b = parsedArgb and 0xFF

        assertThat(r).isEqualTo(0x4C)
        assertThat(g).isEqualTo(0xAF)
        assertThat(b).isEqualTo(0x50)
    }

    @Test
    fun `wheel angle to hue covers full 360 degree spectrum`() {
        val redHsv = ColourMath.fromArgb(0xFFFF0000.toInt())
        val greenHsv = ColourMath.fromArgb(0xFF00FF00.toInt())
        val blueHsv = ColourMath.fromArgb(0xFF0000FF.toInt())

        assertThat(redHsv.hue).isEqualTo(0f)
        assertThat(greenHsv.hue).isEqualTo(120f)
        assertThat(blueHsv.hue).isEqualTo(240f)
    }

    @Test
    fun `palette swatches contain all necessary categories and non-empty names`() {
        val resources = resources()
        assertThat(Palette.COLOURS.size).isAtLeast(24)
        for (swatch in Palette.COLOURS) {
            assertThat(swatch.name(resources).isNotEmpty()).isTrue()
            assertThat(ColourNamer.name(swatch.argb, resources)).isEqualTo(swatch.name(resources))
        }
    }
}
