// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntry
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Rasterises a typed word into the TEXT layer, above the pen strokes.
 *
 * Modelled on the other tools that touch pixels: it captures the region before,
 * draws, captures it after, and records one [HistoryEntry], so a word is one
 * undo step. Neither PAINT nor LINE: PAINT sits below the pen, so a stroke drawn
 * over a name would hide it, and LINE would become part of the fill's fence, so
 * colour would stop at the letters. TEXT is above both and outside the fence.
 *
 * The anchor is the text's left baseline, so the point the child tapped is where
 * the word visibly starts. The typeface is the system `sans-serif`, bold: a
 * bundled font would need a licence row before release, a system one needs none.
 */
object TextTool {

    /** The single typeface used for typing and for drawing, so they agree. */
    fun typeface(): Typeface = Typeface.create("sans-serif", Typeface.BOLD)

    private fun paint(sizePx: Float, colourArgb: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = typeface()
        textSize = sizePx
        color = colourArgb
    }

    /** Distance from the top of a line to its baseline, in pixels, for [sizePx]. */
    fun ascentPx(sizePx: Float): Float = -paint(sizePx, 0).fontMetrics.ascent

    /** Distance between the baselines of two lines, in pixels, for [sizePx]. */
    fun lineSpacingPx(sizePx: Float): Float = paint(sizePx, 0).fontSpacing

    /**
     * Draws [text] with the left baseline of its FIRST line at ([x], [y]) in
     * DOCUMENT pixels.
     *
     * Newlines start a new line, each one [lineSpacingPx] below the last and
     * sharing the same left edge — the anchor stays where the child tapped, and
     * the text grows downwards from it, which is where a person expects the
     * next line of their own handwriting to go.
     *
     * Returns the document rectangle that changed, or null when nothing was
     * drawn: an empty or blank string, or text wholly outside the drawing. A
     * line running past an edge is clipped, not wrapped — wrapping would move
     * the word away from the point that was tapped.
     */
    fun applyAt(
        drawing: Drawing,
        x: Float,
        y: Float,
        text: String,
        sizePx: Float,
        colourArgb: Int,
        history: History,
    ): Rect? {
        if (text.isBlank() || sizePx <= 0f) return null

        val p = paint(sizePx, colourArgb)
        val metrics = p.fontMetrics
        val spacing = p.fontSpacing

        // Trailing blank lines would stretch the region over empty paper, and a
        // child who holds Enter should not end up with a tall invisible box.
        val lines = text.split("\n").dropLastWhile { it.isBlank() }
        if (lines.isEmpty()) return null
        val widest = lines.maxOf { p.measureText(it) }
        val lastBaseline = y + spacing * (lines.size - 1)

        // A little padding for antialiased edges and glyph overhang.
        val pad = 2
        val region = Rect(
            floor(x).toInt() - pad,
            floor(y + metrics.ascent).toInt() - pad,
            ceil(x + widest).toInt() + pad,
            ceil(lastBaseline + metrics.descent).toInt() + pad,
        )
        if (!region.intersect(0, 0, drawing.width, drawing.height)) return null

        // Remember whether this word creates the layer: a word that turns out
        // to change nothing must not leave an empty layer behind.
        val created = !drawing.hasLayer(LayerRole.TEXT)
        val layer = drawing.textLayer()
        val before = history.captureRegion(layer, region.left, region.top, region.width(), region.height())

        val canvas = Canvas(layer.bitmap)
        canvas.save()
        canvas.clipRect(region)
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, x, y + spacing * index, p)
        }
        canvas.restore()

        val after = history.captureRegion(layer, region.left, region.top, region.width(), region.height())
        if (before.contentEquals(after)) {
            if (created) drawing.layers.remove(layer)
            return null
        }

        history.record(
            HistoryEntry(
                layer = layer,
                x = region.left,
                y = region.top,
                width = region.width(),
                height = region.height(),
                before = before,
                after = after,
            ),
        )
        return region
    }
}
