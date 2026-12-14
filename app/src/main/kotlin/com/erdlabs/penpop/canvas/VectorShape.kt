// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.erdlabs.penpop.tools.BrushType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Geometric vector shape types supported by PenPop.
 */
enum class ShapeType(val title: String) {
    LINE("Gerade Linie"),
    RECTANGLE("Rechteck / Quadrat"),
    CIRCLE("Kreis / Oval"),
    TRIANGLE("Dreieck"),
}

/**
 * Metadata about the current snap lock for visual feedback.
 */
data class SnapInfo(
    val isSnapped: Boolean,
    val description: String = "",
    val guideStartX: Float = 0f,
    val guideStartY: Float = 0f,
    val guideEndX: Float = 0f,
    val guideEndY: Float = 0f,
    val isAngleSnap: Boolean = false,
    val isAspectSnap: Boolean = false,
)

/**
 * Manages live interactive vector shape creation (Lines, Rectangles, Circles)
 * with magnetic snapping to angles (0°, 45°, 90°) and aspect ratios (1:1 square / circle).
 */
class VectorShape {

    companion object {
        const val DEFAULT_BUTTON_RADIUS = 28f
    }

    var buttonRadius: Float = DEFAULT_BUTTON_RADIUS
    var viewWidth: Float = Float.MAX_VALUE
    var viewHeight: Float = Float.MAX_VALUE

    var shapeType: ShapeType = ShapeType.LINE
    var snappingEnabled: Boolean = true

    /**
     * Whether the shape is in the interactive placement phase (after initial drag, before commit).
     */
    var isPlacing: Boolean = false

    /**
     * Catch on the points of what is already drawn (issue #47). [pointTargets] are
     * in VIEW pixels, set when the gesture starts; [pointRadius] is how near, in
     * the same pixels. A caught end point beats the angle and ratio magnet.
     */
    var pointSnapEnabled: Boolean = false
    var pointTargets: FloatArray = SnapTargets.NONE
    var pointRadius: Float = 0f
    private var startTarget = -1
    private var endTarget = -1
    var width: Float = 12f
    var colour: Int = 0xFF000000.toInt()
    var brushType: BrushType = BrushType.PEN
    var opacity: Float = 1.0f

    private var startX = 0f
    private var startY = 0f
    private var rawCurrentX = 0f
    private var rawCurrentY = 0f
    private var snappedEndX = 0f
    private var snappedEndY = 0f
    private var active = false

    private val livePath = Path()
    private val boundsRectF = RectF()
    private val boundsRect = Rect()

    private val livePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Maps DOCUMENT pixels to view pixels, for the grain of pencil and charcoal; null is the identity. */
    var grainToView: Matrix? = null

    private val guideLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF2563EB.toInt() // Vibrant blue
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }

    private val anchorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF2563EB.toInt()
    }

    private val anchorRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.WHITE
    }

    /** Points a new shape could catch on, shown while one is being drawn. */
    private val targetRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0x9916A34A.toInt()
    }

    private val caughtFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x5516A34A
    }

    private val caughtRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = 0xFF16A34A.toInt()
    }

    private val badgeBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xEE1E293B.toInt() // Dark slate background
    }

    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
        isFakeBoldText = true
    }

    private val placementFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = 0xAA2563EB.toInt()
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }

    private val confirmButtonFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF16A34A.toInt() // Emerald green
    }

    private val discardButtonFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFDC2626.toInt() // Crimson red
    }

    private val buttonRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.WHITE
    }

    private val buttonIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }

    var snapInfo: SnapInfo = SnapInfo(false)
        private set

    val isEmpty: Boolean get() = !active

    /**
     * The shape as it will be drawn, snapping already applied: start point and
     * the resolved end point, in the same coordinates the tool was fed.
     *
     * This is what the stroke log records. The path is a pure function of these
     * four numbers and the shape type — see [ShapeGeometry] — so recording the
     * raw pointer instead would replay differently whenever the snapping
     * thresholds, which are in pixels, meet a different zoom.
     *
     * Null while nothing drawable exists, e.g. a drag shorter than two pixels.
     */
    fun resolvedGeometry(): ResolvedShape? =
        if (!active || livePath.isEmpty) null
        else ResolvedShape(shapeType, startX, startY, snappedEndX, snappedEndY)

    fun start(x: Float, y: Float) {
        startTarget = if (pointSnapEnabled) SnapTargets.nearest(pointTargets, x, y, pointRadius) else -1
        // A caught start is exactly on the point it caught.
        startX = if (startTarget >= 0) pointTargets[startTarget * 2] else x
        startY = if (startTarget >= 0) pointTargets[startTarget * 2 + 1] else y
        rawCurrentX = startX
        rawCurrentY = startY
        snappedEndX = startX
        snappedEndY = startY
        endTarget = -1
        active = true
        computeGeometry()
    }

    fun moveTo(x: Float, y: Float) {
        if (!active) {
            start(x, y)
            return
        }
        rawCurrentX = x
        rawCurrentY = y
        computeGeometry()
    }

    fun reset() {
        isPlacing = false
        startTarget = -1
        endTarget = -1
        active = false
        livePath.rewind()
        snapInfo = SnapInfo(false)
    }

    /**
     * Calculates the shape geometry, applying magnetic angle or ratio snapping.
     */
    private fun computeGeometry() {
        livePath.rewind()

        // A point within reach pulls the end onto itself, and then the angle and
        // ratio magnet stands aside: two snaps fighting over one end would jitter.
        endTarget = if (pointSnapEnabled) {
            SnapTargets.nearest(pointTargets, rawCurrentX, rawCurrentY, pointRadius)
        } else {
            -1
        }
        val curX = if (endTarget >= 0) pointTargets[endTarget * 2] else rawCurrentX
        val curY = if (endTarget >= 0) pointTargets[endTarget * 2 + 1] else rawCurrentY
        val magnet = snappingEnabled && endTarget < 0

        val dx = curX - startX
        val dy = curY - startY
        val dist = hypot(dx, dy)

        if (dist < 2f) {
            snappedEndX = curX
            snappedEndY = curY
            snapInfo = SnapInfo(false)
            return
        }

        when (shapeType) {
            ShapeType.LINE -> {
                if (magnet && dist > 12f) {
                    val angleRad = atan2(dy, dx)
                    var angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()
                    if (angleDeg < 0) angleDeg += 360f

                    // Snap targets: 0°, 45°, 90°, 135°, 180°, 225°, 270°, 315°, 360°
                    val snapAngles = floatArrayOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f, 360f)
                    var closestAngle: Float? = null
                    var minDiff = Float.MAX_VALUE

                    for (snapTarget in snapAngles) {
                        val diff = abs(angleDeg - snapTarget)
                        if (diff < minDiff) {
                            minDiff = diff
                            closestAngle = if (snapTarget >= 360f) 0f else snapTarget
                        }
                    }

                    val snapThresholdDeg = 6.5f
                    if (closestAngle != null && minDiff <= snapThresholdDeg) {
                        val targetRad = Math.toRadians(closestAngle.toDouble())
                        snappedEndX = startX + (dist * cos(targetRad)).toFloat()
                        snappedEndY = startY + (dist * sin(targetRad)).toFloat()

                        val label = when (closestAngle.toInt()) {
                            0, 180 -> "${closestAngle.toInt()}° (Horizontal)"
                            90, 270 -> "${closestAngle.toInt()}° (Vertikal)"
                            45, 135, 225, 315 -> "${closestAngle.toInt()}° (Diagonale)"
                            else -> "${closestAngle.toInt()}°"
                        }

                        snapInfo = SnapInfo(
                            isSnapped = true,
                            description = label,
                            guideStartX = startX,
                            guideStartY = startY,
                            guideEndX = snappedEndX,
                            guideEndY = snappedEndY,
                            isAngleSnap = true,
                        )
                    } else {
                        snappedEndX = curX
                        snappedEndY = curY
                        snapInfo = SnapInfo(false)
                    }
                } else {
                    snappedEndX = curX
                    snappedEndY = curY
                    snapInfo = SnapInfo(false)
                }

                ShapeGeometry.addTo(livePath, shapeType, startX, startY, snappedEndX, snappedEndY)
            }

            ShapeType.RECTANGLE -> {
                val w = abs(dx)
                val h = abs(dy)

                if (magnet && max(w, h) > 16f) {
                    val ratioDiff = abs(w - h) / max(w, h)
                    // Snap to perfect 1:1 square if aspect ratio difference is small
                    if (ratioDiff < 0.16f) {
                        val side = max(w, h)
                        val signX = if (dx >= 0) 1f else -1f
                        val signY = if (dy >= 0) 1f else -1f
                        snappedEndX = startX + signX * side
                        snappedEndY = startY + signY * side

                        snapInfo = SnapInfo(
                            isSnapped = true,
                            description = "1:1 Quadrat (${side.roundToInt()} px)",
                            guideStartX = startX,
                            guideStartY = startY,
                            guideEndX = snappedEndX,
                            guideEndY = snappedEndY,
                            isAspectSnap = true,
                        )
                    } else {
                        snappedEndX = curX
                        snappedEndY = curY
                        snapInfo = SnapInfo(false)
                    }
                } else {
                    snappedEndX = curX
                    snappedEndY = curY
                    snapInfo = SnapInfo(false)
                }

                ShapeGeometry.addTo(livePath, shapeType, startX, startY, snappedEndX, snappedEndY)
            }

            ShapeType.CIRCLE -> {
                val w = abs(dx)
                val h = abs(dy)

                if (magnet && max(w, h) > 16f) {
                    val ratioDiff = abs(w - h) / max(w, h)
                    // Snap to 1:1 perfect circle
                    if (ratioDiff < 0.20f) {
                        val diameter = max(w, h)
                        val signX = if (dx >= 0) 1f else -1f
                        val signY = if (dy >= 0) 1f else -1f
                        snappedEndX = startX + signX * diameter
                        snappedEndY = startY + signY * diameter

                        snapInfo = SnapInfo(
                            isSnapped = true,
                            description = "1:1 Kreis (⌀ ${diameter.roundToInt()} px)",
                            guideStartX = startX,
                            guideStartY = startY,
                            guideEndX = snappedEndX,
                            guideEndY = snappedEndY,
                            isAspectSnap = true,
                        )
                    } else {
                        snappedEndX = curX
                        snappedEndY = curY
                        snapInfo = SnapInfo(false)
                    }
                } else {
                    snappedEndX = curX
                    snappedEndY = curY
                    snapInfo = SnapInfo(false)
                }

                ShapeGeometry.addTo(livePath, shapeType, startX, startY, snappedEndX, snappedEndY)
            }

            ShapeType.TRIANGLE -> {
                val w = abs(dx)
                val h = abs(dy)

                // Magnet: an equilateral triangle has a height of sqrt(3)/2 of its
                // base. Within a few percent of that, make it exactly so.
                if (magnet && max(w, h) > 16f && w > 0f) {
                    val target = w * EQUILATERAL_HEIGHT
                    if (abs(h - target) / target < 0.12f) {
                        val signY = if (dy >= 0) 1f else -1f
                        snappedEndX = curX
                        snappedEndY = startY + signY * target

                        snapInfo = SnapInfo(
                            isSnapped = true,
                            description = "Gleichseitiges Dreieck",
                            guideStartX = startX,
                            guideStartY = startY,
                            guideEndX = snappedEndX,
                            guideEndY = snappedEndY,
                            isAspectSnap = true,
                        )
                    } else {
                        snappedEndX = curX
                        snappedEndY = curY
                        snapInfo = SnapInfo(false)
                    }
                } else {
                    snappedEndX = curX
                    snappedEndY = curY
                    snapInfo = SnapInfo(false)
                }

                ShapeGeometry.addTo(livePath, shapeType, startX, startY, snappedEndX, snappedEndY)
            }
        }
    }

    /**
     * Renders the live shape preview and snapping overlays into the view canvas.
     */
    fun drawInto(canvas: Canvas) {
        if (!active || livePath.isEmpty) return

        // 1. Draw the vector shape stroke
        BrushRenderer.configurePaint(livePaint, brushType, colour, width, opacity, grainToView ?: BrushRenderer.IDENTITY)
        canvas.drawPath(livePath, livePaint)

        // 2. Draw snapping feedback if snapped
        if (snapInfo.isSnapped) {
            // Draw alignment guide line/box
            when (shapeType) {
                ShapeType.LINE -> {
                    canvas.drawLine(
                        snapInfo.guideStartX,
                        snapInfo.guideStartY,
                        snapInfo.guideEndX,
                        snapInfo.guideEndY,
                        guideLinePaint,
                    )
                }
                ShapeType.RECTANGLE, ShapeType.CIRCLE, ShapeType.TRIANGLE -> {
                    val left = min(startX, snappedEndX)
                    val top = min(startY, snappedEndY)
                    val right = max(startX, snappedEndX)
                    val bottom = max(startY, snappedEndY)
                    // Diagonal alignment guide indicating 1:1 symmetry
                    canvas.drawLine(startX, startY, snappedEndX, snappedEndY, guideLinePaint)
                }
            }

            // Draw snap badge pill with descriptive label
            val text = snapInfo.description
            if (text.isNotEmpty()) {
                val textWidth = badgeTextPaint.measureText(text)
                val padH = 20f
                val padV = 10f
                val badgeW = textWidth + padH * 2
                val badgeH = 46f

                // Position badge offset from current cursor
                var badgeLeft = snappedEndX + 24f
                var badgeTop = snappedEndY - badgeH - 24f

                // Keep badge on screen reasonably
                if (badgeLeft + badgeW > canvas.width) {
                    badgeLeft = snappedEndX - badgeW - 24f
                }
                if (badgeTop < 10f) {
                    badgeTop = snappedEndY + 28f
                }

                val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH)
                canvas.drawRoundRect(badgeRect, 23f, 23f, badgeBackgroundPaint)
                canvas.drawText(
                    text,
                    badgeLeft + padH,
                    badgeTop + badgeH - padV - 4f,
                    badgeTextPaint,
                )
            }
        }

        // 3. The points a shape could catch on: the ones near the pointer as small
        // rings, the ones actually caught as a bigger, filled one.
        if (pointSnapEnabled && pointTargets.isNotEmpty()) {
            val reach = pointRadius * 3f
            var i = 0
            while (i + 1 < pointTargets.size) {
                val tx = pointTargets[i]
                val ty = pointTargets[i + 1]
                val caught = i / 2 == startTarget || i / 2 == endTarget
                // Sized from the catch radius, which is in dp already, so the rings
                // are the same size to the eye on every screen density (#53).
                if (caught) {
                    caughtRingPaint.strokeWidth = pointRadius * 0.07f
                    canvas.drawCircle(tx, ty, pointRadius * 0.32f, caughtFillPaint)
                    canvas.drawCircle(tx, ty, pointRadius * 0.32f, caughtRingPaint)
                } else if (hypot(tx - rawCurrentX, ty - rawCurrentY) <= reach) {
                    targetRingPaint.strokeWidth = pointRadius * 0.05f
                    canvas.drawCircle(tx, ty, pointRadius * 0.16f, targetRingPaint)
                }
                i += 2
            }
        }

        // 4. Draw anchor points at start and end
        val anchorRadius = 7f
        canvas.drawCircle(startX, startY, anchorRadius + 3f, anchorRingPaint)
        canvas.drawCircle(startX, startY, anchorRadius, anchorPaint)

        canvas.drawCircle(snappedEndX, snappedEndY, anchorRadius + 3f, anchorRingPaint)
        canvas.drawCircle(snappedEndX, snappedEndY, anchorRadius, anchorPaint)

        // 5. Placement frame and action controls
        if (isPlacing) {
            livePath.computeBounds(boundsRectF, true)
            val pad = 12f
            canvas.drawRoundRect(
                boundsRectF.left - pad,
                boundsRectF.top - pad,
                boundsRectF.right + pad,
                boundsRectF.bottom + pad,
                16f,
                16f,
                placementFramePaint,
            )

            val iconScale = buttonRadius / DEFAULT_BUTTON_RADIUS
            // Confirm button (green circle with checkmark)
            val confirm = confirmButtonBounds()
            val ccx = confirm.centerX()
            val ccy = confirm.centerY()
            canvas.drawCircle(ccx, ccy, buttonRadius, confirmButtonFillPaint)
            canvas.drawCircle(ccx, ccy, buttonRadius, buttonRingPaint)
            canvas.drawLine(ccx - 9f * iconScale, ccy, ccx - 3f * iconScale, ccy + 6f * iconScale, buttonIconPaint)
            canvas.drawLine(ccx - 3f * iconScale, ccy + 6f * iconScale, ccx + 9f * iconScale, ccy - 6f * iconScale, buttonIconPaint)

            // Discard button (red circle with cross)
            val discard = discardButtonBounds()
            val dcx = discard.centerX()
            val dcy = discard.centerY()
            canvas.drawCircle(dcx, dcy, buttonRadius, discardButtonFillPaint)
            canvas.drawCircle(dcx, dcy, buttonRadius, buttonRingPaint)
            canvas.drawLine(dcx - 7f * iconScale, dcy - 7f * iconScale, dcx + 7f * iconScale, dcy + 7f * iconScale, buttonIconPaint)
            canvas.drawLine(dcx + 7f * iconScale, dcy - 7f * iconScale, dcx - 7f * iconScale, dcy + 7f * iconScale, buttonIconPaint)
        }
    }

    /**
     * Translates the shape by [dx] and [dy] in view coordinates, updating all endpoints,
     * snapping guides, and live path geometry.
     */
    fun translate(dx: Float, dy: Float) {
        if (!active) return
        startTarget = -1
        endTarget = -1
        startX += dx
        startY += dy
        rawCurrentX += dx
        rawCurrentY += dy
        snappedEndX += dx
        snappedEndY += dy
        if (snapInfo.isSnapped) {
            snapInfo = snapInfo.copy(
                guideStartX = snapInfo.guideStartX + dx,
                guideStartY = snapInfo.guideStartY + dy,
                guideEndX = snapInfo.guideEndX + dx,
                guideEndY = snapInfo.guideEndY + dy,
            )
        }
        livePath.rewind()
        ShapeGeometry.addTo(livePath, shapeType, startX, startY, snappedEndX, snappedEndY)
    }

    /**
     * Hit-tests whether [x], [y] in view coordinates lies inside or near the shape's bounds.
     */
    fun hitTest(x: Float, y: Float, slopPx: Float = 0f): Boolean {
        if (!active) return false
        livePath.computeBounds(boundsRectF, true)
        val margin = max(width / 2f, 16f) + slopPx
        return x >= boundsRectF.left - margin &&
            x <= boundsRectF.right + margin &&
            y >= boundsRectF.top - margin &&
            y <= boundsRectF.bottom + margin
    }

    /** Bounding box of the floating confirm action button. */
    fun confirmButtonBounds(): RectF {
        if (!active) return RectF()
        livePath.computeBounds(boundsRectF, true)
        val margin = 12f * (buttonRadius / DEFAULT_BUTTON_RADIUS)
        var cx = boundsRectF.right + buttonRadius + margin
        if (cx + buttonRadius > viewWidth - margin) {
            cx = boundsRectF.right - buttonRadius - margin
        }
        cx = cx.coerceIn(buttonRadius + margin, (viewWidth - buttonRadius - margin).coerceAtLeast(buttonRadius + margin))

        var cy = boundsRectF.bottom + buttonRadius + margin
        if (cy + buttonRadius > viewHeight - margin) {
            cy = boundsRectF.bottom - buttonRadius - margin
        }
        cy = cy.coerceIn(buttonRadius + margin, (viewHeight - buttonRadius - margin).coerceAtLeast(buttonRadius + margin))

        return RectF(cx - buttonRadius, cy - buttonRadius, cx + buttonRadius, cy + buttonRadius)
    }

    /** Bounding box of the floating discard action button. */
    fun discardButtonBounds(): RectF {
        if (!active) return RectF()
        livePath.computeBounds(boundsRectF, true)
        val margin = 12f * (buttonRadius / DEFAULT_BUTTON_RADIUS)
        var cx = boundsRectF.right + buttonRadius + margin
        if (cx + buttonRadius > viewWidth - margin) {
            cx = boundsRectF.right - buttonRadius - margin
        }
        cx = cx.coerceIn(buttonRadius + margin, (viewWidth - buttonRadius - margin).coerceAtLeast(buttonRadius + margin))

        var cy = boundsRectF.top - buttonRadius - margin
        if (cy - buttonRadius < margin) {
            cy = boundsRectF.top + buttonRadius + margin
        }
        cy = cy.coerceIn(buttonRadius + margin, (viewHeight - buttonRadius - margin).coerceAtLeast(buttonRadius + margin))

        val confirm = confirmButtonBounds()
        if (abs(cx - confirm.centerX()) < buttonRadius * 2f && abs(cy - confirm.centerY()) < buttonRadius * 2f) {
            cy = (confirm.centerY() - buttonRadius * 2f - margin).coerceAtLeast(buttonRadius + margin)
        }

        return RectF(cx - buttonRadius, cy - buttonRadius, cx + buttonRadius, cy + buttonRadius)
    }

    /** Hit-test for the confirm button. */
    fun hitTestConfirm(x: Float, y: Float): Boolean {
        val b = confirmButtonBounds()
        if (b.isEmpty) return false
        val dx = x - b.centerX()
        val dy = y - b.centerY()
        val hitRadius = buttonRadius + 8f
        return dx * dx + dy * dy <= hitRadius * hitRadius
    }

    /** Hit-test for the discard button. */
    fun hitTestDiscard(x: Float, y: Float): Boolean {
        val b = discardButtonBounds()
        if (b.isEmpty) return false
        val dx = x - b.centerX()
        val dy = y - b.centerY()
        val hitRadius = buttonRadius + 8f
        return dx * dx + dy * dy <= hitRadius * hitRadius
    }

    /**
     * Bounding box in view space for partial canvas invalidation.
     */
    fun bounds(): Rect {
        if (!active) {
            boundsRect.setEmpty()
            return boundsRect
        }
        livePath.computeBounds(boundsRectF, true)
        // Extra margin for snap guides, the badge, placement action buttons, and point snap rings.
        val pad = max(
            width * 2f + 120f,
            if (isPlacing) buttonRadius * 4f + 60f else 0f,
        ).let { max(it, if (pointSnapEnabled) pointRadius * 3f + 40f else 0f) }
        val left = (boundsRectF.left - pad).toInt().coerceAtLeast(0)
        val top = (boundsRectF.top - pad).toInt().coerceAtLeast(0)
        val right = ((boundsRectF.right + pad).toInt() + 1).coerceAtLeast(left)
        val bottom = ((boundsRectF.bottom + pad).toInt() + 1).coerceAtLeast(top)
        boundsRect.set(left, top, right, bottom)
        return boundsRect
    }

    /**
     * Returns a copy of the path in view coordinates for final drying into the document.
     */
    fun pathForDrying(): Path {
        return Path(livePath)
    }
}


/** Height of an equilateral triangle as a fraction of its base: sqrt(3) / 2. */
private const val EQUILATERAL_HEIGHT = 0.8660254f

/** A shape with snapping already applied: everything needed to draw it again. */
data class ResolvedShape(
    val type: ShapeType,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
)

/**
 * The one place a shape's outline is built.
 *
 * Live preview and stroke-log replay both call it. Two builders would be two
 * chances for a rectangle to be drawn slightly differently the second time,
 * and the log exists to promise that it is not.
 */
object ShapeGeometry {

    fun addTo(path: Path, type: ShapeType, x0: Float, y0: Float, x1: Float, y1: Float) {
        when (type) {
            ShapeType.LINE -> {
                path.moveTo(x0, y0)
                path.lineTo(x1, y1)
            }
            ShapeType.RECTANGLE -> {
                path.addRect(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1), Path.Direction.CW)
            }
            ShapeType.CIRCLE -> {
                path.addOval(RectF(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1)), Path.Direction.CW)
            }
            ShapeType.TRIANGLE -> {
                // Isosceles, in the dragged box: the apex is in the middle of the
                // START edge and the base runs along the END edge, so dragging
                // down gives a triangle pointing up and dragging up one pointing
                // down. (x0, y0) -> apex; the base is (x0, y1) .. (x1, y1).
                path.moveTo((x0 + x1) / 2f, y0)
                path.lineTo(x1, y1)
                path.lineTo(x0, y1)
                path.close()
            }
        }
    }
}
