// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import kotlin.math.floor

/**
 * Maps between screen coordinates and document (bitmap) coordinates.
 *
 * Forward direction (document to screen) is `screen = doc * scale + offset`.
 *
 * Every pixel-level operation — bucket fill above all — must convert through
 * this type. Fossify samples canvas-space coordinates against a screen-space
 * bitmap, which is why their bucket fill hits the wrong pixel whenever the
 * canvas has been zoomed or panned (their issue #20).
 */
data class CanvasTransform(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
) {
    init {
        require(scale > 0f) { "scale must be positive, was $scale" }
    }

    fun screenToDocument(screenX: Float, screenY: Float): Pair<Float, Float> =
        ((screenX - offsetX) / scale) to ((screenY - offsetY) / scale)

    fun documentToScreen(docX: Float, docY: Float): Pair<Float, Float> =
        (docX * scale + offsetX) to (docY * scale + offsetY)

    /**
     * Converts a screen point to an integer document pixel, or `null` when the
     * point falls outside a [docWidth] x [docHeight] document.
     */
    fun screenToDocumentPixel(
        screenX: Float,
        screenY: Float,
        docWidth: Int,
        docHeight: Int,
    ): Pair<Int, Int>? {
        val (fx, fy) = screenToDocument(screenX, screenY)
        val x = floor(fx).toInt()
        val y = floor(fy).toInt()
        if (x !in 0 until docWidth || y !in 0 until docHeight) return null
        return x to y
    }

    companion object {
        val IDENTITY = CanvasTransform(scale = 1f, offsetX = 0f, offsetY = 0f)
    }
}
