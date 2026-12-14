// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)

package com.erdlabs.penpop.tools

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ColourSamplerTest {

    private val paper = 0xFFFFFFFF.toInt()
    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()
    private val clear = 0x00000000

    @Test
    fun `bare paper is what is picked when every layer is clear`() {
        val picked = ColourSampler.sample(paper, listOf(SampledLayer(clear)))

        assertThat(picked).isEqualTo(paper)
    }

    @Test
    fun `an opaque layer pixel hides the paper`() {
        val picked = ColourSampler.sample(paper, listOf(SampledLayer(red)))

        assertThat(picked).isEqualTo(red)
    }

    @Test
    fun `a later layer covers an earlier one, as onDraw stacks them`() {
        val paint = SampledLayer(red)
        val line = SampledLayer(blue)

        assertThat(ColourSampler.sample(paper, listOf(paint, line))).isEqualTo(blue)
        assertThat(ColourSampler.sample(paper, listOf(line, paint))).isEqualTo(red)
    }

    @Test
    fun `a clear pixel on top lets the layer beneath show through`() {
        val picked = ColourSampler.sample(paper, listOf(SampledLayer(red), SampledLayer(clear)))

        assertThat(picked).isEqualTo(red)
    }

    @Test
    fun `a half transparent pixel blends with what is beneath it`() {
        // 50% black over white is mid grey. Rounding may land on 127 or 128.
        val halfBlack = 0x80000000.toInt()

        val picked = ColourSampler.sample(paper, listOf(SampledLayer(halfBlack)))

        assertThat(picked ushr 24).isEqualTo(0xFF)
        assertThat((picked shr 16) and 0xFF).isIn(127..128)
        assertThat((picked shr 8) and 0xFF).isIn(127..128)
        assertThat(picked and 0xFF).isIn(127..128)
    }

    @Test
    fun `layer opacity scales an opaque pixel the way the canvas draws it`() {
        // A reference image at 50% over white paper, as the tracing layer is.
        val picked = ColourSampler.sample(paper, listOf(SampledLayer(0xFF000000.toInt(), opacity = 0.5f)))

        assertThat((picked shr 16) and 0xFF).isIn(127..128)
    }

    @Test
    fun `a hidden layer is not picked from`() {
        val picked = ColourSampler.sample(paper, listOf(SampledLayer(red, visible = false)))

        assertThat(picked).isEqualTo(paper)
    }

    @Test
    fun `the result is always opaque even if the paper carries alpha`() {
        val translucentPaper = 0x80FFFFFF.toInt()

        val picked = ColourSampler.sample(translucentPaper, listOf(SampledLayer(clear)))

        assertThat(picked ushr 24).isEqualTo(0xFF)
    }
}
