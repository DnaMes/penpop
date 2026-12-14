// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import android.graphics.Bitmap

/**
 * One raster layer: an ARGB bitmap plus presentation metadata.
 *
 * At the target resolution of 1600x2560 each layer costs about 16 MB, which is
 * why kid mode is capped at two.
 */
class Layer(
    val bitmap: Bitmap,
    val role: LayerRole,
    var name: String,
    var visible: Boolean = true,
    var opacity: Float = 1f,
) {
    init {
        require(opacity in 0f..1f) { "opacity must be 0..1, was $opacity" }
        require(bitmap.config == Bitmap.Config.ARGB_8888) {
            "layer bitmaps must be ARGB_8888, was ${bitmap.config}"
        }
    }

    val width: Int get() = bitmap.width
    val height: Int get() = bitmap.height

    /** Background reference layers are non-editable to prevent accidental modification during drawing or erasing. */
    val isEditable: Boolean get() = role != LayerRole.BACKGROUND
}
