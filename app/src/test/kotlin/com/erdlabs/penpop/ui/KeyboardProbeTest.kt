// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * On Android 14 and older this app is told nothing about the keyboard, so it
 * measures instead. These are the two ways that measurement goes wrong.
 */
class KeyboardProbeTest {

    @Test
    fun `the keyboard height is what the shrunken window no longer covers`() {
        // Measured on the emulator's API 33 instance: a 1080 px window, the probe's
        // visible frame ending at 496.
        assertThat(KeyboardProbe.heightFrom(rootHeight = 1080, visibleBottom = 496))
            .isEqualTo(584)
    }

    @Test
    fun `no keyboard reads as zero rather than as a sliver`() {
        assertThat(KeyboardProbe.heightFrom(rootHeight = 1080, visibleBottom = 1080))
            .isEqualTo(0)
    }

    @Test
    fun `a navigation bar is not a keyboard`() {
        // A three-button bar is around 150 px; without the floor this would
        // lift the canvas by that much for no reason at all.
        assertThat(KeyboardProbe.heightFrom(rootHeight = 1080, visibleBottom = 930))
            .isEqualTo(0)
    }

    @Test
    fun `a frame taller than the window reads as zero, not as a negative lift`() {
        // Seen when the probe reports before it has been laid out. A negative
        // here would translate the canvas downwards.
        assertThat(KeyboardProbe.heightFrom(rootHeight = 1080, visibleBottom = 1200))
            .isEqualTo(0)
    }

    @Test
    fun `the threshold is exclusive, so exactly the minimum is still not a keyboard`() {
        assertThat(KeyboardProbe.heightFrom(1080, 1080 - KeyboardProbe.MINIMUM_PX)).isEqualTo(0)
        assertThat(KeyboardProbe.heightFrom(1080, 1080 - KeyboardProbe.MINIMUM_PX - 1))
            .isEqualTo(KeyboardProbe.MINIMUM_PX + 1)
    }
}
