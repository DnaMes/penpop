// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import kotlin.math.hypot

/**
 * Turns two moving fingers into a scale factor and a translation.
 *
 * Deliberately not [android.view.ScaleGestureDetector]. That class wants to be
 * fed every event of a gesture from its start, and it decides for itself when a
 * pinch has begun; here the drawing path has already claimed ACTION_DOWN and
 * may have a wet stroke in progress by the time a second finger lands. Feeding
 * it a gesture it did not see the beginning of produces a jump on the first
 * frame, and its span slop then swallows the small movements that matter most
 * when a child is nudging a zoomed drawing.
 *
 * This tracker is instead told explicitly which two pointers it owns, and
 * reports the change between one frame and the next. It holds no Android types
 * so it can be tested on the JVM.
 *
 * Only the **first two** pointers of a gesture are tracked. A third finger
 * landing is ignored rather than re-anchoring the pinch: a child rests a hand
 * on the glass constantly, and re-anchoring on every touch makes the drawing
 * jump.
 */
class PinchTracker {

    private var idA: Int = INVALID
    private var idB: Int = INVALID

    private var lastSpan: Float = 0f
    private var lastFocusX: Float = 0f
    private var lastFocusY: Float = 0f

    /** True once two pointers have been anchored. */
    val isActive: Boolean get() = idA != INVALID && idB != INVALID

    /** The two pointers this tracker follows, or null while inactive. */
    val pointerIds: Pair<Int, Int>? get() = if (isActive) idA to idB else null

    /** Anchors on two pointers at their current positions. */
    fun begin(idA: Int, ax: Float, ay: Float, idB: Int, bx: Float, by: Float) {
        this.idA = idA
        this.idB = idB
        lastSpan = span(ax, ay, bx, by)
        lastFocusX = (ax + bx) / 2f
        lastFocusY = (ay + by) / 2f
    }

    /**
     * The change since the previous frame, or null when the tracker is inactive
     * or the fingers are too close together to give a stable ratio.
     *
     * The span floor is what stops a division by a near-zero number from
     * throwing the zoom to infinity when two fingers touch.
     */
    fun update(ax: Float, ay: Float, bx: Float, by: Float): PinchStep? {
        if (!isActive) return null
        val newSpan = span(ax, ay, bx, by)
        val newFocusX = (ax + bx) / 2f
        val newFocusY = (ay + by) / 2f

        val step = if (lastSpan < MIN_SPAN || newSpan < MIN_SPAN) {
            // Too close to measure a ratio: treat the frame as pure panning
            // rather than discarding it, so the drawing still follows the hand.
            PinchStep(
                scaleFactor = 1f,
                focusX = newFocusX,
                focusY = newFocusY,
                panX = newFocusX - lastFocusX,
                panY = newFocusY - lastFocusY,
            )
        } else {
            PinchStep(
                scaleFactor = newSpan / lastSpan,
                // The focus is the midpoint at the START of the step: the zoom
                // is applied about where the fingers were, and the movement of
                // the midpoint is then reported separately as the pan. Using
                // the new midpoint for both would count the drag twice.
                focusX = lastFocusX,
                focusY = lastFocusY,
                panX = newFocusX - lastFocusX,
                panY = newFocusY - lastFocusY,
            )
        }

        lastSpan = newSpan
        lastFocusX = newFocusX
        lastFocusY = newFocusY
        return step
    }

    fun clear() {
        idA = INVALID
        idB = INVALID
        lastSpan = 0f
    }

    private fun span(ax: Float, ay: Float, bx: Float, by: Float): Float =
        hypot(bx - ax, by - ay)

    companion object {
        private const val INVALID = -1

        /** Below this the span ratio is not numerically trustworthy. */
        const val MIN_SPAN = 8f
    }
}

/** One frame of a pinch: how much to scale, about where, and how far to move. */
data class PinchStep(
    val scaleFactor: Float,
    val focusX: Float,
    val focusY: Float,
    val panX: Float,
    val panY: Float,
)
