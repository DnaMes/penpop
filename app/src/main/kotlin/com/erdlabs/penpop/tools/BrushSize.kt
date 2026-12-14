// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

/** Range and unit conversion for the continuous brush-size control. */
object BrushSize {

    /** Smallest selectable width in physical-independent pixels (dp). */
    const val MIN_DP = 1f

    /** Largest selectable width in physical-independent pixels (dp). */
    const val MAX_DP = 64f

    /** Starting width: a useful middle value rather than either extreme. */
    const val DEFAULT_DP = 6f

    /** Resolves a dp width into pixels for a particular display density. */
    fun toPx(dp: Float, density: Float): Float =
        if (density <= 0f) dp else dp * density
}
