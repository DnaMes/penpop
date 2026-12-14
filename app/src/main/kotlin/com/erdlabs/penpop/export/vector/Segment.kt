// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

/**
 * One straight piece of a pressure stroke, as the live renderer draws it: a line
 * from ([x0], [y0]) to ([x1], [y1]) in DOCUMENT pixels, stroked with round caps
 * (square for the fountain pen) at [width] and [opacity].
 *
 * [width] is a **diameter** — it is `Paint.strokeWidth`, so a capsule built from
 * it has radius `width / 2`. [opacity] is the segment's own dynamic opacity,
 * before the colour's alpha is folded in.
 */
data class Segment(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val width: Float,
    val opacity: Float,
)
