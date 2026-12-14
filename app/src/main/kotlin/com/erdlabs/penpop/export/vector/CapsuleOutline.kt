// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import kotlin.math.hypot

/**
 * The outline of a pressure stroke as SVG path data: one closed subpath per
 * segment, each the capsule (or, for the fountain pen, the square-capped
 * rectangle) the live renderer draws for it.
 *
 * Every subpath runs the same way round — counter-clockwise on screen, y down —
 * so that `fill-rule="nonzero"` makes the whole path the UNION of its capsules
 * with no polygon-boolean step. The arcs use sweep flag 0 for that reason: with
 * the rectangle part running bottom, right, top, left, a cap that bulges
 * outwards is a counter-clockwise arc.
 */
object CapsuleOutline {
    fun pathData(segments: List<Segment>, squareCaps: Boolean): String = buildString {
        segments.forEach { segment ->
            require(segment.width.isFinite()) { "segment width must be finite" }
            val dx = segment.x1 - segment.x0
            val dy = segment.y1 - segment.y0
            val length = hypot(dx, dy)
            val radius = segment.width / 2f
            require(radius.isFinite()) { "segment radius must be finite" }

            if (length == 0f) {
                circle(this, segment.x0, segment.y0, radius)
            } else if (squareCaps) {
                rectangle(this, segment, dx / length, dy / length, radius)
            } else {
                roundCapsule(this, segment, dx / length, dy / length, radius)
            }
        }
    }

    private fun roundCapsule(out: StringBuilder, s: Segment, ux: Float, uy: Float, r: Float) {
        val nx = -uy * r
        val ny = ux * r
        command(out, "M", s.x0 + nx, s.y0 + ny)
        command(out, "L", s.x1 + nx, s.y1 + ny)
        out.append(" A ").append(SvgNumbers.fmt(r)).append(' ').append(SvgNumbers.fmt(r))
            .append(" 0 0 0 ").append(SvgNumbers.fmt(s.x1 - nx)).append(' ')
            .append(SvgNumbers.fmt(s.y1 - ny))
        command(out, "L", s.x0 - nx, s.y0 - ny)
        out.append(" A ").append(SvgNumbers.fmt(r)).append(' ').append(SvgNumbers.fmt(r))
            .append(" 0 0 0 ").append(SvgNumbers.fmt(s.x0 + nx)).append(' ')
            .append(SvgNumbers.fmt(s.y0 + ny)).append(" Z")
    }

    private fun rectangle(out: StringBuilder, s: Segment, ux: Float, uy: Float, r: Float) {
        val nx = -uy * r
        val ny = ux * r
        command(out, "M", s.x0 - ux * r + nx, s.y0 - uy * r + ny)
        command(out, "L", s.x1 + ux * r + nx, s.y1 + uy * r + ny)
        command(out, "L", s.x1 + ux * r - nx, s.y1 + uy * r - ny)
        command(out, "L", s.x0 - ux * r - nx, s.y0 - uy * r - ny)
        out.append(" Z")
    }

    private fun circle(out: StringBuilder, x: Float, y: Float, r: Float) {
        command(out, "M", x - r, y)
        out.append(" A ").append(SvgNumbers.fmt(r)).append(' ').append(SvgNumbers.fmt(r))
            .append(" 0 1 0 ").append(SvgNumbers.fmt(x + r)).append(' ')
            .append(SvgNumbers.fmt(y))
        out.append(" A ").append(SvgNumbers.fmt(r)).append(' ').append(SvgNumbers.fmt(r))
            .append(" 0 1 0 ").append(SvgNumbers.fmt(x - r)).append(' ')
            .append(SvgNumbers.fmt(y)).append(" Z")
    }

    private fun command(out: StringBuilder, command: String, x: Float, y: Float) {
        out.append(if (out.isEmpty()) "" else " ")
            .append(command).append(' ').append(SvgNumbers.fmt(x)).append(' ')
            .append(SvgNumbers.fmt(y))
    }
}
