// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Path
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.EraserTool
import com.erdlabs.penpop.tools.Recolour

/**
 * Turning what was just drawn into log entries, and turning a log back into
 * pixels.
 *
 * Recording and replay are one file on purpose. The promise of the log is that
 * replaying it into an empty layer reproduces the bitmap, and that promise
 * lives in the seam between the two halves: each half is only correct relative
 * to the other. Kept apart they drift; kept together, one diff shows both.
 *
 * Replay does not draw anything itself. Strokes go through [WetStroke] into
 * [StrokeDrier], shapes through [ShapeGeometry] into [StrokeDrier], erases
 * through [EraserTool], swaps through [Recolour] — the code that drew them live.
 * A renderer of its own is the failure this design exists to avoid.
 */
object StrokeRecording {

    /**
     * A freehand stroke as it will be replayed: the points [WetStroke] actually
     * used, after stabilisation, mapped into DOCUMENT pixels.
     *
     * After stabilisation is the point. Replay feeds them back through a
     * [WetStroke] with stabilisation off, so they are not smoothed twice, and
     * the last one is the raw pen-up position with its raw pressure — which is
     * exactly what [WetStroke] uses for the closing segment.
     *
     * With pressure switched off in the settings the live stroke ignores
     * pressure, so it is recorded as the neutral value rather than as numbers
     * that were never used: the stored geometry says what was drawn.
     */
    fun freehand(
        points: List<StrokePoint>,
        transform: Matrix,
        colour: Int,
        viewWidth: Float,
        opacity: Float,
        brush: BrushType,
        pressureEnabled: Boolean,
    ): StrokeEntry {
        val xy = FloatArray(points.size * 2)
        points.forEachIndexed { i, p ->
            xy[i * 2] = p.x
            xy[i * 2 + 1] = p.y
        }
        transform.mapPoints(xy)
        val flat = FloatArray(points.size * 3)
        points.forEachIndexed { i, p ->
            flat[i * 3] = xy[i * 2]
            flat[i * 3 + 1] = xy[i * 2 + 1]
            flat[i * 3 + 2] = if (pressureEnabled) p.pressure else StrokePoint.DEFAULT_PRESSURE
        }
        return StrokeEntry(
            kind = StrokeEntryKind.STROKE,
            tool = brush.name,
            colour = colour,
            width = viewWidth * transform.mapRadius(1f),
            opacity = opacity,
            points = flat,
        )
    }

    /** A line, rectangle or circle, with snapping already resolved. */
    fun shape(
        shape: ResolvedShape,
        transform: Matrix,
        colour: Int,
        viewWidth: Float,
        opacity: Float,
        brush: BrushType,
    ): StrokeEntry {
        val xy = floatArrayOf(shape.x0, shape.y0, shape.x1, shape.y1)
        transform.mapPoints(xy)
        return StrokeEntry(
            kind = StrokeEntryKind.SHAPE,
            tool = shape.type.name,
            colour = colour,
            width = viewWidth * transform.mapRadius(1f),
            opacity = opacity,
            points = floatArrayOf(xy[0], xy[1], 1f, xy[2], xy[3], 1f),
            brush = brush.name,
        )
    }

    /** An eraser pass, already in DOCUMENT coordinates. */
    fun erase(points: FloatArray, sizePx: Float): StrokeEntry = StrokeEntry(
        kind = StrokeEntryKind.ERASE,
        tool = "ERASER",
        colour = 0,
        width = sizePx,
        opacity = 1f,
        points = points,
    )

    /**
     * Draws [log] into [target], which must be an empty LINE layer of [width] x
     * [height], and returns it.
     *
     * Runs against a private scratch history: replay is a reconstruction, not an
     * edit, and must not leave anything on the user's undo stack.
     *
     * [transform] maps document pixels onto [target]'s pixels. The default is the
     * identity, which is the bit-exact replay the log's promise is stated in.
     * Anything else draws the same strokes at another scale, widths included —
     * that is how the sharp-zoom render (#23) gets line work at screen
     * resolution — and cannot include a `RECOLOUR` entry, which is a flood fill
     * over document pixels and has no meaning at another scale.
     */
    fun replayInto(
        target: Layer,
        log: StrokeLog,
        transform: Matrix = Matrix(),
        /** Polled between entries; true abandons the replay with a [java.util.concurrent.CancellationException]. */
        cancelled: () -> Boolean = { false },
    ): Layer {
        require(target.role == LayerRole.LINE) { "replay targets the LINE layer, not ${target.role}" }
        val scratch = History(maxEntries = 1, maxBytes = 1L)
        val drier = StrokeDrier()
        val identity = Matrix()
        val scale = transform.mapRadius(1f)

        for (entry in log.entries) {
            if (cancelled()) throw java.util.concurrent.CancellationException("replay abandoned")
            when (entry.kind) {
                StrokeEntryKind.STROKE -> replayStroke(entry, target, drier, identity, scratch, transform, scale)
                StrokeEntryKind.SHAPE -> replayShape(entry, target, drier, identity, scratch, transform, scale)
                StrokeEntryKind.ERASE -> replayErase(entry, target, transform, scale)
                StrokeEntryKind.RECOLOUR -> {
                    require(transform.isIdentity) { "a RECOLOUR entry cannot be replayed at another scale" }
                    replayRecolour(entry, target)
                }
            }
        }
        return target
    }

    /** [flat] is x, y, pressure triples; returns a copy with x and y mapped. */
    private fun mapped(flat: FloatArray, count: Int, transform: Matrix): FloatArray {
        if (transform.isIdentity) return flat
        val out = flat.copyOf(count * 3)
        val xy = FloatArray(count * 2)
        for (i in 0 until count) { xy[i * 2] = out[i * 3]; xy[i * 2 + 1] = out[i * 3 + 1] }
        transform.mapPoints(xy)
        for (i in 0 until count) { out[i * 3] = xy[i * 2]; out[i * 3 + 1] = xy[i * 2 + 1] }
        return out
    }

    /**
     * The pixels [log] describes, for a document of [width] x [height].
     *
     * Allocates and recycles its own bitmap: callers want numbers, not a layer
     * to look after.
     */
    fun replayToPixels(log: StrokeLog, width: Int, height: Int): IntArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val layer = Layer(bitmap, LayerRole.LINE, "replay")
            replayInto(layer, log)
            return IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun replayStroke(
        e: StrokeEntry,
        layer: Layer,
        drier: StrokeDrier,
        identity: Matrix,
        scratch: History,
        transform: Matrix,
        scale: Float,
    ) {
        if (e.pointCount == 0) return
        val brush = BrushType.valueOf(e.tool)
        val width = e.width * scale
        val wet = WetStroke().apply {
            // Off: the recorded points are already the stabiliser's output.
            stabilizationLevel = 0f
            this.width = width
            colour = e.colour
            brushType = brush
            opacity = e.opacity
            pressureEnabled = true
        }
        val p = mapped(e.points, e.pointCount, transform)
        wet.start(p[0], p[1], p[2])
        for (i in 1 until e.pointCount - 1) wet.moveTo(p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
        if (e.pointCount >= 2) {
            val last = (e.pointCount - 1) * 3
            wet.finish(p[last], p[last + 1], p[last + 2])
        }
        drier.dryPath(
            viewPath = Path(wet.pathForDrying()),
            layer = layer,
            transform = identity,
            colour = e.colour,
            width = width,
            history = scratch,
            brushType = brush,
            opacity = e.opacity,
            segments = wet.buildRenderSegments(),
            grain = transform,
        )
    }

    private fun replayShape(
        e: StrokeEntry,
        layer: Layer,
        drier: StrokeDrier,
        identity: Matrix,
        scratch: History,
        transform: Matrix,
        scale: Float,
    ) {
        if (e.pointCount < 2) return
        val path = Path()
        val p = mapped(e.points, 2, transform)
        ShapeGeometry.addTo(
            path,
            ShapeType.valueOf(e.tool),
            p[0], p[1], p[3], p[4],
        )
        drier.dryPath(
            viewPath = path,
            layer = layer,
            transform = identity,
            colour = e.colour,
            width = e.width * scale,
            history = scratch,
            brushType = BrushType.valueOf(e.brush),
            opacity = e.opacity,
            grain = transform,
        )
    }

    private fun replayErase(e: StrokeEntry, layer: Layer, transform: Matrix, scale: Float) {
        if (e.pointCount == 0) return
        val p = mapped(e.points, e.pointCount, transform)
        val path = Path()
        path.moveTo(p[0], p[1])
        for (i in 1 until e.pointCount) path.lineTo(p[i * 3], p[i * 3 + 1])
        // A one-layer drawing: the eraser takes from every editable layer it is
        // given, and only LINE is being reconstructed.
        val only = Drawing(layer.width, layer.height, mutableListOf(layer))
        EraserTool(size = e.width * scale).erase(only, path, History(maxEntries = 1, maxBytes = 1L))
    }

    private fun replayRecolour(e: StrokeEntry, layer: Layer) {
        if (e.pointCount == 0) return
        val w = layer.width
        val h = layer.height
        val pixels = IntArray(w * h)
        layer.bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        Recolour.replaceRegion(pixels, w, h, e.points[0].toInt(), e.points[1].toInt(), e.colour)
        layer.bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}

/**
 * A growable list of points, stored flat as x, y, 1 — the layout
 * [com.erdlabs.penpop.document.StrokeEntry] uses, so nothing is converted on the
 * way into the log. Pressure is a constant 1: the eraser has none.
 */
class PointBuffer {
    private var data = FloatArray(192)
    private var size = 0

    fun add(x: Float, y: Float) {
        if (size + 3 > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x
        data[size++] = y
        data[size++] = 1f
    }

    fun clear() {
        size = 0
    }

    fun toArray(): FloatArray = data.copyOf(size)
}
