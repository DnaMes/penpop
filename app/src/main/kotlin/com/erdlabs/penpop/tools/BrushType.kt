// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import androidx.annotation.StringRes
import com.erdlabs.penpop.R

/**
 * Available preset brush types with distinctive rendering characteristics.
 *
 * [title] and [description] are resource ids rather than text: this is a plain
 * enum built at class-init, where there is no Context to resolve a string with,
 * so the resolving happens at the point of display instead.
 *
 * The constant names are not display names and are not derived from them. They
 * are safe to compare and store; the resources are not.
 */
enum class BrushType(
    @StringRes val title: Int,
    @StringRes val description: Int,
    val defaultOpacity: Float,
    val defaultSizeDp: Float,
) {
    PEN(
        title = R.string.brush_pen,
        description = R.string.brush_pen_description,
        defaultOpacity = 1.0f,
        defaultSizeDp = 6f,
    ),
    PAINTBRUSH(
        title = R.string.brush_paintbrush,
        description = R.string.brush_paintbrush_description,
        defaultOpacity = 0.85f,
        defaultSizeDp = 14f,
    ),
    PENCIL(
        title = R.string.brush_pencil,
        description = R.string.brush_pencil_description,
        defaultOpacity = 0.85f,
        defaultSizeDp = 3f,
    ),
    CHARCOAL(
        title = R.string.brush_charcoal,
        description = R.string.brush_charcoal_description,
        defaultOpacity = 0.65f,
        defaultSizeDp = 18f,
    ),
    FOUNTAIN_PEN(
        title = R.string.brush_fountain_pen,
        description = R.string.brush_fountain_pen_description,
        defaultOpacity = 0.95f,
        defaultSizeDp = 5f,
    );

    companion object {
        val DEFAULT = PEN
    }
}
