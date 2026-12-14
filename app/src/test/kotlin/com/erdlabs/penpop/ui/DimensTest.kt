// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Guards the control sizes.
 *
 * These are cheap assertions about constants, and they exist because the sizes
 * silently regressed once already: the shipped toolbar rendered 16 dp text
 * buttons and 39 dp colour circles against a 48 dp minimum. A test fails
 * loudly where a layout tweak does not.
 */
class DimensTest {

    @Test
    fun `every tappable control clears the material minimum`() {
        assertThat(Dimens.TOOL_BUTTON.value).isAtLeast(Dimens.MIN_TOUCH.value)
        assertThat(Dimens.SWATCH.value).isAtLeast(Dimens.MIN_TOUCH.value)
    }

    @Test
    fun `the minimum is material's 48dp`() {
        assertThat(Dimens.MIN_TOUCH.value).isEqualTo(48f)
    }

    @Test
    fun `controls are comfortably above the minimum, not exactly at it`() {
        // The minimum is where mis-taps start being unlikely for an ADULT.
        // The user is six, so aim higher rather than at the line.
        assertThat(Dimens.TOOL_BUTTON.value).isAtLeast(56f)
        assertThat(Dimens.SWATCH.value).isAtLeast(56f)
    }

    @Test
    fun `the rail is wide enough for a tool button plus margins`() {
        // Against RAIL_BUTTON, not TOOL_BUTTON: the rail is a single narrow
        // column and sizes its own controls, so that its width can be spent on
        // the canvas instead. TOOL_BUTTON still governs anything outside it.
        assertThat(Dimens.RAIL_WIDTH.value)
            .isAtLeast(Dimens.RAIL_BUTTON.value + Dimens.GAP.value)
    }

    @Test
    fun `rail controls stay above the minimum touch target`() {
        // The rail got narrow; its buttons must not follow it below the floor.
        assertThat(Dimens.RAIL_BUTTON.value).isAtLeast(Dimens.MIN_TOUCH.value)
    }

    @Test
    fun `there is a real gap between controls`() {
        // Adjacent controls with no gap turn a near-miss into a wrong action
        // rather than a harmless nothing.
        assertThat(Dimens.GAP.value).isAtLeast(8f)
    }

    @Test
    fun `dialogs and the notice pill keep an edge inset`() {
        // 640x360 dp landscape: Material dialogs filled the short axis and the
        // notice pill spanned full width (#87). Mode-selection already used 16 dp.
        assertThat(Dimens.DIALOG_EDGE.value).isAtLeast(16f)
    }

    @Test
    fun `the selection ring is thick enough to see across the room`() {
        assertThat(Dimens.SELECTION_RING.value).isAtLeast(3f)
    }

    /**
     * Guards the top bar against overflowing a landscape tablet.
     *
     * Twelve 44 dp buttons once occupied 680.0 dp of the 683.4 dp a 1920x1080
     * tablet at 420 dpi offers, leaving 3.4 dp — one more control and the row
     * scrolled, which hid the last two behind a gesture nobody discovers.
     * Nine controls at 56 dp with 6 dp gaps come to 552 dp; a tenth pushes that
     * to 614 dp - still inside 683.4, which is why the device limit alone would
     * not have caught it. Both bounds are asserted: the real one, and a tripwire
     * between the two so a tenth control fails loudly rather than quietly
     * fitting into margin the dividers and padding will want.
     *
     * The arithmetic counts buttons and the gaps between them, not the dividers
     * or the row's own padding, so it under-counts on purpose - the tripwire is
     * what absorbs that.
     */
    @Test
    fun `the top bar fits a landscape tablet`() {
        val controls = 9          // TopBar.kt's control count — bump this if TopBar grows a tenth
        val itemGap = Dimens.GAP.value / 2

        val needed = controls * Dimens.TOP_BUTTON.value + (controls - 1) * itemGap

        // The real constraint: what the narrowest tablet actually offers.
        assertThat(needed).isAtMost(USABLE_WIDTH_DP)

        // And a tripwire well below it, because "still fits" is not the bar —
        // the row was one control away from scrolling once already, and the
        // dividers and padding this arithmetic ignores eat the rest. A tenth
        // control comes to 614 dp: under the device limit, over this line, and
        // therefore a decision someone has to make on purpose.
        assertThat(needed).isAtMost(TRIPWIRE_DP)
    }

    /** What a 1920x1080 tablet at 420 dpi actually offers in landscape. */
    private val USABLE_WIDTH_DP = 683f

    /** Between nine controls (552 dp) and ten (614 dp). See the test's KDoc. */
    private val TRIPWIRE_DP = 560f

    @Test
    fun `top bar controls clear the material minimum`() {
        // They were 44 dp — under the floor, on targets a six-year-old aims at.
        assertThat(Dimens.TOP_BUTTON.value).isAtLeast(Dimens.MIN_TOUCH.value)
    }
}
