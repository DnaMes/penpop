// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Names for colours that are not in [Palette].
 *
 * Issue #6 adds a full HSV mixer behind the swatch grid, and a mixed colour has
 * no name — but a name is not decoration here. It becomes the
 * `contentDescription`, which TalkBack speaks and which every device test uses
 * to find a control through `uiautomator dump`.
 *
 * The names come from a **frozen** hue/saturation/value table rather than from
 * the nearest [Palette] swatch. Deriving them from the palette would mean that
 * editing a swatch silently renames unrelated mixed colours and breaks device
 * tests that had nothing to do with the change. The table is independent on
 * purpose.
 *
 * The exact colour value is deliberately NOT part of the spoken name — a hex
 * code read aloud is useless. Tests that need an exact colour match on
 * [ColourNamer.testTag] instead.
 *
 * Pinned to the `de` qualifier: Robolectric otherwise resolves the default
 * `values/` (English) resources, and these assertions check the German wording
 * a child actually reads, per the label's own convention that German is the
 * tested language.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de")
class ColourNamerTest {

    private fun resources() = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun `the same colour always produces the same name`() {
        // Stability is the whole point: a device test may hardcode a name, so
        // the mapping must not drift between runs or releases.
        val resources = resources()
        val c = 0xFF1E88E5.toInt()
        assertThat(ColourNamer.name(c, resources)).isEqualTo(ColourNamer.name(c, resources))
    }

    @Test
    fun `a saturated blue is named blue`() {
        assertThat(ColourNamer.name(0xFF1E88E5.toInt(), resources())).contains("Blau")
    }

    @Test
    fun `a saturated red is named red`() {
        assertThat(ColourNamer.name(0xFFE53935.toInt(), resources())).contains("Rot")
    }

    @Test
    fun `brightness appears in the name`() {
        // A light and a dark version of one hue must not read identically —
        // in the recents row they would be indistinguishable to a screen
        // reader user.
        val resources = resources()
        val light = ColourNamer.name(0xFF81D4FA.toInt(), resources)
        val dark = ColourNamer.name(0xFF0D47A1.toInt(), resources)
        assertThat(light).isNotEqualTo(dark)
    }

    @Test
    fun `unsaturated colours are named as neutrals, not as a hue`() {
        // A near-grey has a hue value, but it is meaningless — announcing
        // "Blau" for something the user sees as grey is worse than useless.
        val resources = resources()
        assertThat(ColourNamer.name(0xFF000000.toInt(), resources)).isEqualTo("Schwarz")
        assertThat(ColourNamer.name(0xFFFFFFFF.toInt(), resources)).isEqualTo("Weiß")
        assertThat(ColourNamer.name(0xFF9E9E9E.toInt(), resources)).contains("Grau")
    }

    @Test
    fun `every hue on the circle yields a non-empty name`() {
        // Walk the whole circle at full saturation. A gap in the table would
        // leave some pickable colour with no contentDescription at all, which
        // is an accessibility hole and an untestable control.
        val resources = resources()
        for (hue in 0 until 360) {
            val argb = hsvToArgb(hue.toFloat(), 1f, 1f)
            assertThat(ColourNamer.name(argb, resources)).isNotEmpty()
        }
    }

    @Test
    fun `the test tag carries the exact colour`() {
        // Names collide by design — many mixed colours are "Helles Blau". That
        // is fine for speech and useless for automation, so the exact value
        // travels separately.
        assertThat(ColourNamer.testTag(0xFF1E88E5.toInt()))
            .isEqualTo(ColourNamer.testTag(0xFF1E88E5.toInt()))
        assertThat(ColourNamer.testTag(0xFF1E88E5.toInt()))
            .isNotEqualTo(ColourNamer.testTag(0xFF1E88E6.toInt()))
    }

    @Test
    fun `a palette colour keeps its palette name`() {
        // A colour that IS a swatch must not be announced by two different
        // names depending on where it was picked. The swatch name wins.
        val resources = resources()
        for (swatch in Palette.COLOURS) {
            assertThat(ColourNamer.name(swatch.argb, resources)).isEqualTo(swatch.name(resources))
        }
    }

    /** Minimal HSV to ARGB, so the test does not depend on android.graphics. */
    private fun hsvToArgb(h: Float, s: Float, v: Float): Int {
        val c = v * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun ch(f: Float) = ((f + m) * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}
