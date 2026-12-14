// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.content.res.Resources
import com.erdlabs.penpop.R
import kotlin.math.max
import kotlin.math.min

/**
 * Gives mixed colours a stable, coarse spoken name.
 *
 * Palette swatches keep their explicit names. Every other colour is classified
 * against this frozen HSV table rather than against [Palette.COLOURS], so
 * changing a swatch cannot silently rename an unrelated mixed colour. The hue
 * table below reads its own `hue_*` string resources, deliberately separate
 * from the `colour_*` resources [Palette] uses — they may share the same
 * German word, but neither reads from the other.
 */
object ColourNamer {

    private data class Hsv(val hue: Float, val saturation: Float, val value: Float)

    private val hueNames = listOf(
        15f to R.string.hue_red,
        45f to R.string.hue_orange,
        70f to R.string.hue_yellow,
        90f to R.string.hue_lime,
        150f to R.string.hue_green,
        195f to R.string.hue_turquoise,
        255f to R.string.hue_blue,
        285f to R.string.hue_purple,
        330f to R.string.hue_pink,
        360f to R.string.hue_red,
    )

    /** Returns the stable spoken name for an opaque ARGB colour. */
    fun name(argb: Int, resources: Resources): String {
        Palette.COLOURS.firstOrNull { it.argb == argb }?.let { return it.name(resources) }

        val hsv = toHsv(argb)
        if (hsv.value <= 0.04f) return resources.getString(R.string.hue_black)
        if (hsv.saturation <= 0.08f) {
            return when {
                hsv.value >= 0.96f -> resources.getString(R.string.hue_white)
                hsv.value <= 0.22f -> resources.getString(R.string.hue_dark_grey)
                hsv.value >= 0.78f -> resources.getString(R.string.hue_light_grey)
                else -> resources.getString(R.string.hue_grey)
            }
        }

        val hue = hueNames.first { hsv.hue < it.first }.second
        return when {
            hsv.value >= 0.78f -> resources.getString(R.string.hue_light, resources.getString(hue))
            hsv.value <= 0.30f -> resources.getString(R.string.hue_dark, resources.getString(hue))
            else -> resources.getString(hue)
        }
    }

    /** Exact value for test tags; the spoken name intentionally stays coarse. */
    fun testTag(argb: Int): String =
        "colour-" + argb.toUInt().toString(radix = 16).padStart(8, '0')

    private fun toHsv(argb: Int): Hsv {
        val red = ((argb shr 16) and 0xFF) / 255f
        val green = ((argb shr 8) and 0xFF) / 255f
        val blue = (argb and 0xFF) / 255f
        val maximum = max(red, max(green, blue))
        val minimum = min(red, min(green, blue))
        val delta = maximum - minimum

        val hue = if (delta == 0f) {
            0f
        } else {
            val raw = when (maximum) {
                red -> 60f * ((green - blue) / delta)
                green -> 60f * ((blue - red) / delta + 2f)
                else -> 60f * ((red - green) / delta + 4f)
            }
            if (raw < 0f) raw + 360f else raw
        }
        val saturation = if (maximum == 0f) 0f else delta / maximum
        return Hsv(hue, saturation, maximum)
    }
}
