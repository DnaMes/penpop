// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Whether a requested orientation is still carried out.
 *
 * Android 16 ignores the request on displays with a smallest width of 600 dp
 * or more, for apps that target API 36 and are not games. The "rotate"
 * setting therefore does nothing on a tablet — it is hidden there rather
 * than left as a control that silently fails (issue #67).
 */
class OrientationPolicyTest {

    @Test
    fun `a phone keeps the rotate setting on Android 16`() {
        assertThat(OrientationPolicy.orientationRequestsHonoured(sdkInt = 36, displaySmallestWidthDp = 411))
            .isTrue()
    }

    @Test
    fun `a tablet loses the rotate setting on Android 16`() {
        assertThat(OrientationPolicy.orientationRequestsHonoured(sdkInt = 36, displaySmallestWidthDp = 800))
            .isFalse()
    }

    @Test
    fun `a tablet keeps the rotate setting before Android 16`() {
        assertThat(OrientationPolicy.orientationRequestsHonoured(sdkInt = 35, displaySmallestWidthDp = 800))
            .isTrue()
    }

    @Test
    fun `a display just under the limit keeps the rotate setting`() {
        assertThat(OrientationPolicy.orientationRequestsHonoured(sdkInt = 36, displaySmallestWidthDp = 599))
            .isTrue()
    }

    @Test
    fun `a split-screen window on a tablet display still loses the rotate setting on Android 16`() {
        // 1600x2560 px at 320 dpi is an 800x1280 dp display. The window of a
        // split is 411 dp wide, which alone would say "phone" (issue #91).
        val displaySw = OrientationPolicy.smallestSideDp(widthPx = 1600, heightPx = 2560, densityDpi = 320, fallbackDp = 0)
        val windowSw = 411
        assertThat(displaySw).isEqualTo(800)
        assertThat(OrientationPolicy.orientationRequestsHonoured(sdkInt = 36, displaySmallestWidthDp = windowSw))
            .isTrue()
        assertThat(OrientationPolicy.orientationRequestsHonoured(sdkInt = 36, displaySmallestWidthDp = displaySw))
            .isFalse()
    }

    @Test
    fun `the smallest side does not depend on the rotation`() {
        assertThat(OrientationPolicy.smallestSideDp(1080, 1920, 420, fallbackDp = 0)).isEqualTo(411)
        assertThat(OrientationPolicy.smallestSideDp(1920, 1080, 420, fallbackDp = 0)).isEqualTo(411)
    }

    @Test
    fun `an unknown density falls back instead of dividing by zero`() {
        assertThat(OrientationPolicy.smallestSideDp(1080, 1920, densityDpi = 0, fallbackDp = 411)).isEqualTo(411)
    }
}
