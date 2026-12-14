// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

/** Which tool the user has selected. */
enum class ToolKind {
    BRUSH,
    ERASER,
    BUCKET,
    EYEDROPPER,
    RECOLOUR,
    LINE,
    RECTANGLE,
    CIRCLE,
    TRIANGLE,
    TEXT,
}

/**
 * A drawing tool.
 *
 * The brush is driven by [com.erdlabs.penpop.canvas.DrawingView] through
 * [com.erdlabs.penpop.canvas.WetStroke]; the eraser collects a path and applies
 * it on lift, and the bucket and the eyedropper act on the document directly.
 * The common interface exists so the UI selects a tool rather than branching on
 * one.
 */
interface Tool {
    val kind: ToolKind
}
