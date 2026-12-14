// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

/**
 * Whether a stroke log may be believed about the layer it claims to describe.
 *
 * One rule, two consumers: recolouring one stroke ([StrokeRecolour]) and the
 * vector export (`LineExport`). A log that has been wrong once must not be
 * allowed to be wrong loudly, so both refuse it the same way.
 */
object LogTrust {
    /**
     * How much of the inked area may differ between the replay and the layer.
     * Replays at another zoom than the drawing was made at differ by under 1 %
     * (measured, see the stroke-geometry spec); this leaves room for that, and
     * no more.
     */
    const val TRUST_LIMIT = 0.05f

    /** Whether [replayed] is the same picture as [actual], give or take rounding. */
    fun explains(replayed: IntArray, actual: IntArray): Boolean {
        var inked = 0
        var differing = 0
        for (i in actual.indices) {
            if ((actual[i] ushr 24) != 0 || (replayed[i] ushr 24) != 0) inked++
            if (replayed[i] != actual[i]) differing++
        }
        if (inked == 0) return true
        return differing.toFloat() / inked <= TRUST_LIMIT
    }
}
