// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.CompoundEdit
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntry
import com.erdlabs.penpop.document.history.LogEdit
import com.erdlabs.penpop.document.history.UndoableEdit
import com.erdlabs.penpop.tools.BrushType
import kotlin.math.max

/**
 * Composites a finished ("dry") stroke into a layer bitmap with dynamic pressure-sensitive
 * width and opacity and records the undo step for it.
 *
 * The stroke arrives as an [android.graphics.Path] and/or sampled [StrokePoint]s in VIEW coordinates,
 * collected by [WetStroke], and is converted to document space exactly once here.
 */
class StrokeDrier {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val documentPath = Path()
    private val bounds = RectF()

    /**
     * Draws [viewPath] or [segments] into [layer] and records one undo step.
     */
    fun dryPath(
        viewPath: Path,
        layer: Layer,
        transform: Matrix,
        colour: Int,
        width: Float,
        history: History,
        brushType: BrushType = BrushType.PEN,
        opacity: Float = 1.0f,
        segments: List<RenderSegment>? = null,
        /**
         * When both are given, [logEntry] is added to [log] if — and only if —
         * the stroke actually changed pixels, and travels in the same undo step
         * as those pixels. A stroke that touched nothing leaves no entry, so the
         * log never holds something the bitmap does not.
         */
        log: StrokeLog? = null,
        logEntry: StrokeEntry? = null,
        /**
         * Maps DOCUMENT pixels onto the layer being drawn, for the grain of
         * pencil and charcoal. The identity for a document-resolution layer; a
         * scaled replay (sharp zoom) passes its own transform.
         */
        grain: Matrix = BrushRenderer.IDENTITY,
    ): Rect? {
        val scale = transform.mapRadius(1f)
        val documentWidth = width * scale

        documentPath.set(viewPath)
        documentPath.transform(transform)

        documentPath.computeBounds(bounds, true)
        val maxDocWidth = max(documentWidth * 2.0f, documentWidth + 16f * scale)
        val pad = maxDocWidth + 4f
        val probe = Rect(
            (bounds.left - pad).toInt().coerceAtLeast(0),
            (bounds.top - pad).toInt().coerceAtLeast(0),
            ((bounds.right + pad).toInt() + 1).coerceAtMost(layer.width),
            ((bounds.bottom + pad).toInt() + 1).coerceAtMost(layer.height),
        )
        if (probe.width() <= 0 || probe.height() <= 0) return null

        val w = probe.width()
        val h = probe.height()
        val before = history.captureRegion(layer, probe.left, probe.top, w, h)

        val canvas = Canvas(layer.bitmap)

        // Pencil and charcoal: the stroke is drawn as a group first, so its
        // overlapping segments pile up as they like, and the grain mask is
        // multiplied in once over the result (see Grain.maskPaint).
        val grainy = Grain.has(brushType)
        if (grainy) canvas.saveLayer(RectF(probe), null)

        if (segments != null && segments.isNotEmpty()) {
            val transformedSegPath = Path()
            for (seg in segments) {
                transformedSegPath.set(seg.path)
                transformedSegPath.transform(transform)
                val docSegWidth = seg.width * scale
                BrushRenderer.configurePaint(paint, brushType, colour, docSegWidth, seg.opacity, null)
                canvas.drawPath(transformedSegPath, paint)
            }
        } else {
            BrushRenderer.configurePaint(paint, brushType, colour, documentWidth, opacity, null)
            canvas.drawPath(documentPath, paint)
        }

        if (grainy) {
            Grain.maskPaint(brushType, grain)?.let { canvas.drawRect(RectF(probe), it) }
            canvas.restore()
        }

        val after = history.captureRegion(layer, probe.left, probe.top, w, h)

        // Keep only the runs that actually changed, one per row.
        val parts = ArrayList<UndoableEdit>()
        for (y in 0 until h) {
            val row = y * w
            var x = 0
            while (x < w) {
                while (x < w && before[row + x] == after[row + x]) x++
                if (x == w) break
                val runStart = x
                while (x < w && before[row + x] != after[row + x]) x++
                parts += HistoryEntry(
                    layer = layer,
                    x = probe.left + runStart,
                    y = probe.top + y,
                    width = x - runStart,
                    height = 1,
                    before = before.copyOfRange(row + runStart, row + x),
                    after = after.copyOfRange(row + runStart, row + x),
                )
            }
        }
        if (parts.isEmpty()) return null

        if (log != null && logEntry != null) {
            log.add(logEntry)
            parts += LogEdit(log, logEntry)
        }

        history.record(if (parts.size == 1) parts.single() else CompoundEdit(parts))
        return probe
    }
}
