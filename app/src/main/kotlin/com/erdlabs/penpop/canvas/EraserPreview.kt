// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF

/**
 * The rubber's track, shown live while the pen is down.
 *
 * ## Why this exists
 *
 * The eraser used to collect its path and apply the whole erasure on lift, so
 * during the gesture the screen did not change at all. Measured on the Lenovo
 * with `dumpsys gfxinfo`, same swipe for both tools:
 *
 * | tool | frames rendered |
 * | --- | --- |
 * | brush | 364 |
 * | eraser | **2** |
 *
 * That is why the eraser still read as "extrem laggy" after its coverage
 * computation had already dropped from 959 ms to 2 ms: the cost was never the
 * problem, the absence of feedback was. Rubbing something out and seeing
 * nothing happen is indistinguishable from a broken tool, especially for a
 * six-year-old.
 *
 * ## How it draws
 *
 * In the paper colour, not with a clearing blend mode. See [paperColour] for
 * why: DST_OUT was tried twice and shipped a black stroke both times.
 *
 * This is preview only. The committed erasure still happens on lift through
 * [com.erdlabs.penpop.tools.EraserTool], against the layer bitmaps, so undo and
 * the saved file are unaffected by what is shown here.
 */
class EraserPreview {

    private val path = Path()

    /** The smoothed path plus a straight line to the live pen position. */
    private val visiblePath = Path()

    private val bounds = RectF()
    private val boundsRect = Rect()

    private var lastX = 0f
    private var lastY = 0f
    private var started = false

    /** Rubber width in VIEW pixels. */
    var width: Float = 24f

    /**
     * Paints in the paper colour rather than clearing with DST_OUT.
     *
     * DST_OUT is the "correct" way to express a rubber and it was tried twice
     * here, both times shipping a **black** stroke instead of an erasure: it
     * needs a destination with alpha to remove, and `saveLayer` on this
     * hardware did not reliably provide one — with no alpha to clear, DST_OUT
     * paints opaque black. Painting the paper colour cannot fail that way.
     *
     * The trade is that the preview cannot show layers *beneath* the erased
     * pixels, only the paper. That is invisible here: the document is white
     * paper with PAINT and LINE above it, so erasing down to paper is exactly
     * what the committed erasure produces anyway.
     */
    var paperColour: Int = 0xFFFFFFFF.toInt()

    /**
     * Repaints the paper's printed rule (#48). The rubber paints flat paper
     * colour, which would wipe the rule along its track while it is down and
     * show it again only once the stroke dries; this is drawn clipped to the
     * track so the preview is what the committed erasure produces.
     */
    var rulePainter: ((Canvas) -> Unit)? = null

    private val trackFill = Path()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val isEmpty: Boolean get() = !started

    /**
     * Begins the track at a point in VIEW coordinates.
     *
     * Seeded with a zero-length segment so a tap that never moves still shows a
     * mark, matching [WetStroke].
     */
    fun start(x: Float, y: Float) {
        path.rewind()
        path.moveTo(x, y)
        path.lineTo(x, y)
        lastX = x
        lastY = y
        started = true
    }

    /** Extends the track, smoothed through the midpoint as [WetStroke] does. */
    fun moveTo(x: Float, y: Float) {
        if (!started) {
            start(x, y)
            return
        }
        path.quadTo(lastX, lastY, (x + lastX) / 2f, (y + lastY) / 2f)
        lastX = x
        lastY = y
    }

    /**
     * Clears the destination along the track, ending under the pen.
     *
     * The straight tail to the live position is the same trick [WetStroke]
     * uses: quadTo leaves the smoothed path half a segment behind the tip, and
     * for a rubber that shortfall is the difference between "it follows my
     * hand" and "it lags".
     */
    fun drawInto(canvas: Canvas) {
        if (!started) return
        paint.color = paperColour
        paint.strokeWidth = width
        visiblePath.set(path)
        visiblePath.lineTo(lastX, lastY)
        canvas.drawPath(visiblePath, paint)
        rulePainter?.let { rule ->
            paint.getFillPath(visiblePath, trackFill)
            canvas.save()
            canvas.clipPath(trackFill)
            rule(canvas)
            canvas.restore()
        }
    }

    /** The area the track covers, padded by the rubber's own width. */
    fun bounds(): Rect {
        visiblePath.set(path)
        visiblePath.lineTo(lastX, lastY)
        visiblePath.computeBounds(bounds, true)
        val pad = width / 2f + 2f
        boundsRect.set(
            (bounds.left - pad).toInt(),
            (bounds.top - pad).toInt(),
            (bounds.right + pad).toInt() + 1,
            (bounds.bottom + pad).toInt() + 1,
        )
        return boundsRect
    }

    fun reset() {
        path.rewind()
        started = false
    }
}
