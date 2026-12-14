// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import kotlin.math.max
import kotlin.math.min

/**
 * Where the document sits inside the view: the fit-to-screen baseline plus
 * whatever the user has pinched and panned on top of it.
 *
 * Kept free of Android types so the whole of zooming can be tested on the JVM.
 * [DrawingView] owns the two `Matrix` objects that actually draw and that
 * convert touches; this type owns the *numbers* they are built from, and is
 * the only place that decides what a legal viewport is.
 *
 * ## Why the baseline is separate from the user's zoom
 *
 * The document is normally created at the view's own size, so fitting it is a
 * no-op — but a drawing restored from a differently shaped screen is
 * letterboxed, and rotating the tablet refits an existing document. The user's
 * zoom has to compose *on top of* whatever that fit produced, or a restored
 * drawing would jump to a different size the first time it was pinched.
 *
 * So [fit] is recomputed from the view and document size, [userScale] and the
 * user's translation are what gestures change, and [transform] is the two
 * combined. "Reset to fit" is therefore literally `userScale = 1`, which is
 * why it cannot drift out of agreement with the baseline.
 */
class Viewport {

    /** Fit-to-screen baseline: document scaled to the view and centred. */
    var fit: CanvasTransform = CanvasTransform.IDENTITY
        private set

    /** The user's zoom factor, relative to [fit]. 1 means fitted. */
    var userScale: Float = 1f
        private set

    private var userOffsetX: Float = 0f
    private var userOffsetY: Float = 0f

    /**
     * Blank backdrop kept between the paper and the view's edge, in px, so a
     * child can start and end a stroke off the page instead of having to hit
     * the very last pixel of the screen (issue #42).
     */
    private var margin: Float = 0f

    private var viewWidth: Float = 0f
    private var viewHeight: Float = 0f
    private var docWidth: Float = 0f
    private var docHeight: Float = 0f

    /** True when the user has zoomed or panned away from the fitted view. */
    val isTransformed: Boolean
        get() = userScale != 1f || userOffsetX != 0f || userOffsetY != 0f

    /** Zoom as a percentage of the fitted view, for display. */
    val zoomPercent: Int
        get() = Math.round(userScale * 100f)

    /**
     * Recomputes the fit baseline for a new view or document size.
     *
     * The user's zoom is deliberately *kept* across this call, because the two
     * cases that trigger it — a rotation and a document swap — should not throw
     * away a zoom the child is in the middle of using. The clamp afterwards is
     * what keeps that zoom legal against the new bounds.
     *
     * ## Why a zoomed view is pinned rather than refitted
     *
     * The view changes size *during normal drawing*: the tool rail slides out
     * of the layout when the pen goes down, so the canvas widens by the rail's
     * width mid-stroke. Because [transform] multiplies [fit] by [userScale], a
     * changed baseline silently rescales whatever the user was looking at.
     *
     * Measured on the Lenovo — a 2434 px view widening to 2560 px over a
     * 2560x1435 document at 3x — the fitted scale went 0.951 to 1.0, so the
     * picture jumped from 2.85x to 3.0x and slid 106 px vertically at the exact
     * moment the child put the pen down. Reported as the picture "rutscht,
     * verrückt komplett".
     *
     * So when the user has zoomed, the on-screen transform is held constant and
     * the change is absorbed into [userScale] and the user offsets instead.
     * When they have *not* zoomed, the refit is exactly what should happen —
     * that is how the paper claims the width the rail gave up.
     */
    fun setSizes(viewWidth: Int, viewHeight: Int, docWidth: Int, docHeight: Int, margin: Float = 0f) {
        if (viewWidth <= 0 || viewHeight <= 0 || docWidth <= 0 || docHeight <= 0) return
        // A margin that eats the whole view would make the fit scale zero.
        this.margin = margin.coerceIn(0f, min(viewWidth, viewHeight) / 4f)
        // What the user is looking at right now, before anything is recomputed.
        val pinned = if (isTransformed && this.viewWidth > 0f) transform else null

        this.viewWidth = viewWidth.toFloat()
        this.viewHeight = viewHeight.toFloat()
        this.docWidth = docWidth.toFloat()
        this.docHeight = docHeight.toFloat()

        val scale = min(
            (this.viewWidth - 2f * this.margin) / this.docWidth,
            (this.viewHeight - 2f * this.margin) / this.docHeight,
        )
        fit = CanvasTransform(
            scale = scale,
            offsetX = (this.viewWidth - this.docWidth * scale) / 2f,
            offsetY = (this.viewHeight - this.docHeight * scale) / 2f,
        )

        if (pinned != null) {
            // Re-express the same on-screen transform against the new baseline.
            userScale = (pinned.scale / fit.scale).coerceIn(MIN_SCALE, MAX_SCALE)
            userOffsetX = pinned.offsetX - fit.offsetX * userScale
            userOffsetY = pinned.offsetY - fit.offsetY * userScale
        }
        clamp()
    }

    /**
     * The transform to draw and to hit-test with: the fit baseline with the
     * user's zoom applied around the view's own coordinate space.
     *
     * Composition order matters. The user's zoom scales *view* coordinates, not
     * document ones, so it multiplies the fitted scale and applies to the
     * fitted offset as well. Applying it in document space instead would leave
     * a letterboxed drawing drifting off-centre as it was zoomed.
     */
    val transform: CanvasTransform
        get() = CanvasTransform(
            scale = fit.scale * userScale,
            offsetX = fit.offsetX * userScale + userOffsetX,
            offsetY = fit.offsetY * userScale + userOffsetY,
        )

    /**
     * Applies one pinch step: scale by [scaleFactor] about the view point
     * ([focusX], [focusY]), then translate by ([panX], [panY]).
     *
     * Zooming about the focus rather than the view centre is what makes a pinch
     * feel attached to the fingers: the document point under the midpoint of
     * the two fingers has to stay under it as the gesture runs.
     */
    fun pinch(scaleFactor: Float, focusX: Float, focusY: Float, panX: Float, panY: Float) {
        val target = (userScale * scaleFactor).coerceIn(MIN_SCALE, MAX_SCALE)
        // The scale actually applied, after clamping — using the raw request
        // would let the focus maths drift while the zoom sat pinned at a limit.
        val applied = if (userScale == 0f) 1f else target / userScale

        userOffsetX = focusX + (userOffsetX - focusX) * applied
        userOffsetY = focusY + (userOffsetY - focusY) * applied
        userScale = target

        userOffsetX += panX
        userOffsetY += panY
        clamp()
    }

    /** Back to the fitted, fully visible view. */
    fun reset() {
        userScale = 1f
        userOffsetX = 0f
        userOffsetY = 0f
    }

    /**
     * Keeps the document from being dragged off screen.
     *
     * While the document is larger than the view, its edges may not come inside
     * the view by more than the margin — panning stops just past the edge of the
     * paper. Once it is smaller
     * than the view in an axis it is centred in that axis instead, which is
     * what stops a zoomed-out drawing from being flung into a corner where a
     * child cannot find it.
     */
    private fun clamp() {
        if (viewWidth <= 0f || viewHeight <= 0f) return
        val t = transform
        val paintedWidth = docWidth * t.scale
        val paintedHeight = docHeight * t.scale

        userOffsetX += clampAxis(t.offsetX, paintedWidth, viewWidth)
        userOffsetY += clampAxis(t.offsetY, paintedHeight, viewHeight)
    }

    /**
     * How far an axis must move to become legal, given where the painted
     * document currently starts ([offset]) and how big it is.
     */
    private fun clampAxis(offset: Float, painted: Float, view: Float): Float =
        if (painted <= view - 2f * margin) {
            // Fits inside the margin: centre it.
            (view - painted) / 2f - offset
        } else {
            // Larger: keep the view inside the paper, but let the paper's edge
            // come away from the view's edge by the margin.
            val minOffset = view - painted - margin
            val corrected = max(minOffset, min(margin, offset))
            corrected - offset
        }

    companion object {
        /**
         * Zooming out past the fitted view is pointless here — the whole
         * document is already visible at 1 — and it lets a child shrink the
         * drawing into a speck.
         */
        const val MIN_SCALE = 1f

        /**
         * Enough to colour a small enclosed region comfortably. Past this the
         * document's own pixels are visibly square, so more zoom buys nothing.
         */
        const val MAX_SCALE = 8f
    }
}
