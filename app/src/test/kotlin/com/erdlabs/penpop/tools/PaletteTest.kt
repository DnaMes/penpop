// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The colour palette.
 *
 * Five fixed swatches were a stopgap that existed only so a fill could be told
 * apart from a brush dot during testing. A child colouring in wants the full
 * range, and the app it replaces offers one.
 */
@RunWith(RobolectricTestRunner::class)
class PaletteTest {

    private fun resources() = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun `a mixed colour reports its computed name, not the placeholder`() {
        // Swatch carries both a resource id and, for a colour mixed in the
        // picker, a computed name. `name()` must prefer the computed one:
        // reading nameRes directly would label every mixed colour "Gemischte
        // Farbe" regardless of what the child actually picked. Nothing does
        // that today, and this is what keeps it that way.
        val mixed = Swatch(
            nameRes = com.erdlabs.penpop.R.string.picker_mixed_colour,
            argb = 0xFF123456.toInt(),
            computedName = "Dunkelblau",
        )

        assertThat(mixed.name(resources())).isEqualTo("Dunkelblau")
    }

    @Test
    fun `a palette swatch falls back to its resource`() {
        // The counterpart: without it the test above would pass against a
        // name() that ignored nameRes entirely.
        val fromPalette = Palette.COLOURS.first()

        assertThat(fromPalette.computedName).isNull()
        assertThat(fromPalette.name(resources())).isNotEmpty()
    }

    @Test
    fun `the palette covers the whole hue circle`() {
        // A palette missing a hue family is one a child will ask for and not
        // find. Check each sixth of the circle is represented.
        val hues = Palette.COLOURS
            .filter { it.saturation > 0.3f && it.value > 0.25f }
            .map { it.hue }
        for (sector in 0 until 6) {
            val from = sector * 60f
            val to = from + 60f
            assertThat(hues.any { it >= from && it < to }).isTrue()
        }
    }

    @Test
    fun `black and white are both present`() {
        // White is how a child "erases" by painting over, and it is the paper
        // colour, so it must be pickable.
        assertThat(Palette.COLOURS.map { it.argb }).contains(0xFF000000.toInt())
        assertThat(Palette.COLOURS.map { it.argb }).contains(0xFFFFFFFF.toInt())
    }

    @Test
    fun `every colour is fully opaque`() {
        // A semi-transparent fill would let the layer below show through and
        // break the "colour goes under the outline" guarantee in a way that is
        // invisible until it looks wrong.
        for (c in Palette.COLOURS) {
            assertThat((c.argb ushr 24) and 0xFF).isEqualTo(0xFF)
        }
    }

    @Test
    fun `every colour has a name`() {
        // The name becomes the contentDescription: TalkBack reads it, and the
        // device tests find the swatch by it.
        val resources = resources()
        for (c in Palette.COLOURS) {
            assertThat(c.name(resources)).isNotEmpty()
        }
    }

    @Test
    fun `names are unique`() {
        val resources = resources()
        val names = Palette.COLOURS.map { it.name(resources) }
        assertThat(names.toSet()).hasSize(names.size)
    }

    @Test
    fun `no two colours are indistinguishably close`() {
        // Two swatches a child cannot tell apart are two chances to pick the
        // wrong one.
        //
        // The threshold is 15, not something stricter, because of the skin
        // tones. "Haut dunkel" genuinely sits near "Braun" and "Haut hell"
        // near "Rosa" — that is what those colours ARE, and pushing them apart
        // to satisfy a number would make them worse at the job they exist for.
        // 15 still catches an accidental near-duplicate.
        val cols = Palette.COLOURS
        for (i in cols.indices) {
            for (j in i + 1 until cols.size) {
                val d = Palette.distance(cols[i].argb, cols[j].argb)
                assertThat(d).isGreaterThan(15)
            }
        }
    }

    @Test
    fun `the default is black`() {
        // Black on white paper is what a pencil does; it is the least
        // surprising starting state.
        assertThat(Palette.DEFAULT.argb).isEqualTo(0xFF000000.toInt())
    }

    @Test
    fun `the palette is big enough to feel complete but not overwhelming`() {
        // Enough to find "my" colour, few enough to scan. Fossify shows a
        // comparable count in its preset grid.
        assertThat(Palette.COLOURS.size).isAtLeast(18)
        assertThat(Palette.COLOURS.size).isAtMost(48)
    }

    @Test
    fun `rows divide evenly for a grid layout`() {
        // The picker lays the colours out in a grid; a ragged last row looks
        // broken.
        assertThat(Palette.COLOURS.size % Palette.COLUMNS).isEqualTo(0)
    }
}
