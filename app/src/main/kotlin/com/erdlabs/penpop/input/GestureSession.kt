// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

import android.view.MotionEvent
import com.erdlabs.penpop.tools.ToolKind

/**
 * State latched at the start of one touch gesture.
 *
 * The rail may change [ToolKind] while a pointer is still down, and pointer
 * indices may change when another pointer joins or leaves. The gesture must
 * keep using the mode and pointer that were selected at [begin].
 */
internal class GestureSession {

    var mode: ToolKind? = null
        private set

    var pointerId: Int? = null
        private set

    val isActive: Boolean get() = mode != null && pointerId != null

    /** Starts a gesture, resolving a hardware eraser before latching the mode. */
    fun begin(selectedTool: ToolKind, pointerKind: PointerKind, pointerId: Int) {
        mode = if (selectedTool == ToolKind.ERASER || pointerKind == PointerKind.ERASER) {
            ToolKind.ERASER
        } else {
            selectedTool
        }
        this.pointerId = pointerId
    }

    /** Returns the current event index for the latched pointer, or -1 if absent. */
    fun ownerIndex(event: MotionEvent): Int =
        pointerId?.let(event::findPointerIndex) ?: -1

    /** True when [pointerIndex] in this event is the pointer driving the gesture. */
    fun ownsPointer(event: MotionEvent, pointerIndex: Int): Boolean =
        isActive &&
            pointerIndex in 0 until event.pointerCount &&
            event.getPointerId(pointerIndex) == pointerId

    /** True when this event ends the latched pointer rather than another pointer. */
    fun isOwnerEnd(event: MotionEvent): Boolean {
        if (!isActive) return false
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) return true
        if (event.actionMasked != MotionEvent.ACTION_UP &&
            event.actionMasked != MotionEvent.ACTION_POINTER_UP
        ) {
            return false
        }

        val actionIndex = event.actionIndex
        return actionIndex in 0 until event.pointerCount &&
            event.getPointerId(actionIndex) == pointerId
    }

    fun clear() {
        mode = null
        pointerId = null
    }
}
