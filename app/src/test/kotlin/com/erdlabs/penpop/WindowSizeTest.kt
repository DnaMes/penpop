// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The window side the paper and the splash marks are sized from (issue #67). */
class WindowSizeTest {

    @Test
    fun `a full-screen window is the display side`() {
        // 1080 px at 420 dpi is 411.4 dp, which Android reports as 411: 1078 px
        // if multiplied back, a hairline short of the display.
        assertThat(WindowSize.sidePx(sideDp = 411, densityDpi = 420, fallbackDensity = 2.625f, displayPx = 1080))
            .isEqualTo(1080)
    }

    @Test
    fun `a split-screen window is narrower than the display`() {
        // A third of a 1600 px wide tablet at 320 dpi (density 2.0): 267 dp.
        assertThat(WindowSize.sidePx(sideDp = 267, densityDpi = 320, fallbackDensity = 2f, displayPx = 1600))
            .isEqualTo(534)
    }

    @Test
    fun `the window never exceeds the display`() {
        assertThat(WindowSize.sidePx(sideDp = 1000, densityDpi = 320, fallbackDensity = 2f, displayPx = 1600))
            .isEqualTo(1600)
    }

    @Test
    fun `an unknown window side falls back to the display`() {
        assertThat(WindowSize.sidePx(sideDp = 0, densityDpi = 320, fallbackDensity = 2f, displayPx = 1600))
            .isEqualTo(1600)
    }

    @Test
    fun `an unknown density falls back to the display density`() {
        assertThat(WindowSize.sidePx(sideDp = 300, densityDpi = 0, fallbackDensity = 2f, displayPx = 1600))
            .isEqualTo(600)
    }

    @Test
    fun `paper keeps the view width while the menus stay on screen`() {
        // The reopened-drawing strip (#5): the window is wider than the view by the rail.
        assertThat(WindowSize.paperWidthPx(viewWidth = 1812, windowWidth = 1920, menusResizeCanvas = false))
            .isEqualTo(1812)
    }

    @Test
    fun `paper grows to the window when the menus step aside while drawing`() {
        assertThat(WindowSize.paperWidthPx(viewWidth = 1812, windowWidth = 1920, menusResizeCanvas = true))
            .isEqualTo(1920)
    }

    @Test
    fun `paper never shrinks below the view`() {
        assertThat(WindowSize.paperWidthPx(viewWidth = 1920, windowWidth = 1812, menusResizeCanvas = true))
            .isEqualTo(1920)
    }
}
