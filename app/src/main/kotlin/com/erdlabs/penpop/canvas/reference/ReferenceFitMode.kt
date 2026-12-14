// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas.reference

import androidx.annotation.StringRes
import com.erdlabs.penpop.R

/**
 * How a reference image is placed onto the non-editable background layer.
 *
 * [label] and [description] are resource ids rather than text, the same
 * reasoning as [com.erdlabs.penpop.tools.BrushType]: this is a plain enum
 * built at class-init, where there is no Context to resolve a string with, so
 * the resolving happens at the point of display instead.
 */
enum class ReferenceFitMode(@StringRes val label: Int, @StringRes val description: Int) {
    /** Fits the entire image within the canvas boundaries while preserving aspect ratio. */
    FIT_CENTER(R.string.reference_fit_center, R.string.reference_fit_center_description),

    /** Scales the image to fill the canvas completely, cropping overflow. */
    FILL_CROP(R.string.reference_fill_crop, R.string.reference_fill_crop_description),

    /**
     * Places the reference image on one half of the paper (left in landscape, top in portrait),
     * leaving the other half completely open for side-by-side drawing and inspiration.
     */
    SIDE_BY_SIDE(R.string.reference_side_by_side, R.string.reference_side_by_side_description),
}
