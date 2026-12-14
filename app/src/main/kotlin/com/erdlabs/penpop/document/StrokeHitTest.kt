// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Which stroke was the tap aimed at.
 *
 * Pure geometry over the [StrokeLog], with no Android types, so it is tested as
 * plain JVM code. The question it answers is the one the recolour tool could not
 * before the log existed: at a place where two strokes cross, *which one*.
 *
 * The rule follows what the child sees. A tap that lands **inside** a stroke's
 * drawn width picks the newest such stroke — the one on top. Only if it lands
 * inside none does the nearest one within a small slack win, because a fingertip
 * is a good deal fatter than a pencil line and a tap that misses by two pixels
 * should still count.
 *
 * It does not know about erasing. A stroke cut in two by the eraser is still one
 * entry, and a tap in the gap would be "inside" it; the caller requires the tap
 * to land on a visible line pixel first, which is what rules that out.
 */
object StrokeHitTest {

    /**
     * How far past the edge of a stroke a tap may land and still count, in
     * document pixels.
     */
    const val SLACK = 8f

    /**
     * The widest a stroke gets, as a multiple of its recorded base width. Pen
     * pressure scales width up to 1.6x for the fountain pen (see
     * `PressureDynamics`); reaching for the maximum makes a hard-pressed stroke
     * selectable across all of its visible width.
     */
    private const val MAX_WIDTH_FACTOR = 1.6f

    /** The entry the tap at ([x], [y]) is aimed at, or null when it hit nothing. */
    fun pick(log: StrokeLog, x: Float, y: Float): StrokeEntry? {
        var inside: StrokeEntry? = null
        var nearest: StrokeEntry? = null
        var nearestGap = Float.MAX_VALUE

        for (entry in log.entries) {
            if (entry.kind != StrokeEntryKind.STROKE && entry.kind != StrokeEntryKind.SHAPE) continue
            val gap = gap(entry, x, y) ?: continue
            // Entries are oldest first, so overwriting keeps the newest.
            if (gap <= 0f) inside = entry
            if (gap <= nearestGap) {
                nearest = entry
                nearestGap = gap
            }
        }
        return inside ?: nearest?.takeIf { nearestGap <= SLACK }
    }

    /**
     * How far the tap is from the edge of [entry]: negative inside the stroke,
     * positive outside. Null when the entry has nothing to measure against.
     */
    fun gap(entry: StrokeEntry, x: Float, y: Float): Float? {
        val line = outline(entry)
        if (line.size < 2) return null
        val halfWidth = entry.width * MAX_WIDTH_FACTOR / 2f

        if (line.size == 2) return hypot(x - line[0], y - line[1]) - halfWidth

        var best = Float.MAX_VALUE
        var i = 0
        while (i + 3 < line.size) {
            best = min(best, distanceToSegment(x, y, line[i], line[i + 1], line[i + 2], line[i + 3]))
            i += 2
        }
        return best - halfWidth
    }

    /**
     * The centreline of [entry] as flat x, y pairs: the recorded points of a
     * freehand stroke, or the outline of a shape. Shapes are drawn as outlines,
     * never filled, so a tap inside a rectangle is not a tap on it.
     */
    fun outline(entry: StrokeEntry): FloatArray = when (entry.kind) {
        StrokeEntryKind.STROKE -> FloatArray(entry.pointCount * 2).also { out ->
            for (i in 0 until entry.pointCount) {
                out[i * 2] = entry.points[i * 3]
                out[i * 2 + 1] = entry.points[i * 3 + 1]
            }
        }
        StrokeEntryKind.SHAPE -> shapeOutline(entry)
        else -> FloatArray(0)
    }

    private fun shapeOutline(entry: StrokeEntry): FloatArray {
        if (entry.pointCount < 2) return FloatArray(0)
        val x0 = entry.points[0]
        val y0 = entry.points[1]
        val x1 = entry.points[3]
        val y1 = entry.points[4]
        return when (entry.tool) {
            "LINE" -> floatArrayOf(x0, y0, x1, y1)
            "RECTANGLE" -> {
                val l = min(x0, x1); val t = min(y0, y1)
                val r = max(x0, x1); val b = max(y0, y1)
                floatArrayOf(l, t, r, t, r, b, l, b, l, t)
            }
            "CIRCLE" -> {
                val cx = (x0 + x1) / 2f
                val cy = (y0 + y1) / 2f
                val rx = kotlin.math.abs(x1 - x0) / 2f
                val ry = kotlin.math.abs(y1 - y0) / 2f
                val steps = 72
                FloatArray((steps + 1) * 2).also { out ->
                    for (k in 0..steps) {
                        val a = 2.0 * PI * k / steps
                        out[k * 2] = cx + rx * cos(a).toFloat()
                        out[k * 2 + 1] = cy + ry * sin(a).toFloat()
                    }
                }
            }
            "TRIANGLE" -> {
                // The three corners ShapeGeometry builds, closed back to the apex.
                val ax = (x0 + x1) / 2f
                floatArrayOf(ax, y0, x1, y1, x0, y1, ax, y0)
            }
            else -> FloatArray(0)
        }
    }

    private fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}
