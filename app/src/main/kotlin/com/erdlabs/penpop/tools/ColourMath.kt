// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** An opaque colour in the HSV model used by the continuous colour mixer. */
data class HsvColour(val hue: Float, val saturation: Float, val value: Float)

/** Pure colour conversion helpers, independent of Android graphics APIs. */
object ColourMath {

    fun fromArgb(argb: Int): HsvColour {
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
        return HsvColour(hue, saturation, maximum)
    }

    fun toArgb(colour: HsvColour): Int {
        val hue = colour.hue.coerceIn(0f, 360f)
        val saturation = colour.saturation.coerceIn(0f, 1f)
        val value = colour.value.coerceIn(0f, 1f)
        val chroma = value * saturation
        val sector = (hue / 60f).toInt().coerceAtMost(5)
        val x = chroma * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
        val match = value - chroma
        val channels = when (sector) {
            0 -> Triple(chroma, x, 0f)
            1 -> Triple(x, chroma, 0f)
            2 -> Triple(0f, chroma, x)
            3 -> Triple(0f, x, chroma)
            4 -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }

        fun channel(value: Float): Int = ((value + match) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or
            (channel(channels.first) shl 16) or
            (channel(channels.second) shl 8) or
            channel(channels.third)
    }
}
