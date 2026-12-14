// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.graphics.Rect
import com.erdlabs.penpop.canvas.CanvasTransform
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntries
import com.erdlabs.penpop.fill.BucketFill
import com.erdlabs.penpop.fill.FillResult

/**
 * Flood fill triggered by a tap.
 *
 * Converts screen coordinates to document pixels through [CanvasTransform]
 * before touching any pixel — the step Fossify omits, which is why their fill
 * hits the wrong pixel under zoom or pan.
 */
class BucketTool(private val fill: BucketFill) : Tool {

    override val kind = ToolKind.BUCKET

    suspend fun applyAt(
        drawing: Drawing,
        transform: CanvasTransform,
        screenX: Float,
        screenY: Float,
        colorArgb: Int,
        history: History,
    ): FillResult {
        val target = transform.screenToDocumentPixel(
            screenX, screenY, drawing.width, drawing.height,
        ) ?: return FillResult.OutOfBounds

        val (docX, docY) = target
        val paintLayer = drawing.layerOf(LayerRole.PAINT)

        // A fill's extent is unknown until it has run, so capture the whole
        // layer first, then narrow the history entry to the rectangle that
        // actually changed. Snapshotting the full layer permanently would cost
        // 32 MB per fill at the target resolution and breach the memory ceiling
        // after three fills.
        val before = history.captureRegion(paintLayer, 0, 0, drawing.width, drawing.height)

        val result = fill.fill(drawing, docX, docY, colorArgb)
        if (result is FillResult.NeedsConfirmation) {
            // Keep the pre-fill snapshot until the user confirms. DrawingView
            // blocks competing document operations while this confirmation is
            // visible, so this closure still applies to the state it captured.
            return result.copy(
                apply = {
                    result.apply()
                    val after = history.captureRegion(
                        paintLayer, 0, 0, drawing.width, drawing.height,
                    )
                    val dirty = dirtyRect(before, after, drawing.width, drawing.height)
                    if (dirty != null) {
                        history.record(
                            HistoryEntries.create(
                                layer = paintLayer,
                                x = dirty.left,
                                y = dirty.top,
                                width = dirty.width(),
                                height = dirty.height(),
                                before = crop(before, drawing.width, dirty),
                                after = crop(after, drawing.width, dirty),
                            ),
                        )
                    }
                },
            )
        }
        if (result !is FillResult.Filled) return result

        val after = history.captureRegion(paintLayer, 0, 0, drawing.width, drawing.height)
        val dirty = dirtyRect(before, after, drawing.width, drawing.height) ?: return result

        history.record(
            HistoryEntries.create(
                layer = paintLayer,
                x = dirty.left,
                y = dirty.top,
                width = dirty.width(),
                height = dirty.height(),
                before = crop(before, drawing.width, dirty),
                after = crop(after, drawing.width, dirty),
            )
        )
        return result
    }

    /** Bounding rectangle of the differing pixels, or null when nothing changed. */
    private fun dirtyRect(before: IntArray, after: IntArray, width: Int, height: Int): Rect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (before[row + x] != after[row + x]) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < 0) return null
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    /** Extracts [rect] from a full-layer buffer. */
    private fun crop(source: IntArray, sourceWidth: Int, rect: Rect): IntArray {
        val out = IntArray(rect.width() * rect.height())
        for (y in 0 until rect.height()) {
            System.arraycopy(
                source,
                (rect.top + y) * sourceWidth + rect.left,
                out,
                y * rect.width(),
                rect.width(),
            )
        }
        return out
    }
}
