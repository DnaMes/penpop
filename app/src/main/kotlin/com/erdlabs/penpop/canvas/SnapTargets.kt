// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import kotlin.math.abs

/**
 * Points of what is already on the page that a new shape can catch on (issue #47):
 * the ends of a line, the corners of a rectangle or triangle, the four axis points
 * and the centre of an ellipse, and the first and last point of a freehand stroke.
 *
 * Read from the stroke log, in DOCUMENT pixels, as a flat `x, y, x, y, ...` array.
 * Pure Kotlin so the choice of targets and of the nearest one is tested on the JVM.
 * A drawing from before the log existed has no entries, so it has no targets and
 * snaps to nothing.
 */
object SnapTargets {

    val NONE = FloatArray(0)

    fun of(log: StrokeLog): FloatArray {
        val out = ArrayList<Float>()
        fun add(x: Float, y: Float) { out.add(x); out.add(y) }

        for (e in log.entries) {
            when (e.kind) {
                StrokeEntryKind.STROKE -> {
                    if (e.pointCount == 0) continue
                    add(e.points[0], e.points[1])
                    if (e.pointCount > 1) {
                        val last = (e.pointCount - 1) * 3
                        add(e.points[last], e.points[last + 1])
                    }
                }
                StrokeEntryKind.SHAPE -> {
                    if (e.pointCount < 2) continue
                    val x0 = e.points[0]; val y0 = e.points[1]
                    val x1 = e.points[3]; val y1 = e.points[4]
                    when (e.tool) {
                        "LINE" -> { add(x0, y0); add(x1, y1) }
                        "RECTANGLE" -> { add(x0, y0); add(x1, y0); add(x1, y1); add(x0, y1) }
                        "TRIANGLE" -> { add((x0 + x1) / 2f, y0); add(x1, y1); add(x0, y1) }
                        "CIRCLE" -> {
                            val cx = (x0 + x1) / 2f; val cy = (y0 + y1) / 2f
                            val rx = abs(x1 - x0) / 2f; val ry = abs(y1 - y0) / 2f
                            add(cx, cy); add(cx - rx, cy); add(cx + rx, cy); add(cx, cy - ry); add(cx, cy + ry)
                        }
                    }
                }
                else -> Unit // erases and colour swaps leave no point to join
            }
        }
        return out.toFloatArray()
    }

    /**
     * Keeps only the targets that still have ink on the page.
     *
     * The log remembers a shape after it has been rubbed out, and a ring on
     * empty paper is a catch nobody can see. [inkAt] says whether there is line
     * work at a DOCUMENT pixel; a target counts if there is some within [reach]
     * pixels, since a corner's own pixel can be a hair off the stored point.
     */
    fun visible(targets: FloatArray, reach: Int, inkAt: (x: Int, y: Int) -> Boolean): FloatArray {
        val kept = ArrayList<Float>()
        var i = 0
        while (i + 1 < targets.size) {
            val cx = Math.round(targets[i])
            val cy = Math.round(targets[i + 1])
            var found = false
            loop@ for (dy in -reach..reach) {
                for (dx in -reach..reach) {
                    if (inkAt(cx + dx, cy + dy)) { found = true; break@loop }
                }
            }
            if (found) { kept.add(targets[i]); kept.add(targets[i + 1]) }
            i += 2
        }
        return kept.toFloatArray()
    }

    /**
     * The index (of the x, y pair) of the target nearest to ([x], [y]) within
     * [radius], or -1. The first of two equally near wins, which keeps the choice
     * stable while the pointer moves.
     */
    fun nearest(targets: FloatArray, x: Float, y: Float, radius: Float): Int {
        var best = -1
        var bestDistSq = radius * radius
        var i = 0
        while (i + 1 < targets.size) {
            val dx = targets[i] - x
            val dy = targets[i + 1] - y
            val d = dx * dx + dy * dy
            if (d <= bestDistSq && (best < 0 || d < bestDistSq)) {
                best = i / 2
                bestDistSq = d
            }
            i += 2
        }
        return best
    }
}
