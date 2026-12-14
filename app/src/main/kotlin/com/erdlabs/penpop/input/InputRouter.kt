// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

import android.view.MotionEvent

/**
 * Converts [MotionEvent]s into [PointerEvent] samples.
 *
 * Two behaviours matter more than the rest:
 *
 * - **Historical samples are expanded.** Android batches pointer samples per
 *   frame; reading only the current position discards 50-90% of them and
 *   produces visibly polygonal strokes.
 * - **Palm rejection is now implemented, not only honoured.** `ACTION_CANCEL`
 *   and the per-pointer `FLAG_CANCELED` are still surfaced so the caller can
 *   retract an affected stroke, but on the target tablet neither ever arrives:
 *   measured zero times across five scenarios in
 *   `docs/measurements/2026-09-25-palm-probe.md`. [PalmGuard] is what actually
 *   keeps a resting hand off the paper; this class feeds it the geometry.
 */
class InputRouter(
    /** Whether [PalmGuard] gets a say. Off leaves every touch alone. */
    var palmRejection: Boolean = false,
    val palmGuard: PalmGuard = PalmGuard(),
) {

    /**
     * True when this pointer is a resting hand rather than something the child
     * meant.
     *
     * Judged on every sample, not only at touch-down: a palm was measured
     * entering smaller than a fingertip and growing as the hand settled.
     */
    fun shouldIgnore(event: MotionEvent, pointerIndex: Int): Boolean {
        if (!palmRejection) return false
        val verdict = palmGuard.judge(
            kind = kindOf(event.getToolType(pointerIndex)),
            pointerId = event.getPointerId(pointerIndex),
            size = event.getSize(pointerIndex),
            touchMajor = event.getAxisValue(MotionEvent.AXIS_TOUCH_MAJOR, pointerIndex),
            nowMillis = event.eventTime,
        )
        return verdict == PalmGuard.Verdict.REJECT
    }

    /** Tells the guard the pen is, or is no longer, hovering within range. */
    fun onStylusHover(event: MotionEvent) {
        val isStylus = kindOf(event.getToolType(0)) == PointerKind.STYLUS ||
            kindOf(event.getToolType(0)) == PointerKind.ERASER
        if (!isStylus) return
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE ->
                palmGuard.onStylusHover(inRange = true, nowMillis = event.eventTime)
            MotionEvent.ACTION_HOVER_EXIT ->
                palmGuard.onStylusHover(inRange = false, nowMillis = event.eventTime)
        }
    }

    /** A pointer lifted; the guard forgets its verdict. */
    fun onPointerUp(event: MotionEvent, pointerIndex: Int) {
        palmGuard.onPointerUp(event.getPointerId(pointerIndex))
    }

    /**
     * True when the OS has retracted this input — either the whole gesture
     * (`ACTION_CANCEL`) or this single pointer (`FLAG_CANCELED`, which is how a
     * palm touch is withdrawn after the fact).
     */
    fun isCanceled(event: MotionEvent, pointerIndex: Int): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) return true
        val isPointerUp = event.actionMasked == MotionEvent.ACTION_POINTER_UP ||
            event.actionMasked == MotionEvent.ACTION_UP
        return isPointerUp &&
            event.actionIndex == pointerIndex &&
            (event.flags and MotionEvent.FLAG_CANCELED) != 0
    }

    /**
     * All samples this event carries for [pointerIndex], oldest first, with the
     * current position last.
     */
    fun samplesFrom(event: MotionEvent, pointerIndex: Int): List<PointerEvent> {
        val pointerId = event.getPointerId(pointerIndex)
        val kind = kindOf(event.getToolType(pointerIndex))
        val samples = ArrayList<PointerEvent>(event.historySize + 1)

        for (h in 0 until event.historySize) {
            samples.add(
                PointerEvent(
                    x = event.getHistoricalX(pointerIndex, h),
                    y = event.getHistoricalY(pointerIndex, h),
                    pressure = clampPressure(event.getHistoricalPressure(pointerIndex, h)),
                    tiltRadians = event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pointerIndex, h),
                    orientationRadians = event.getHistoricalAxisValue(
                        MotionEvent.AXIS_ORIENTATION, pointerIndex, h,
                    ),
                    kind = kind,
                    pointerId = pointerId,
                    eventTimeMillis = event.getHistoricalEventTime(h),
                )
            )
        }

        samples.add(
            PointerEvent(
                x = event.getX(pointerIndex),
                y = event.getY(pointerIndex),
                pressure = clampPressure(event.getPressure(pointerIndex)),
                tiltRadians = event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex),
                orientationRadians = event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex),
                kind = kind,
                pointerId = pointerId,
                eventTimeMillis = event.eventTime,
            )
        )
        return samples
    }

    private fun clampPressure(raw: Float): Float = raw.coerceIn(0f, 1f)

    private fun kindOf(toolType: Int): PointerKind = when (toolType) {
        MotionEvent.TOOL_TYPE_FINGER -> PointerKind.FINGER
        MotionEvent.TOOL_TYPE_STYLUS -> PointerKind.STYLUS
        MotionEvent.TOOL_TYPE_ERASER -> PointerKind.ERASER
        else -> PointerKind.OTHER
    }
}
