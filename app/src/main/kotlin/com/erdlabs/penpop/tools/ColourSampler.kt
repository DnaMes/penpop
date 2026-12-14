// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)

package com.erdlabs.penpop.tools

/** One layer's pixel at the sampled point, with the layer's own presentation state. */
data class SampledLayer(
    /** Non-premultiplied ARGB, as `Bitmap.getPixel` returns it. */
    val argb: Int,
    val opacity: Float = 1f,
    val visible: Boolean = true,
)

/**
 * Works out the colour a person sees at one point.
 *
 * Mirrors what `DrawingView.onDraw` does: opaque paper first, then every
 * visible layer in list order, each scaled by its own opacity. Reading a single
 * layer instead would return paper colour wherever an outline sits, which is
 * the wrong answer for "the colour of that line".
 *
 * No Android types, so it runs as a plain JVM test.
 */
object ColourSampler {

    /** The opaque colour under a point, given the paper and [layers] bottom to top. */
    fun sample(paper: Int, layers: List<SampledLayer>): Int {
        var r = (paper shr 16) and 0xFF
        var g = (paper shr 8) and 0xFF
        var b = paper and 0xFF

        for (layer in layers) {
            if (!layer.visible) continue
            val alpha = ((layer.argb ushr 24) / 255f) * layer.opacity.coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            r = mix(r, (layer.argb shr 16) and 0xFF, alpha)
            g = mix(g, (layer.argb shr 8) and 0xFF, alpha)
            b = mix(b, layer.argb and 0xFF, alpha)
        }
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** Source-over on an opaque backdrop, so the result never needs dividing by alpha. */
    private fun mix(beneath: Int, above: Int, alpha: Float): Int =
        (above * alpha + beneath * (1f - alpha) + 0.5f).toInt().coerceIn(0, 255)
}
