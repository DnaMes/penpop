// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.RegionIterator
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.history.LogEdit
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.history.CompoundEdit
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntry
import com.erdlabs.penpop.document.history.UndoableEdit

/**
 * Removes pixels from every layer.
 *
 * Unlike Fossify — which paints in the background colour and therefore cannot
 * erase over imported artwork — this clears to transparent, so the layers
 * beneath show through correctly.
 *
 * Issue #5: the first attempt drew an ink stroke whose colour was 0x00000000.
 * Source-over compositing of a fully transparent source leaves the destination
 * exactly as it was, so that eraser removed nothing at all. Erasing has to
 * write alpha 0 into the layer directly; it can never be expressed as a colour
 * to paint with.
 */
class EraserTool(
    var size: Float = 24f,
) : Tool {
    override val kind = ToolKind.ERASER

    private val bounds = RectF()
    private val strokeOutline = Path()
    private val coverage = Region()
    private val clip = Region()

    /** A stroke-styled Paint whose only job is to widen the centreline. */
    private val widthPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    /**
     * Clears [path] — a bare centreline in DOCUMENT coordinates, given width by
     * [size] — from every layer, and records the whole gesture as one undo step.
     *
     * Both layers on purpose: the eraser is a real rubber and takes away
     * whatever is under it, outline and colouring alike. An eraser that slides
     * uselessly over a filled area reads as broken to a six-year-old.
     */
    fun erase(
        drawing: Drawing,
        path: Path,
        history: History,
        /**
         * The stroke log and the entry describing this pass. The entry is added
         * only if the LINE layer actually lost pixels: an eraser that took away
         * colour alone changed nothing the log describes, and recording it would
         * be noise that a replay then has to reproduce.
         */
        log: StrokeLog? = null,
        logEntry: StrokeEntry? = null,
    ): Rect? {
        val region = touchedRegion(drawing, path) ?: return null
        val mask = coverageMask(path, region) ?: return null
        val coveredRects = coveredRows(region, mask)

        val parts = ArrayList<UndoableEdit>()
        var touchedLine = false
        // Hidden layers are skipped: rubbing out ink the child cannot see is a surprise.
        for (layer in drawing.layers.filter { it.isEditable && it.visible }) {
            val layerParts = eraseFromLayer(layer, coveredRects, history)
            if (layerParts.isNotEmpty() && layer.role == LayerRole.LINE) touchedLine = true
            parts += layerParts
        }
        if (parts.isEmpty()) return null

        if (touchedLine && log != null && logEntry != null) {
            log.add(logEntry)
            parts += LogEdit(log, logEntry)
        }

        // One gesture, one entry — otherwise the child presses undo and only
        // the top layer's erasure comes back.
        history.record(if (parts.size == 1) parts.single() else CompoundEdit(parts))

        // The caller repaints exactly this rectangle. Returning it rather than
        // letting the view invalidate() wholesale keeps a small erasure from
        // re-uploading both full-size layer bitmaps; see DrawingView.onDraw.
        return region
    }

    /**
     * The rectangle the stroke can possibly touch, clamped to the document.
     *
     * Snapshotting whole layers instead would cost 32 MB per stroke at the
     * target resolution and breach the memory ceiling within a few erasures —
     * the same reason [BucketTool] narrows its entry to the dirty rectangle.
     */
    private fun touchedRegion(drawing: Drawing, path: Path): Rect? {
        path.computeBounds(bounds, true)
        // Half the stroke width, plus a pixel for the round cap's outermost
        // sample, which the centreline bounds do not include.
        val pad = size / 2f + FRINGE + 1f
        val rect = Rect(
            (bounds.left - pad).toInt().coerceAtLeast(0),
            (bounds.top - pad).toInt().coerceAtLeast(0),
            ((bounds.right + pad).toInt() + 1).coerceAtMost(drawing.width),
            ((bounds.bottom + pad).toInt() + 1).coerceAtMost(drawing.height),
        )
        if (rect.width() <= 0 || rect.height() <= 0) return null
        return rect
    }

    /**
     * Which pixels of [region] the eraser covers, as a row-major flag array.
     *
     * Rasterised through [Region], not by stroking a Paint onto a Canvas with
     * `PorterDuff.Mode.CLEAR`. The Canvas route is the obvious one and it is a
     * trap here, for the same reason
     * [com.erdlabs.penpop.persistence.DrawingStore] composites its thumbnail in
     * pixel arithmetic: what a Canvas does to a Bitmap depends on the rendering
     * backend, so an erasure written that way is verified nowhere and has to be
     * trusted on the device. Deciding coverage ourselves and writing alpha 0 is
     * unambiguous and testable.
     *
     * Coverage is binary — a pixel is erased or it is not. A feathered edge
     * would leave half-transparent pixels behind, and rubbing the same spot
     * twice would then thin them repeatedly instead of clearing them once.
     */
    private fun coverageMask(path: Path, region: Rect): BooleanArray? {
        widthPaint.strokeWidth = size + 2f * FRINGE
        strokeOutline.rewind()
        // getFillPath turns the centreline into the OUTLINE of the stroked
        // shape. Region fills an outline; the bare centreline encloses no area
        // and would rasterise to nothing at all.
        val outline = if (widthPaint.getFillPath(path, strokeOutline)) strokeOutline else path

        clip.set(region)
        if (!coverage.setPath(outline, clip)) return null

        val mask = BooleanArray(region.width() * region.height())
        var any = false

        // Ask the Region for its rectangles rather than interrogating it pixel
        // by pixel.
        //
        // The obvious loop calls Region.contains() once per pixel of the
        // touched rectangle. That is one JNI crossing per pixel, and it does
        // not scale with the screen: a single diagonal stroke on the 2410x1600
        // Lenovo document produces a 1018x718 region — 730924 calls — and the
        // erase measured **959 ms**, so the stroke visibly lingered after the
        // pen lifted. A Region already stores its area as a span list, and
        // RegionIterator hands those spans over directly, so the work becomes
        // proportional to the stroke's complexity instead of its bounding area.
        // Measured on the same stroke and the same 1018x718 region: 959 ms -> 2 ms.
        val iterator = RegionIterator(coverage)
        val span = Rect()
        while (iterator.next(span)) {
            // Clamp: the iterator reports document coordinates, and a span may
            // legitimately touch the region edge.
            val left = span.left.coerceAtLeast(region.left)
            val top = span.top.coerceAtLeast(region.top)
            val right = span.right.coerceAtMost(region.right)
            val bottom = span.bottom.coerceAtMost(region.bottom)
            if (left >= right || top >= bottom) continue

            for (y in top until bottom) {
                val row = (y - region.top) * region.width()
                java.util.Arrays.fill(
                    mask,
                    row + (left - region.left),
                    row + (right - region.left),
                    true,
                )
            }
            any = true
        }
        return if (any) mask else null
    }

    /**
     * Splits the coverage mask into one-pixel-high horizontal runs.
     *
     * A diagonal stroke can have an almost document-sized bounding rectangle,
     * but each row only contains a short run. Keeping those runs as separate
     * history regions avoids retaining the empty corners of that rectangle.
     * [CompoundEdit] still makes the complete gesture one undo step.
     */
    private fun coveredRows(region: Rect, mask: BooleanArray): List<Rect> {
        val rects = ArrayList<Rect>()
        val width = region.width()
        for (y in 0 until region.height()) {
            val row = y * width
            var x = 0
            while (x < width) {
                while (x < width && !mask[row + x]) x++
                if (x == width) break
                val left = x
                while (x < width && mask[row + x]) x++
                rects += Rect(
                    region.left + left,
                    region.top + y,
                    region.left + x,
                    region.top + y + 1,
                )
            }
        }
        return rects
    }

    /**
     * Clears covered runs from one layer, skipping runs with no pixels to remove.
     * An eraser dragged over empty paper must not fill the undo stack with no-ops.
     */
    private fun eraseFromLayer(
        layer: Layer,
        regions: List<Rect>,
        history: History,
    ): List<UndoableEdit> {
        val parts = ArrayList<UndoableEdit>()
        for (region in regions) {
            val width = region.width()
            val height = region.height()
            val before = history.captureRegion(layer, region.left, region.top, width, height)
            if (before.all { it == 0 }) continue

            val after = IntArray(before.size)
            layer.bitmap.setPixels(after, 0, width, region.left, region.top, width, height)
            parts += HistoryEntry(
                layer = layer,
                x = region.left,
                y = region.top,
                width = width,
                height = height,
                before = before,
                after = after,
            )
        }
        return parts
    }

    companion object {
        /**
         * How far past its geometric outline a stroke's antialiased fringe reaches,
         * in document pixels.
         *
         * androidx.ink draws strokes ANTIALIASED, so the outermost pixel ring of a
         * stroke is only partially opaque and sits just outside the path the stroke
         * was built from. [android.graphics.Region] rasterises WITHOUT antialiasing:
         * a pixel is inside the region or it is not. A rubber sized to exactly the
         * stroke width therefore clears the opaque core and leaves that fringe
         * behind, as two thin parallel ghost lines along the erased stroke.
         *
         * That is what "the eraser still does not work" actually looked like on the
         * tablet: the stroke visibly thinned but never disappeared. Widening the
         * rubber by this much on each side takes the fringe with it.
         *
         * 2 px because the fringe is at most one pixel of partial coverage plus one
         * pixel of rounding slack. Larger would make the eraser bite into
         * neighbouring artwork, which is its own bug.
         */
        internal const val FRINGE = 2f
    }
}
