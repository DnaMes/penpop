// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.erdlabs.penpop.tools.BrushType

/**
 * The average tone the paper grain leaves on pencil and charcoal (issue #24).
 *
 * The SVG export cannot carry the grain, so its flat fill is dimmed by the mean
 * of the mask instead: the line then sits at the same overall tone as on the
 * screen, and only the texture is lost. Pure Kotlin like the rest of this
 * package; the numbers are the mean alpha of the two mask tiles in
 * `canvas.Grain`, and `GrainTest` fails if the tiles ever change without them.
 */
object GrainTone {
    const val PENCIL = 0.73f
    const val CHARCOAL = 0.47f

    fun of(brush: BrushType): Float = when (brush) {
        BrushType.PENCIL -> PENCIL
        BrushType.CHARCOAL -> CHARCOAL
        else -> 1f
    }
}
