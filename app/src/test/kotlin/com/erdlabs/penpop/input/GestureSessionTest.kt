// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

import android.view.MotionEvent
import com.erdlabs.penpop.tools.ToolKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GestureSessionTest {

    @Test
    fun `mode is latched when the gesture starts`() {
        val session = GestureSession()

        session.begin(ToolKind.ERASER, PointerKind.FINGER, pointerId = 7)

        assertThat(session.mode).isEqualTo(ToolKind.ERASER)
        assertThat(session.pointerId).isEqualTo(7)
    }

    @Test
    fun `hardware eraser pointer starts an eraser gesture`() {
        val session = GestureSession()

        session.begin(ToolKind.BRUSH, PointerKind.ERASER, pointerId = 7)

        assertThat(session.mode).isEqualTo(ToolKind.ERASER)
    }

    @Test
    fun `owner index follows pointer id when indices change`() {
        val session = GestureSession()
        session.begin(ToolKind.ERASER, PointerKind.FINGER, pointerId = 7)

        val event = event(
            action = MotionEvent.ACTION_MOVE,
            Pointer(id = 3, x = 30f, y = 40f),
            Pointer(id = 7, x = 70f, y = 80f),
        )

        assertThat(session.ownerIndex(event)).isEqualTo(1)
        event.recycle()
    }

    @Test
    fun `only the owning pointer ends the gesture`() {
        val session = GestureSession()
        session.begin(ToolKind.ERASER, PointerKind.FINGER, pointerId = 7)

        val otherPointerUp = event(
            action = pointerAction(MotionEvent.ACTION_POINTER_UP, index = 0),
            Pointer(id = 3, x = 30f, y = 40f),
            Pointer(id = 7, x = 70f, y = 80f),
        )
        val ownerPointerUp = event(
            action = pointerAction(MotionEvent.ACTION_POINTER_UP, index = 1),
            Pointer(id = 3, x = 30f, y = 40f),
            Pointer(id = 7, x = 70f, y = 80f),
        )

        assertThat(session.isOwnerEnd(otherPointerUp)).isFalse()
        assertThat(session.isOwnerEnd(ownerPointerUp)).isTrue()
        otherPointerUp.recycle()
        ownerPointerUp.recycle()
    }

    @Test
    fun `owner index is absent after the owner leaves`() {
        val session = GestureSession()
        session.begin(ToolKind.ERASER, PointerKind.FINGER, pointerId = 7)
        val event = event(MotionEvent.ACTION_UP, Pointer(id = 3, x = 30f, y = 40f))

        assertThat(session.ownerIndex(event)).isEqualTo(-1)
        event.recycle()
    }

    @Test
    fun `whole gesture cancellation ends the owner gesture`() {
        val session = GestureSession()
        session.begin(ToolKind.ERASER, PointerKind.FINGER, pointerId = 7)
        val event = event(MotionEvent.ACTION_CANCEL, Pointer(id = 7, x = 30f, y = 40f))

        assertThat(session.isOwnerEnd(event)).isTrue()
        event.recycle()
    }

    @Test
    fun `ordinary owner up ends a one-pointer gesture`() {
        val session = GestureSession()
        session.begin(ToolKind.BRUSH, PointerKind.STYLUS, pointerId = 7)
        val event = event(MotionEvent.ACTION_UP, Pointer(id = 7, x = 30f, y = 40f))

        assertThat(session.isOwnerEnd(event)).isTrue()
        event.recycle()
    }

    @Test
    fun `clearing a gesture releases its mode and owner`() {
        val session = GestureSession()
        session.begin(ToolKind.BUCKET, PointerKind.FINGER, pointerId = 7)

        session.clear()

        assertThat(session.mode).isNull()
        assertThat(session.pointerId).isNull()
        assertThat(session.isActive).isFalse()
    }

    private data class Pointer(val id: Int, val x: Float, val y: Float)

    private fun event(action: Int, vararg pointers: Pointer): MotionEvent {
        val properties = Array(pointers.size) { index ->
            MotionEvent.PointerProperties().apply {
                id = pointers[index].id
                toolType = MotionEvent.TOOL_TYPE_STYLUS
            }
        }
        val coordinates = Array(pointers.size) { index ->
            MotionEvent.PointerCoords().apply {
                x = pointers[index].x
                y = pointers[index].y
                pressure = 1f
                size = 1f
            }
        }
        return MotionEvent.obtain(
            0L,
            0L,
            action,
            pointers.size,
            properties,
            coordinates,
            0,
            0,
            1f,
            1f,
            0,
            0,
            0,
            0,
        )
    }

    private fun pointerAction(action: Int, index: Int): Int =
        action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
}
