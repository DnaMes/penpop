// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.content.res.Resources
import androidx.annotation.StringRes
import com.erdlabs.penpop.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One pickable colour, with a name a child's screen reader can speak.
 *
 * [nameRes] is the resource for every palette swatch and quick-colour, where a
 * name is known in advance. [computedName] exists only for a colour the user
 * mixed in the picker's wheel or square, which has no resource — resolving
 * that arbitrary hue happens through [ColourNamer.name] at pick time, and the
 * result is carried as plain text rather than invented resource ids for
 * every possible colour. [name] picks whichever is present, so a caller never
 * has to know which kind of [Swatch] it holds.
 */
data class Swatch(
    @StringRes val nameRes: Int,
    val argb: Int,
    val computedName: String? = null,
) {

    /** The name to speak or display: the computed one if this came from the mixer. */
    fun name(resources: Resources): String = computedName ?: resources.getString(nameRes)

    private val r get() = (argb shr 16) and 0xFF
    private val g get() = (argb shr 8) and 0xFF
    private val b get() = argb and 0xFF

    /** Position on the colour circle, 0..360. Meaningless for greys. */
    val hue: Float
        get() {
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val d = (mx - mn).toFloat()
            if (d == 0f) return 0f
            val h = when (mx) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * (((b - r) / d) + 2f)
                else -> 60f * (((r - g) / d) + 4f)
            }
            return if (h < 0f) h + 360f else h
        }

    /** 0 for grey, 1 for a pure hue. */
    val saturation: Float
        get() {
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            return if (mx == 0) 0f else (mx - mn).toFloat() / mx
        }

    /** Brightness, 0..1. */
    val value: Float get() = max(r, max(g, b)) / 255f
}

/**
 * The colours a child can paint with.
 *
 * The previous five swatches existed only so that a fill could be told apart
 * from a black brush dot while testing — never a real palette. A child
 * colouring in needs the full range, and the app this replaces offers one.
 *
 * Chosen rather than generated: an evenly-spaced algorithmic ramp produces
 * muddy in-between colours that nobody asks for. These are the families a
 * child actually names — red, orange, yellow, green, blue, purple, pink,
 * brown, grey — each with a light and a dark version so a drawing can have
 * shading without a colour mixer.
 *
 * Skin tones are included deliberately. A child drawing people will look for
 * them, and a palette without them quietly says those drawings are not
 * expected.
 */
object Palette {

    /** Columns in the picker grid. [COLOURS] is a whole multiple of this. */
    const val COLUMNS = 6

    val COLOURS: List<Swatch> = listOf(
        // Row 1 — full-strength hues, walking the colour circle in order so a
        // child can find "the green one" by position rather than by reading.
        Swatch(R.string.colour_red, 0xFFE53935.toInt()),
        Swatch(R.string.colour_orange, 0xFFFB8C00.toInt()),
        Swatch(R.string.colour_yellow, 0xFFFDD835.toInt()),
        // Yellow-green was missing entirely: nothing at all sat between 60 and
        // 120 degrees, so "grass green" or "lime" could not be picked.
        Swatch(R.string.colour_lime, 0xFF9CCC1F.toInt()),
        Swatch(R.string.colour_green, 0xFF43A047.toInt()),
        Swatch(R.string.colour_turquoise, 0xFF00ACC1.toInt()),

        // Row 2 — the rest of the circle, plus the two neutrals.
        Swatch(R.string.colour_blue, 0xFF1E88E5.toInt()),
        Swatch(R.string.colour_dark_blue, 0xFF0D47A1.toInt()),
        Swatch(R.string.colour_purple, 0xFF8E24AA.toInt()),
        Swatch(R.string.colour_pink, 0xFFE91E63.toInt()),
        Swatch(R.string.colour_white, 0xFFFFFFFF.toInt()),
        Swatch(R.string.colour_black, 0xFF000000.toInt()),

        // Row 3 — light versions, for skies, water and pastel work. Spread
        // apart deliberately: an earlier set crowded five of these into the
        // orange-yellow corner, where they were hard to tell apart.
        Swatch(R.string.colour_rose, 0xFFF8BBD0.toInt()),
        Swatch(R.string.colour_light_yellow, 0xFFFFF59D.toInt()),
        Swatch(R.string.colour_light_green, 0xFFA5D6A7.toInt()),
        Swatch(R.string.colour_light_blue, 0xFF81D4FA.toInt()),
        Swatch(R.string.colour_lilac, 0xFFB39DDB.toInt()),
        Swatch(R.string.colour_grey, 0xFF9E9E9E.toInt()),

        // Row 4 — darks for shading, and skin tones. Skin tones are here on
        // purpose: a child drawing people looks for them, and a palette
        // without them quietly says those drawings are not expected.
        Swatch(R.string.colour_dark_red, 0xFF8B1A1A.toInt()),
        Swatch(R.string.colour_dark_green, 0xFF1B5E20.toInt()),
        Swatch(R.string.colour_brown, 0xFF6D4C41.toInt()),
        Swatch(R.string.colour_skin_light, 0xFFFFDBC5.toInt()),
        Swatch(R.string.colour_skin_medium, 0xFFC68642.toInt()),
        Swatch(R.string.colour_skin_dark, 0xFF6A3A1B.toInt()),
    )

    /** Black on white paper — what a pencil does, and the least surprising start. */
    val DEFAULT: Swatch = COLOURS.first { it.argb == 0xFF000000.toInt() }

    /**
     * Rough perceptual distance between two colours.
     *
     * Weighted towards green because the eye is most sensitive there. Used to
     * assert no two swatches are so close that a child could not tell which
     * one they picked.
     */
    fun distance(a: Int, b: Int): Int {
        val dr = abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
        val dg = abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
        val db = abs((a and 0xFF) - (b and 0xFF))
        return (dr * 3 + dg * 4 + db * 2) / 9
    }
}
