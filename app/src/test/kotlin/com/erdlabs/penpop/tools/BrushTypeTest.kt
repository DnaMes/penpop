// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import com.erdlabs.penpop.canvas.BrushRenderer
import com.erdlabs.penpop.canvas.PressureDynamics
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrushTypeTest {

    @Test
    fun `all brush types have valid resource bindings and positive defaults`() {
        for (brush in BrushType.entries) {
            assertThat(brush.title).isNotEqualTo(0)
            assertThat(brush.description).isNotEqualTo(0)
            assertThat(brush.defaultSizeDp).isGreaterThan(0f)
            assertThat(brush.defaultOpacity).isAtLeast(0.1f)
            assertThat(brush.defaultOpacity).isAtMost(1.0f)
        }
    }

    @Test
    fun `paintbrush has expressive pressure dynamics`() {
        val baseWidth = 14f
        val lightWidth = PressureDynamics.computeDynamicWidth(baseWidth, 0.1f, BrushType.PAINTBRUSH)
        val midWidth = PressureDynamics.computeDynamicWidth(baseWidth, 0.5f, BrushType.PAINTBRUSH)
        val heavyWidth = PressureDynamics.computeDynamicWidth(baseWidth, 1.0f, BrushType.PAINTBRUSH)

        assertThat(lightWidth).isLessThan(midWidth)
        assertThat(midWidth).isLessThan(heavyWidth)
        assertThat(lightWidth).isLessThan(baseWidth)
        assertThat(heavyWidth).isGreaterThan(baseWidth)

        val lightOpacity = PressureDynamics.computeDynamicOpacity(1f, 0.1f, BrushType.PAINTBRUSH)
        val heavyOpacity = PressureDynamics.computeDynamicOpacity(1f, 1.0f, BrushType.PAINTBRUSH)
        assertThat(lightOpacity).isLessThan(heavyOpacity)
    }

    @Test
    fun `paintbrush configures round cap and solid blur filter`() {
        val paint = Paint()
        BrushRenderer.configurePaint(
            paint = paint,
            brushType = BrushType.PAINTBRUSH,
            colorArgb = 0xFF000000.toInt(),
            strokeWidth = 14f,
            opacity = 0.85f,
            grain = null,
        )

        assertThat(paint.strokeCap).isEqualTo(Paint.Cap.ROUND)
        assertThat(paint.strokeJoin).isEqualTo(Paint.Join.ROUND)
        assertThat(paint.maskFilter).isInstanceOf(BlurMaskFilter::class.java)
    }
}
