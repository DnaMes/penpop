// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.StringRes
import com.erdlabs.penpop.R
import com.erdlabs.penpop.export.vector.SvgNumbers
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The printed rule on the paper: lines, squares, dots, a triangle grid (#48).
 *
 * A property of the PAPER, not of the artwork. It is drawn between the paper
 * colour and the layers, so the bucket fill never sees it, the stroke log never
 * records it, and a rubbed-out stroke leaves the rule behind. The constant
 * names are written into manifest.json and preferences: data, never renamed.
 *
 * The spacing is a fixed count across the shorter side of the page, so a
 * pattern looks the same on a tablet and a phone and a child's "square" is
 * always a comfortable size to colour.
 */
enum class PaperPattern(@StringRes val label: Int, private val perShortSide: Int) {
    NONE(R.string.pattern_none, 0),
    LINES(R.string.pattern_lines, 18),
    SQUARES(R.string.pattern_squares, 26),
    BIG_SQUARES(R.string.pattern_big_squares, 11),
    DOTS(R.string.pattern_dots, 26),
    TRIANGLES(R.string.pattern_triangles, 16),
    ;

    /**
     * The rule as plain numbers in DOCUMENT pixels: [segments] as x0, y0, x1, y1
     * quadruples (already clipped to the page), [dots] as x, y pairs.
     */
    class Geometry(
        val segments: FloatArray,
        val dots: FloatArray,
        val strokeWidth: Float,
        val dotRadius: Float,
    )

    /** The paper as pixels (#53): [paper] with this rule printed on it, at any size. */
    fun pixels(w: Int, h: Int, paper: Int): IntArray {
        if (this == NONE) return IntArray(w * h) { paper }
        val ground = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = Canvas(ground)
        canvas.drawColor(paper)
        draw(canvas, geometry(w, h), paper, Paint(Paint.ANTI_ALIAS_FLAG))
        return IntArray(w * h).also { ground.getPixels(it, 0, w, 0, 0, w, h); ground.recycle() }
    }

    fun geometry(w: Int, h: Int): Geometry {
        val short = min(w, h).toFloat()
        val strokeWidth = max(1.5f, short / 700f)
        if (this == NONE) return Geometry(FloatArray(0), FloatArray(0), strokeWidth, 0f)

        val step = short / perShortSide
        val width = w.toFloat()
        val height = h.toFloat()
        val seg = ArrayList<Float>()
        val dots = ArrayList<Float>()

        fun horizontals(spacing: Float) {
            var y = spacing
            while (y < height) { clipped(seg, 0f, y, width, y, width, height); y += spacing }
        }
        fun verticals(spacing: Float) {
            var x = spacing
            while (x < width) { clipped(seg, x, 0f, x, height, width, height); x += spacing }
        }

        when (this) {
            NONE -> Unit
            LINES -> horizontals(step)
            SQUARES, BIG_SQUARES -> { horizontals(step); verticals(step) }
            DOTS -> {
                var y = step
                while (y < height) {
                    var x = step
                    while (x < width) { dots.add(x); dots.add(y); x += step }
                    y += step
                }
            }
            TRIANGLES -> {
                // Equilateral cells: rows step * sqrt(3)/2 apart, and two
                // families of 60 degree diagonals that cross a row every step.
                val run = height / SQRT3
                horizontals(step * SQRT3 / 2f)
                var x = -ceil(run / step) * step
                while (x < width) {
                    clipped(seg, x, 0f, x + run, height, width, height)
                    x += step
                }
                x = step
                while (x < width + run) {
                    clipped(seg, x, 0f, x - run, height, width, height)
                    x += step
                }
            }
        }
        return Geometry(seg.toFloatArray(), dots.toFloatArray(), strokeWidth, strokeWidth * 1.6f)
    }

    companion object {
        private const val SQRT3 = 1.7320508f

        /** Anything unreadable or unknown is plain paper: the pattern was never promised. */
        fun fromName(name: String?): PaperPattern =
            entries.firstOrNull { it.name == name } ?: NONE

        /**
         * The colour of the rule on [paper]: a muted blue-grey mixed into the
         * paper, so it reads as printed on it and never competes with a pencil
         * line. Opaque, so the PNG and the SVG agree to the bit.
         */
        fun ruleColour(paper: Int): Int {
            val r = (paper shr 16) and 0xFF
            val g = (paper shr 8) and 0xFF
            val b = paper and 0xFF
            val light = (0.299f * r + 0.587f * g + 0.114f * b) >= 128f
            val ink = if (light) 0x5B7C99 else 0xB8C8D8
            fun mix(a: Int, c: Int) = (a + (c - a) * RULE_STRENGTH).roundToInt()
            return (0xFF shl 24) or
                (mix(r, (ink shr 16) and 0xFF) shl 16) or
                (mix(g, (ink shr 8) and 0xFF) shl 8) or
                mix(b, ink and 0xFF)
        }

        private const val RULE_STRENGTH = 0.38f

        /** Paints [geometry] in DOCUMENT space; the caller has set the transform. */
        fun draw(canvas: Canvas, geometry: Geometry, paper: Int, paint: Paint) {
            paint.color = ruleColour(paper)
            paint.style = Paint.Style.STROKE
            if (geometry.segments.isNotEmpty()) {
                paint.strokeCap = Paint.Cap.BUTT
                paint.strokeWidth = geometry.strokeWidth
                canvas.drawLines(geometry.segments, paint)
            }
            if (geometry.dots.isNotEmpty()) {
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = geometry.dotRadius * 2f
                canvas.drawPoints(geometry.dots, paint)
            }
        }

        /** The rule as an SVG group, or nothing for plain paper. */
        fun svg(geometry: Geometry, paper: Int, out: StringBuilder) {
            if (geometry.segments.isEmpty() && geometry.dots.isEmpty()) return
            val colour = String.format("#%06x", ruleColour(paper) and 0xFFFFFF)
            out.append("""  <g id="paper-pattern">""").append("\n")
            if (geometry.segments.isNotEmpty()) {
                out.append("""    <path fill="none" stroke="$colour" stroke-width="${SvgNumbers.fmt(geometry.strokeWidth)}" d="""")
                val s = geometry.segments
                for (i in s.indices step 4) {
                    if (i > 0) out.append(' ')
                    out.append('M').append(SvgNumbers.fmt(s[i])).append(' ').append(SvgNumbers.fmt(s[i + 1]))
                    out.append('L').append(SvgNumbers.fmt(s[i + 2])).append(' ').append(SvgNumbers.fmt(s[i + 3]))
                }
                out.append("\" />\n")
            }
            if (geometry.dots.isNotEmpty()) {
                val r = geometry.dotRadius
                out.append("""    <path fill="$colour" d="""")
                val d = geometry.dots
                for (i in d.indices step 2) {
                    if (i > 0) out.append(' ')
                    out.append('M').append(SvgNumbers.fmt(d[i] - r)).append(' ').append(SvgNumbers.fmt(d[i + 1]))
                    out.append('a').append(SvgNumbers.fmt(r)).append(' ').append(SvgNumbers.fmt(r))
                    out.append(" 0 1 0 ").append(SvgNumbers.fmt(2 * r)).append(" 0")
                    out.append('a').append(SvgNumbers.fmt(r)).append(' ').append(SvgNumbers.fmt(r))
                    out.append(" 0 1 0 ").append(SvgNumbers.fmt(-2 * r)).append(" 0z")
                }
                out.append("\" />\n")
            }
            out.append("  </g>\n")
        }

        /** Liang-Barsky: adds the part of the segment inside 0..w x 0..h, if any. */
        private fun clipped(out: MutableList<Float>, x0: Float, y0: Float, x1: Float, y1: Float, w: Float, h: Float) {
            var t0 = 0f
            var t1 = 1f
            val dx = x1 - x0
            val dy = y1 - y0
            fun edge(p: Float, q: Float): Boolean {
                if (abs(p) < 1e-6f) return q >= 0f
                val r = q / p
                if (p < 0f) { if (r > t1) return false; if (r > t0) t0 = r }
                else { if (r < t0) return false; if (r < t1) t1 = r }
                return true
            }
            if (edge(-dx, x0) && edge(dx, w - x0) && edge(-dy, y0) && edge(dy, h - y0)) {
                out.add(x0 + t0 * dx); out.add(y0 + t0 * dy)
                out.add(x0 + t1 * dx); out.add(y0 + t1 * dy)
            }
        }
    }
}
