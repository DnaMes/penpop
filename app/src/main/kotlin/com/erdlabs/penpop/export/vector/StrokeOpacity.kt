// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import kotlin.math.hypot
import kotlin.math.pow

object StrokeOpacity {
    fun plainMean(segments: List<Segment>): Float = weighted(segments) { it.opacity }

    fun overlapCorrected(segments: List<Segment>): Float = weighted(segments) {
        val length = hypot((it.x1 - it.x0).toDouble(), (it.y1 - it.y0).toDouble()).toFloat()
        val k = 1f + it.width / length.coerceAtLeast(0.5f)
        1f - (1f - it.opacity.coerceIn(0f, 1f)).pow(k)
    }

    private fun weighted(segments: List<Segment>, value: (Segment) -> Float): Float {
        if (segments.isEmpty()) return 0f
        var totalWeight = 0.000001f
        var total = 0f
        for (segment in segments) {
            val weight = hypot((segment.x1 - segment.x0).toDouble(), (segment.y1 - segment.y0).toDouble()).toFloat()
            total += value(segment).coerceIn(0f, 1f) * weight
            totalWeight += weight
        }
        return (total / totalWeight).coerceIn(0f, 1f)
    }
}
