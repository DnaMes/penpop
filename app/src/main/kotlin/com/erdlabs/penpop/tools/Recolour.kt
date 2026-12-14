// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.erdlabs.penpop.fill.ScanlineFill
import kotlin.math.abs

/**
 * Swapping one colour for another across a layer.
 *
 * A child picks a colour before knowing what the picture will become, and
 * "make the whole flower red instead" is a reasonable wish rather than an
 * advanced editing request. Until now the only answers were undo, which
 * reaches back a few steps, and redrawing.
 *
 * **Alpha is compared with, not against.** A drawn line is one RGB value at
 * many alphas: `PressureDynamics` varies opacity along a stroke, and the
 * antialiased edge is nothing but a ramp of alpha. Matching on alpha as well —
 * which is right for the bucket fill, where the ramp is the region boundary —
 * would recolour the core of a stroke and leave its edge behind as a ghost of
 * the old colour. So the match is on RGB, the alpha of each pixel is preserved
 * exactly, and a fully transparent pixel is never touched.
 *
 * No Android types, so it runs as a plain JVM test, like the `fill` package.
 */
object Recolour {

    /**
     * Per-channel RGB difference still counted as "the same colour".
     *
     * Small on purpose. Strokes keep one RGB value and vary only in alpha, so
     * nothing needs bridging the way the fill's antialiasing ramp does — its
     * tolerance of 127 here would sweep up neighbouring colours. The slack that
     * remains covers pixels where two strokes of near-identical colour
     * composited.
     */
    const val DEFAULT_TOLERANCE = 24

    /** True when [pixel] carries ink and its RGB is within [tolerance] of [sample]. */
    fun matches(pixel: Int, sample: Int, tolerance: Int = DEFAULT_TOLERANCE): Boolean {
        if ((pixel ushr 24) and 0xFF == 0) return false
        if (abs(((pixel shr 16) and 0xFF) - ((sample shr 16) and 0xFF)) > tolerance) return false
        if (abs(((pixel shr 8) and 0xFF) - ((sample shr 8) and 0xFF)) > tolerance) return false
        if (abs((pixel and 0xFF) - (sample and 0xFF)) > tolerance) return false
        return true
    }

    /**
     * Replaces every pixel matching [sample] with [replacement]'s RGB, in place.
     *
     * Each pixel keeps its own alpha, which is what makes a recoloured line keep
     * its soft edge instead of growing a hard one.
     *
     * @return how many pixels changed.
     */
    fun replace(
        pixels: IntArray,
        sample: Int,
        replacement: Int,
        tolerance: Int = DEFAULT_TOLERANCE,
    ): Int {
        val rgb = replacement and 0x00FFFFFF
        var changed = 0
        for (i in pixels.indices) {
            val pixel = pixels[i]
            if (!matches(pixel, sample, tolerance)) continue
            val recoloured = (pixel and 0xFF000000.toInt()) or rgb
            if (recoloured != pixel) {
                pixels[i] = recoloured
                changed++
            }
        }
        return changed
    }

    /**
     * Replaces only the connected patch of colour under ([x], [y]).
     *
     * "Make this flower red" means this flower, not every black thing on the
     * page — a black flower beside a black house recolours alone. Two strokes
     * of the same colour that touch are one patch, which is understandable and
     * usually what was meant; telling them apart needs per-stroke geometry and
     * waits on the document keeping it.
     *
     * The walk is [ScanlineFill] with this object's matcher, so the soft edge
     * of a stroke — same RGB, lower alpha — comes along instead of ending the
     * region and leaving a halo of the old colour behind.
     *
     * @return how many pixels changed.
     */
    fun replaceRegion(
        pixels: IntArray,
        width: Int,
        height: Int,
        x: Int,
        y: Int,
        replacement: Int,
        tolerance: Int = DEFAULT_TOLERANCE,
    ): Int {
        val sample = sampleAt(pixels, width, height, x, y) ?: return 0
        val region = ScanlineFill.fill(
            pixels = pixels,
            width = width,
            height = height,
            startX = x,
            startY = y,
            tolerance = tolerance,
            blocked = null,
            matches = ::matches,
        )
        val rgb = replacement and 0x00FFFFFF
        var changed = 0
        for (i in region.indices) {
            if (!region[i]) continue
            val pixel = pixels[i]
            val recoloured = (pixel and 0xFF000000.toInt()) or rgb
            if (recoloured != pixel) {
                pixels[i] = recoloured
                changed++
            }
        }
        return changed
    }

    /**
     * The colour at ([x], [y]), or null where there is no ink.
     *
     * Deliberately not [ColourSampler]: that answers "what colour does a person
     * see here", compositing paper and every layer, which is right for the
     * eyedropper and wrong here. Replacing a colour needs the value actually
     * stored in the layer being changed — a half-transparent black line over
     * cream paper looks dark grey, and recolouring "dark grey" would match
     * nothing at all.
     */
    fun sampleAt(pixels: IntArray, width: Int, height: Int, x: Int, y: Int): Int? {
        if (x !in 0 until width || y !in 0 until height) return null
        val pixel = pixels[y * width + x]
        if ((pixel ushr 24) and 0xFF == 0) return null
        return pixel
    }
}
