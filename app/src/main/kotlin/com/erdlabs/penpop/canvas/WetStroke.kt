// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.erdlabs.penpop.tools.BrushType
import kotlin.math.max

/**
 * The live stroke currently under the stylus/finger with dynamic pressure-sensitive
 * brush width and opacity variations.
 *
 * ## Stylus Pressure Support
 *
 * Incoming [MotionEvent] pressure data (from stylus / S-Pen / USI pens or touch) dynamically
 * modulates the rendered stroke thickness and opacity per segment, rendering smooth, organic,
 * and expressive calligraphic and sketch lines.
 */
class WetStroke {

    val stabilizer = StrokeStabilizer()

    var stabilizationLevel: Float
        get() = stabilizer.stabilizationLevel
        set(value) { stabilizer.stabilizationLevel = value }

    private val points = ArrayList<StrokePoint>(128)
    private val path = Path()
    private val visiblePath = Path()

    /**
     * Segments for every point already consumed, built once as each point
     * arrives rather than rebuilt per frame.
     *
     * Rebuilding the whole stroke inside [drawInto] costs one Path allocation
     * per point pair per frame — O(n) every frame and O(n²) of garbage over a
     * stroke — which is the stutter the quadTo append below exists to avoid.
     * Only the tail reaching the live pen tip changes between frames, so only
     * the tail is rebuilt.
     */
    private val committedSegments = ArrayList<RenderSegment>(128)

    /** Start of the tail, i.e. the last midpoint fed into [committedSegments]. */
    private var tailFromX = 0f
    private var tailFromY = 0f

    /** Pressure of the last point folded into [committedSegments]. */
    private var committedPressure = StrokePoint.DEFAULT_PRESSURE

    /** Reused by [drawInto] for the tail, so a frame allocates nothing. */
    private val scratchPath = Path()

    private val bounds = RectF()
    private val boundsRect = Rect()

    /**
     * The committed part of the stroke, frozen into small immutable bitmaps.
     *
     * Without it every frame redrew every committed segment, one `drawPath`
     * each, so a frame's cost grew with the length of the stroke: measured on
     * the Lenovo, a median 9 ms frame for a 1.5 s stroke and 14 ms for a 6 s
     * one, over the 11.1 ms a 90 Hz display allows. That is the pen tip
     * appearing to trail behind, and it got worse the longer and faster you
     * drew.
     *
     * Every [CHUNK_SEGMENTS] segments are rasterised once into a bitmap just
     * big enough for them, and never touched again, so the GPU uploads each one
     * once. A first attempt kept one screen-sized bitmap and painted into it;
     * that made short strokes slower, because a bitmap that changes has to be
     * uploaded whole every frame. A frame is now a handful of blits plus the
     * few segments not yet frozen, plus the tail.
     *
     * Off by default: unset (as in most unit tests) the stroke draws segment by
     * segment exactly as before.
     */
    var chunked: Boolean = false

    private class Chunk(val bitmap: Bitmap, val left: Int, val top: Int)

    private val chunks = ArrayList<Chunk>()

    /** Index into [committedSegments] of the first segment not yet in a chunk. */
    private var frozenUpTo = 0

    /** What changed since the last [takeDirty]: new segments, in view pixels. */
    private val dirtyAccum = Rect()
    private var dirtyAccumEmpty = true

    /**
     * Where the pen is predicted to be by the time this frame reaches the glass.
     *
     * Only ever drawn, never committed: it is not in [points] or
     * [committedSegments], so it can neither be dried into the picture nor
     * survive a wrong guess. Without it the stroke ends at the last delivered
     * sample, which is always about one display refresh of travel behind the
     * pen — the line looks like it trails, and more so the faster you move.
     */
    private var hasPrediction = false
    private var predX = 0f
    private var predY = 0f
    private var predPressure = StrokePoint.DEFAULT_PRESSURE

    /** Where the tail was when [takeDirty] last ran, so its old position is repainted. */
    private val prevTail = Rect()
    private val curTail = Rect()
    private val dirtyOut = Rect()
    private val prevWhole = Rect()

    private var lastX = 0f
    private var lastY = 0f
    private var lastPressure = StrokePoint.DEFAULT_PRESSURE

    /** Live position of the pen tip on the glass right now. */
    private var rawTipX = 0f
    private var rawTipY = 0f
    private var rawTipPressure = StrokePoint.DEFAULT_PRESSURE

    /** Where the pen went down; the fixed end of a straight line. */
    private var anchorX = 0f
    private var anchorY = 0f
    private var started = false

    /** Base stroke width in VIEW pixels. */
    var width: Float = 12f

    /** Base stroke colour, ARGB. */
    var colour: Int = 0xFF000000.toInt()

    /** Selected brush preset. */
    var brushType: BrushType = BrushType.PEN

    /** Base brush opacity, 0.01..1.0. */
    var opacity: Float = 1.0f

    /**
     * When false, width and opacity ignore reported pressure and use a fixed
     * midpoint instead — a constant-width stroke.
     *
     * Off by default in kid mode's rationale but not here: this class mirrors
     * whatever [com.erdlabs.penpop.persistence.AppPreferences.pressureEnabled]
     * says, set once per stroke from [com.erdlabs.penpop.canvas.DrawingView].
     */
    var pressureEnabled: Boolean = true

    /** When true, draws a single straight line from anchor to tip. */
    var straightLine: Boolean = false

    private val segmentPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** True when there is nothing to draw. */
    val isEmpty: Boolean get() = !started

    private fun clearChunks() {
        for (c in chunks) c.bitmap.recycle()
        chunks.clear()
        frozenUpTo = 0
    }

    /**
     * Rasterises the segments not yet frozen into one bitmap, if there are
     * enough of them and their area is sensible. A sudden long jump would make
     * an enormous bitmap; those segments simply stay as paths.
     */
    private fun freezeIfDue() {
        if (!chunked) return
        if (committedSegments.size - frozenUpTo < CHUNK_SEGMENTS) return
        val pad = pad()
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE
        var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        val rf = RectF()
        for (i in frozenUpTo until committedSegments.size) {
            committedSegments[i].path.computeBounds(rf, true)
            l = minOf(l, rf.left); t = minOf(t, rf.top)
            r = maxOf(r, rf.right); b = maxOf(b, rf.bottom)
        }
        val left = (l - pad).toInt()
        val top = (t - pad).toInt()
        val w = (r + pad).toInt() + 1 - left
        val h = (b + pad).toInt() + 1 - top
        if (w <= 0 || h <= 0 || w.toLong() * h > MAX_CHUNK_PIXELS) return
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(-left.toFloat(), -top.toFloat())
        for (i in frozenUpTo until committedSegments.size) {
            val seg = committedSegments[i]
            BrushRenderer.configurePaint(
                paint = segmentPaint,
                brushType = brushType,
                colorArgb = colour,
                strokeWidth = seg.width,
                opacity = seg.opacity,
                grain = null, // applied once to the whole chunk below
            )
            c.drawPath(seg.path, segmentPaint)
        }
        // The canvas is translated, so the shader's coordinates ride along with
        // it: the matrix is the plain document-to-view one.
        Grain.maskPaint(brushType, grainToView ?: BrushRenderer.IDENTITY)?.let {
            c.drawRect(left.toFloat(), top.toFloat(), (left + w).toFloat(), (top + h).toFloat(), it)
        }
        chunks.add(Chunk(bmp, left, top))
        frozenUpTo = committedSegments.size
    }

    /**
     * Maps DOCUMENT pixels to this stroke's view pixels, for the grain of
     * pencil and charcoal (see [Grain]). Set when the stroke starts; null means
     * the identity.
     */
    var grainToView: Matrix? = null

    /** Sets the predicted pen position, in view pixels. Draw-only; see [hasPrediction]. */
    fun predictTo(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE) {
        if (!started || straightLine) return
        hasPrediction = true
        predX = x
        predY = y
        predPressure = pressure.coerceIn(0.05f, 1f)
    }

    /** Forgets the prediction; the next [takeDirty] repaints where it was. */
    fun clearPrediction() {
        hasPrediction = false
    }

    /** Padding that covers the widest dynamic stroke plus any blur. */
    private fun pad(): Float = max(width * 2.0f, width + 16f) + 4f

    private fun addDirty(x0: Float, y0: Float, x1: Float, y1: Float) {
        val pad = pad()
        val l = (minOf(x0, x1) - pad).toInt()
        val t = (minOf(y0, y1) - pad).toInt()
        val r = (maxOf(x0, x1) + pad).toInt() + 1
        val b = (maxOf(y0, y1) + pad).toInt() + 1
        if (dirtyAccumEmpty) {
            dirtyAccum.set(l, t, r, b)
            dirtyAccumEmpty = false
        } else {
            dirtyAccum.union(l, t, r, b)
        }
    }

    /**
     * The area that must be repainted because of what changed since the last
     * call: the segments committed since then, the tail where it was, and the
     * tail where it is now. Returns a reused [Rect].
     *
     * The old code invalidated the whole stroke's bounding box on every move, so
     * a long stroke repainted the whole area under it dozens of times a second.
     */
    fun takeDirty(): Rect {
        if (straightLine) {
            val whole = bounds()
            dirtyOut.set(whole)
            if (!prevWhole.isEmpty) dirtyOut.union(prevWhole)
            prevWhole.set(whole)
            return dirtyOut
        }
        val pad = pad()
        var minX = minOf(tailFromX, rawTipX)
        var minY = minOf(tailFromY, rawTipY)
        var maxX = maxOf(tailFromX, rawTipX)
        var maxY = maxOf(tailFromY, rawTipY)
        if (hasPrediction) {
            minX = minOf(minX, predX); minY = minOf(minY, predY)
            maxX = maxOf(maxX, predX); maxY = maxOf(maxY, predY)
        }
        curTail.set(
            (minX - pad).toInt(),
            (minY - pad).toInt(),
            (maxX + pad).toInt() + 1,
            (maxY + pad).toInt() + 1,
        )
        dirtyOut.set(curTail)
        if (!prevTail.isEmpty) dirtyOut.union(prevTail)
        if (!dirtyAccumEmpty) dirtyOut.union(dirtyAccum)
        prevTail.set(curTail)
        dirtyAccumEmpty = true
        return dirtyOut
    }

    /**
     * Begins a stroke at a point in VIEW coordinates with pressure.
     */
    fun start(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE) {
        points.clear()
        stabilizer.reset()
        clearChunks()
        hasPrediction = false
        dirtyAccumEmpty = true
        prevTail.setEmpty()
        prevWhole.setEmpty()
        val p = pressure.coerceIn(0.05f, 1f)
        rawTipX = x
        rawTipY = y
        rawTipPressure = p

        val initialPoint = stabilizer.start(x, y, p)
        points.add(initialPoint)

        path.rewind()
        path.moveTo(initialPoint.x, initialPoint.y)
        path.lineTo(initialPoint.x, initialPoint.y)

        anchorX = initialPoint.x
        anchorY = initialPoint.y
        lastX = initialPoint.x
        lastY = initialPoint.y
        lastPressure = initialPoint.pressure
        committedSegments.clear()
        tailFromX = initialPoint.x
        tailFromY = initialPoint.y
        committedPressure = initialPoint.pressure
        started = true
    }

    /**
     * The pressure actually fed to [PressureDynamics]: the real sample when
     * [pressureEnabled] is on, otherwise a fixed midpoint so width and opacity
     * stop tracking pen pressure entirely.
     */
    private fun effectivePressure(pressure: Float): Float =
        if (pressureEnabled) pressure else StrokePoint.DEFAULT_PRESSURE

    /**
     * Turns the newest point into a committed segment, advancing the tail
     * anchor to the midpoint the curve actually reaches.
     */
    private fun commitSegment(curr: StrokePoint) {
        val prevX = tailFromX
        val prevY = tailFromY
        val midX = (curr.x + prevX) / 2f
        val midY = (curr.y + prevY) / 2f
        val avgPressure = effectivePressure((committedPressure + curr.pressure) / 2f)

        val segPath = Path().apply {
            moveTo(prevX, prevY)
            quadTo(prevX, prevY, midX, midY)
        }
        val segment = RenderSegment(
            segPath,
            PressureDynamics.computeDynamicWidth(width, avgPressure, brushType),
            PressureDynamics.computeDynamicOpacity(opacity, avgPressure, brushType),
        )
        committedSegments.add(segment)
        freezeIfDue()
        addDirty(prevX, prevY, midX, midY)
        tailFromX = midX
        tailFromY = midY
        committedPressure = curr.pressure
    }

    /**
     * Extends the stroke to a point in VIEW coordinates with pressure and stabilization.
     */
    fun moveTo(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE) {
        if (!started) {
            start(x, y, pressure)
            return
        }
        val p = pressure.coerceIn(0.05f, 1f)
        rawTipX = x
        rawTipY = y
        rawTipPressure = p

        if (straightLine) {
            points.add(StrokePoint(x, y, p))
            lastX = x
            lastY = y
            lastPressure = p
            return
        }

        val smoothed = stabilizer.sample(x, y, p)
        points.add(smoothed)
        commitSegment(smoothed)

        path.quadTo(lastX, lastY, (smoothed.x + lastX) / 2f, (smoothed.y + lastY) / 2f)
        lastX = smoothed.x
        lastY = smoothed.y
        lastPressure = smoothed.pressure
    }

    /**
     * Completes the stroke on lift, catching up to the final physical contact point cleanly.
     */
    fun finish(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE) {
        if (!started) return
        hasPrediction = false
        val p = pressure.coerceIn(0.05f, 1f)
        rawTipX = x
        rawTipY = y
        rawTipPressure = p

        if (straightLine) {
            points.add(StrokePoint(x, y, p))
            lastX = x
            lastY = y
            lastPressure = p
            return
        }
        val catchup = stabilizer.finish(x, y, p)
        for (pt in catchup) {
            points.add(pt)
            commitSegment(pt)
            path.quadTo(lastX, lastY, (pt.x + lastX) / 2f, (pt.y + lastY) / 2f)
            lastX = pt.x
            lastY = pt.y
            lastPressure = pt.pressure
        }
    }

    /**
     * Builds and returns render segments with computed dynamic widths and opacities
     * for both live wet drawing and dried rasterisation.
     */
    fun buildRenderSegments(): List<RenderSegment> {
        if (!started || points.isEmpty()) return emptyList()

        if (straightLine) {
            val segPath = Path().apply {
                moveTo(anchorX, anchorY)
                lineTo(lastX, lastY)
            }
            val p = effectivePressure(lastPressure)
            val dynamicWidth = PressureDynamics.computeDynamicWidth(width, p, brushType)
            val dynamicOpacity = PressureDynamics.computeDynamicOpacity(opacity, p, brushType)
            return listOf(RenderSegment(segPath, dynamicWidth, dynamicOpacity))
        }

        if (points.size == 1) {
            val p0 = points[0]
            val dotPath = Path().apply {
                moveTo(p0.x, p0.y)
                lineTo(p0.x, p0.y)
            }
            val p = effectivePressure(p0.pressure)
            val dynamicWidth = PressureDynamics.computeDynamicWidth(width, p, brushType)
            val dynamicOpacity = PressureDynamics.computeDynamicOpacity(opacity, p, brushType)
            return listOf(RenderSegment(dotPath, dynamicWidth, dynamicOpacity, isDot = true, dotX = p0.x, dotY = p0.y))
        }

        // The body was already built point by point in commitSegment; only the
        // tail to the live pen tip is new. Copy so the caller — StrokeDrier
        // rasterises this off the UI thread — never sees the list mutate.
        val segments = ArrayList<RenderSegment>(committedSegments.size + 1)
        segments.addAll(committedSegments)

        val tailPath = Path().apply {
            moveTo(tailFromX, tailFromY)
            lineTo(rawTipX, rawTipY)
        }
        val tailPressure = effectivePressure(rawTipPressure)
        segments.add(
            RenderSegment(
                tailPath,
                PressureDynamics.computeDynamicWidth(width, tailPressure, brushType),
                PressureDynamics.computeDynamicOpacity(opacity, tailPressure, brushType),
            )
        )

        return segments
    }

    /**
     * Draws the stroke into the canvas using dynamic pressure segments.
     */
    fun drawInto(canvas: Canvas) {
        if (!started) return

        // Deliberately does not call buildRenderSegments(): this runs every
        // frame, and rebuilding the stroke there allocated a Path per point
        // pair per frame. The committed segments are already built, and the
        // tail reuses one scratch Path.
        if (straightLine) {
            scratchPath.rewind()
            scratchPath.moveTo(anchorX, anchorY)
            scratchPath.lineTo(lastX, lastY)
            drawSegment(canvas, scratchPath, lastPressure)
            return
        }

        for (c in chunks) canvas.drawBitmap(c.bitmap, c.left.toFloat(), c.top.toFloat(), null)
        for (i in frozenUpTo until committedSegments.size) {
            val seg = committedSegments[i]
            BrushRenderer.configurePaint(
                paint = segmentPaint,
                brushType = brushType,
                colorArgb = colour,
                strokeWidth = seg.width,
                opacity = seg.opacity,
                grain = if (Grain.liveTail) grainToView ?: BrushRenderer.IDENTITY else null,
            )
            canvas.drawPath(seg.path, segmentPaint)
        }

        scratchPath.rewind()
        if (committedSegments.isEmpty() && points.size == 1) {
            // A tap that has not moved yet: a dot, not a line.
            val p0 = points[0]
            scratchPath.moveTo(p0.x, p0.y)
            scratchPath.lineTo(p0.x, p0.y)
            drawSegment(canvas, scratchPath, p0.pressure)
            return
        }
        scratchPath.moveTo(tailFromX, tailFromY)
        scratchPath.lineTo(rawTipX, rawTipY)
        drawSegment(canvas, scratchPath, rawTipPressure)

        if (hasPrediction) {
            scratchPath.rewind()
            scratchPath.moveTo(rawTipX, rawTipY)
            scratchPath.lineTo(predX, predY)
            drawSegment(canvas, scratchPath, predPressure)
        }
    }

    /** Paints one path with the dynamics for [pressure]. */
    private fun drawSegment(canvas: Canvas, target: Path, pressure: Float) {
        val p = effectivePressure(pressure)
        BrushRenderer.configurePaint(
            paint = segmentPaint,
            brushType = brushType,
            colorArgb = colour,
            strokeWidth = PressureDynamics.computeDynamicWidth(width, p, brushType),
            opacity = PressureDynamics.computeDynamicOpacity(opacity, p, brushType),
            grain = if (Grain.liveTail) grainToView ?: BrushRenderer.IDENTITY else null,
        )
        canvas.drawPath(target, segmentPaint)
    }

    /**
     * The area the stroke covers, padded by the maximum dynamic stroke width.
     */
    fun bounds(): Rect {
        buildVisiblePath()
        visiblePath.computeBounds(bounds, true)
        val maxDynamicWidth = max(width * 2.0f, width + 16f)
        val pad = maxDynamicWidth + 4f
        boundsRect.set(
            (bounds.left - pad).toInt(),
            (bounds.top - pad).toInt(),
            (bounds.right + pad).toInt() + 1,
            (bounds.bottom + pad).toInt() + 1,
        )
        return boundsRect
    }

    /**
     * The full path for geometric bounds and fallback drying.
     */
    fun pathForDrying(): Path {
        buildVisiblePath()
        return visiblePath
    }

    /**
     * Snapshot of the stroke points with pressure data for raster drying.
     */
    fun pointsSnapshot(): List<StrokePoint> = ArrayList(points)

    private fun buildVisiblePath() {
        if (straightLine) {
            visiblePath.rewind()
            visiblePath.moveTo(anchorX, anchorY)
            visiblePath.lineTo(rawTipX, rawTipY)
            return
        }
        visiblePath.set(path)
        visiblePath.lineTo(rawTipX, rawTipY)
    }

    fun reset() {
        clearChunks()
        hasPrediction = false
        points.clear()
        path.rewind()
        visiblePath.rewind()
        started = false
    }

    private companion object {
        /** Segments per frozen chunk: about 90 ms of pen travel at 268 Hz. */
        const val CHUNK_SEGMENTS = 24

        /** A chunk larger than this stays as paths rather than becoming a bitmap. */
        const val MAX_CHUNK_PIXELS = 2_000_000L
    }
}
