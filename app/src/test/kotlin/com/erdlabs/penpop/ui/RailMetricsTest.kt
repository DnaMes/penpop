// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The rail scrolled on short screens, which for a six-year-old means the tools
 * below the fold do not exist — they have no idea there is anything to scroll
 * to. These numbers are what decides between one column and two, so they are
 * worth pinning down away from a device.
 *
 * Values mirror Dimens: RAIL_BUTTON 48, RAIL_SWATCH 27, GAP 12.
 */
class RailMetricsTest {

    private val button = 48f
    private val swatch = 27f
    private val gap = 12f

    private fun height(tools: Int, toolColumns: Int, colourColumns: Int) =
        RailMetrics.requiredHeightDp(
            toolCount = tools,
            toolColumns = toolColumns,
            colourCount = 6,
            colourColumns = colourColumns,
            buttonDp = button,
            swatchDp = swatch,
            gapDp = gap,
        )

    @Test
    fun `one column with every tool shown does not fit a 411 dp screen`() {
        // The emulator instances report 683 x 411 dp, and this is the case the
        // defect was reported against: eight buttons stacked one per row.
        assertThat(height(tools = 8, toolColumns = 1, colourColumns = 2))
            .isGreaterThan(411f)
    }

    @Test
    fun `two columns with every tool shown fits a 411 dp screen`() {
        assertThat(height(tools = 8, toolColumns = 2, colourColumns = 3))
            .isLessThan(411f)
    }

    @Test
    fun `one column still fits the tablet in landscape`() {
        // Lenovo TB336FU: 2560 x 1600 px at density 320, so in landscape the
        // short edge is 1600 px = 800 dp. One column is the deliberate choice
        // there — two columns were measured as "far too wide" and rejected
        // (see Dimens.RAIL_WIDTH), and this test keeps that decision intact.
        assertThat(height(tools = 8, toolColumns = 1, colourColumns = 2))
            .isLessThan(800f)
    }

    @Test
    fun `hiding the shapes tools shortens the rail`() {
        val all = height(tools = 8, toolColumns = 1, colourColumns = 2)
        val hidden = height(tools = 6, toolColumns = 1, colourColumns = 2)
        assertThat(hidden).isLessThan(all)
    }

    @Test
    fun `a second column widens the rail by one button and a half gap`() {
        val one = RailMetrics.requiredWidthDp(1, button, gap)
        val two = RailMetrics.requiredWidthDp(2, button, gap)
        assertThat(two - one).isWithin(0.01f).of(button + gap / 2f)
    }

    @Test
    fun `an odd tool count still leaves the last button a full row`() {
        // Seven tools in two columns is four rows, not three and a half.
        val seven = height(tools = 7, toolColumns = 2, colourColumns = 3)
        val eight = height(tools = 8, toolColumns = 2, colourColumns = 3)
        assertThat(seven).isEqualTo(eight)
    }

    @Test
    fun `zero columns is rejected rather than dividing by zero`() {
        try {
            height(tools = 8, toolColumns = 0, colourColumns = 2)
            throw AssertionError("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertThat(expected).hasMessageThat().contains("at least 1")
        }
    }

    @Test
    fun `two columns alone are still too tall for the rail under the top bar`() {
        // The rail gets what is left under the 52 dp top bar, not the screen
        // height: 411 - 52 = 359 dp on an emulator. Two columns came 7 dp
        // short, which is why there is a third tier.
        assertThat(height(tools = 8, toolColumns = 2, colourColumns = 3))
            .isGreaterThan(359f)
    }

    @Test
    fun `folding the more-colours button into the palette fits the rail`() {
        val folded = RailMetrics.requiredHeightDp(
            toolCount = 8,
            toolColumns = 2,
            colourCount = 6,
            colourColumns = 3,
            buttonDp = button,
            swatchDp = swatch,
            gapDp = gap,
            moreColoursAsSwatch = true,
        )
        assertThat(folded).isLessThan(359f)
    }

    @Test
    fun `folding the button saves the height of a button minus a swatch row`() {
        val separate = height(tools = 8, toolColumns = 2, colourColumns = 3)
        val folded = RailMetrics.requiredHeightDp(
            toolCount = 8,
            toolColumns = 2,
            colourCount = 6,
            colourColumns = 3,
            buttonDp = button,
            swatchDp = swatch,
            gapDp = gap,
            moreColoursAsSwatch = true,
        )
        // Seven cells in three columns is three swatch rows; the separate
        // button was a 48 dp row plus its gap on top of two swatch rows.
        assertThat(separate - folded).isWithin(0.01f).of(button + gap / 2f - swatch - gap / 2f)
    }

    // The window the rail has to live in. The app is no longer pinned to
    // landscape (issue #67), so the rail meets a portrait tablet, a landscape
    // tablet and a split-screen window.
    private fun plan(
        windowWidthDp: Float,
        railHeightDp: Float,
        toolCount: Int = 8,
        minCanvasDp: Float = 240f,
    ) = RailMetrics.planFor(
        windowWidthDp = windowWidthDp,
        railHeightDp = railHeightDp,
        toolCount = toolCount,
        buttonDp = button,
        swatchDp = swatch,
        gapDp = gap,
        minCanvasDp = minCanvasDp,
        oneColumnWidthDp = 72f,
    )

    /** The width the paper is left with once the rail has taken its share. */
    private fun canvasLeft(plan: RailMetrics.Plan, windowWidthDp: Float): Float {
        val railWidth = if (plan.toolColumns > 1) {
            RailMetrics.requiredWidthDp(plan.toolColumns, button, gap)
        } else {
            72f
        }
        return windowWidthDp - railWidth
    }

    @Test
    fun `a portrait tablet keeps the roomy one-column rail and every quick colour`() {
        val plan = plan(windowWidthDp = 800f, railHeightDp = 1228f)
        assertThat(plan.toolColumns).isEqualTo(1)
        assertThat(plan.swatchCount).isEqualTo(12)
    }

    @Test
    fun `a short window uses two columns when the width can pay for it`() {
        // 350 dp of rail: one column needs 615 dp, two columns with the palette
        // folded in need 345 dp.
        val plan = plan(windowWidthDp = 800f, railHeightDp = 350f)
        assertThat(plan.toolColumns).isEqualTo(2)
    }

    @Test
    fun `a narrow split-screen window leaves the canvas its room`() {
        // 360 dp of window: the rail may take what is left over the 240 dp the
        // paper keeps, and not a dp more.
        val plan = plan(windowWidthDp = 360f, railHeightDp = 300f)
        assertThat(canvasLeft(plan, windowWidthDp = 360f)).isAtLeast(240f)
    }

    @Test
    fun `a window too narrow for both falls back to the narrowest rail`() {
        val plan = plan(windowWidthDp = 200f, railHeightDp = 300f)
        assertThat(plan.toolColumns).isEqualTo(1)
    }

    @Test
    fun `a window with no room for the rail height still leaves the canvas its room`() {
        // Nothing fits the height: the rail scrolls, and the paper is not the
        // thing that pays for it.
        val plan = plan(windowWidthDp = 360f, railHeightDp = 10f)
        assertThat(canvasLeft(plan, windowWidthDp = 360f)).isAtLeast(240f)
    }
}
