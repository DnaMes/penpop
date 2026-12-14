// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PressureDynamicsTest {

    @Test
    fun `light pressure produces thinner width than heavy pressure for pen`() {
        val baseWidth = 20f
        val lightWidth = PressureDynamics.computeDynamicWidth(baseWidth, 0.1f, BrushType.PEN)
        val heavyWidth = PressureDynamics.computeDynamicWidth(baseWidth, 0.95f, BrushType.PEN)

        assertThat(lightWidth).isLessThan(baseWidth)
        assertThat(heavyWidth).isGreaterThan(baseWidth)
        assertThat(lightWidth).isLessThan(heavyWidth)
    }

    @Test
    fun `light pressure produces lower opacity than heavy pressure for pencil`() {
        val baseOpacity = 1.0f
        val lightOpacity = PressureDynamics.computeDynamicOpacity(baseOpacity, 0.1f, BrushType.PENCIL)
        val heavyOpacity = PressureDynamics.computeDynamicOpacity(baseOpacity, 0.95f, BrushType.PENCIL)

        assertThat(lightOpacity).isLessThan(heavyOpacity)
        assertThat(lightOpacity).isGreaterThan(0f)
        assertThat(heavyOpacity).isAtMost(1.0f)
    }

    @Test
    fun `wet stroke records pressure in segments`() {
        val s = WetStroke().apply {
            width = 16f
            brushType = BrushType.PEN
            colour = Color.BLACK
        }
        s.start(10f, 10f, pressure = 0.1f)
        s.moveTo(50f, 50f, pressure = 0.5f)
        s.moveTo(90f, 90f, pressure = 0.95f)

        val segments = s.buildRenderSegments()
        assertThat(segments.isNotEmpty()).isTrue()

        // First segment (low pressure) should have thinner stroke than end segment (high pressure)
        val firstWidth = segments.first().width
        val lastWidth = segments.last().width
        assertThat(firstWidth).isLessThan(lastWidth)
    }

    /**
     * Pins the [WetStroke.pressureEnabled] wiring added for the parent
     * settings switch "Stift-Druck auswerten": with pressure disabled, width
     * must not vary with the reported pressure value.
     */
    @Test
    fun `pressure disabled produces constant width regardless of pressure value`() {
        val s = WetStroke().apply {
            width = 16f
            brushType = BrushType.PEN
            colour = Color.BLACK
            pressureEnabled = false
        }
        s.start(10f, 10f, pressure = 0.1f)
        s.moveTo(50f, 50f, pressure = 0.5f)
        s.moveTo(90f, 90f, pressure = 0.95f)

        val segments = s.buildRenderSegments()
        assertThat(segments.isNotEmpty()).isTrue()

        val widths = segments.map { it.width }.distinct()
        assertThat(widths).hasSize(1)
    }

    /**
     * The counterpart: with pressure enabled (the default), the same input
     * must still vary width, so the test above is not vacuously true.
     */
    @Test
    fun `pressure enabled varies width with pressure value`() {
        val s = WetStroke().apply {
            width = 16f
            brushType = BrushType.PEN
            colour = Color.BLACK
            pressureEnabled = true
        }
        s.start(10f, 10f, pressure = 0.1f)
        s.moveTo(50f, 50f, pressure = 0.5f)
        s.moveTo(90f, 90f, pressure = 0.95f)

        val segments = s.buildRenderSegments()
        val widths = segments.map { it.width }.distinct()
        assertThat(widths.size).isGreaterThan(1)
    }

    @Test
    fun `drawing stroke with varying pressure renders without crashing`() {
        val bitmap = Bitmap.createBitmap(150, 150, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = WetStroke().apply {
            width = 12f
            brushType = BrushType.PENCIL
            colour = Color.BLACK
        }

        s.start(10f, 75f, 0.1f)
        s.moveTo(50f, 75f, 0.4f)
        s.moveTo(100f, 75f, 0.8f)
        s.moveTo(140f, 75f, 1.0f)

        s.drawInto(canvas)

        val markedPixels = (20 until 130).count { x ->
            (70..80).any { y -> bitmap.getPixel(x, y) != 0 }
        }
        assertThat(markedPixels).isGreaterThan(50)
    }
}
