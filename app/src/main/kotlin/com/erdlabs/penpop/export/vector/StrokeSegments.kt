// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.erdlabs.penpop.canvas.PressureDynamics
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.tools.BrushType

object StrokeSegments {

    fun of(entry: StrokeEntry): List<Segment> {
        val n = entry.pointCount
        if (n == 0) return emptyList()

        val brush = BrushType.valueOf(entry.tool)
        val points = entry.points

        fun pressure(index: Int): Float = points[index * 3 + 2].coerceIn(0.05f, 1f)

        fun segment(x0: Float, y0: Float, x1: Float, y1: Float, p: Float) = Segment(
            x0 = x0,
            y0 = y0,
            x1 = x1,
            y1 = y1,
            width = PressureDynamics.computeDynamicWidth(entry.width, p, brush),
            opacity = PressureDynamics.computeDynamicOpacity(entry.opacity, p, brush),
        )

        if (n == 1) {
            return listOf(segment(points[0], points[1], points[0], points[1], pressure(0)))
        }

        val result = ArrayList<Segment>(n)
        var tailX = points[0]
        var tailY = points[1]
        var previousPressure = pressure(0)

        for (i in 1 until n) {
            val pointX = points[i * 3]
            val pointY = points[i * 3 + 1]
            val midpointX = (pointX + tailX) / 2f
            val midpointY = (pointY + tailY) / 2f
            val currentPressure = pressure(i)
            result += segment(
                tailX,
                tailY,
                midpointX,
                midpointY,
                (previousPressure + currentPressure) / 2f,
            )
            tailX = midpointX
            tailY = midpointY
            previousPressure = currentPressure
        }

        val last = (n - 1) * 3
        result += segment(
            tailX,
            tailY,
            points[last],
            points[last + 1],
            pressure(n - 1),
        )
        return result
    }
}
