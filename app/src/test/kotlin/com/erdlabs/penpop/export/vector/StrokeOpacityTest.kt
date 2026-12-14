// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StrokeOpacityTest {
    @Test fun `plain mean is length weighted`() {
        val segments = listOf(Segment(0f, 0f, 10f, 0f, 8f, 0.2f), Segment(0f, 0f, 10f, 0f, 8f, 0.8f))
        assertThat(StrokeOpacity.plainMean(segments)).isWithin(0.0001f).of(0.5f)
    }

    @Test fun `zero length segment remains finite`() {
        val result = StrokeOpacity.overlapCorrected(listOf(Segment(0f, 0f, 0f, 0f, 8f, 0.5f)))
        assertThat(result).isAtLeast(0f)
        assertThat(result).isAtMost(1f)
    }
}
