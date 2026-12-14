// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

import android.view.MotionEvent
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InputRouterTest {

    private fun motionEvent(
        action: Int = MotionEvent.ACTION_MOVE,
        x: Float = 10f,
        y: Float = 20f,
        pressure: Float = 0.5f,
        toolType: Int = MotionEvent.TOOL_TYPE_STYLUS,
        size: Float = 1f,
        touchMajor: Float = 0f,
    ): MotionEvent {
        val pointerProps = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                this.toolType = toolType
            }
        )
        val pointerCoords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                this.pressure = pressure
                this.size = size
                this.touchMajor = touchMajor
                this.touchMinor = touchMajor
            }
        )
        return MotionEvent.obtain(
            0L, 0L, action, 1, pointerProps, pointerCoords,
            0, 0, 1f, 1f, 0, 0, 0, 0,
        )
    }

    @Test
    fun `stylus tool type maps to STYLUS`() {
        val router = InputRouter()
        val samples = router.samplesFrom(motionEvent(toolType = MotionEvent.TOOL_TYPE_STYLUS), 0)
        assertThat(samples.last().kind).isEqualTo(PointerKind.STYLUS)
    }

    @Test
    fun `eraser tool type maps to ERASER`() {
        // The flip-to-erase path, if the pen reports it (see Task 2 measurements).
        val router = InputRouter()
        val samples = router.samplesFrom(motionEvent(toolType = MotionEvent.TOOL_TYPE_ERASER), 0)
        assertThat(samples.last().kind).isEqualTo(PointerKind.ERASER)
    }

    @Test
    fun `finger tool type maps to FINGER`() {
        val router = InputRouter()
        val samples = router.samplesFrom(motionEvent(toolType = MotionEvent.TOOL_TYPE_FINGER), 0)
        assertThat(samples.last().kind).isEqualTo(PointerKind.FINGER)
    }

    @Test
    fun `coordinates and pressure are carried through`() {
        val router = InputRouter()
        val sample = router.samplesFrom(motionEvent(x = 33f, y = 44f, pressure = 0.75f), 0).last()
        assertThat(sample.x).isEqualTo(33f)
        assertThat(sample.y).isEqualTo(44f)
        assertThat(sample.pressure).isWithin(0.001f).of(0.75f)
    }

    @Test
    fun `pressure above one is clamped`() {
        // Some hardware reports greater than 1.0.
        val router = InputRouter()
        val sample = router.samplesFrom(motionEvent(pressure = 1.7f), 0).last()
        assertThat(sample.pressure).isEqualTo(1f)
    }

    @Test
    fun `palm rejection drops a palm-sized contact`() {
        // The geometry a resting hand was measured with on the target tablet.
        val router = InputRouter(palmRejection = true)
        val palm = motionEvent(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            size = 0.118f,
            touchMajor = 3.0f,
        )
        assertThat(router.shouldIgnore(palm, 0)).isTrue()
    }

    @Test
    fun `palm rejection lets a fingertip draw`() {
        // The rule everything else is subordinate to. A fingertip was measured
        // at size 0.031 and touch major 0.8.
        val router = InputRouter(palmRejection = true)
        val fingertip = motionEvent(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            size = 0.031f,
            touchMajor = 0.8f,
        )
        assertThat(router.shouldIgnore(fingertip, 0)).isFalse()
    }

    @Test
    fun `palm rejection never drops the pen`() {
        val router = InputRouter(palmRejection = true)
        val pen = motionEvent(toolType = MotionEvent.TOOL_TYPE_STYLUS, size = 0.9f, touchMajor = 9f)
        assertThat(router.shouldIgnore(pen, 0)).isFalse()
    }

    @Test
    fun `palm rejection disabled leaves every touch alone`() {
        val router = InputRouter(palmRejection = false)
        val palm = motionEvent(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            size = 0.118f,
            touchMajor = 3.0f,
        )
        assertThat(router.shouldIgnore(palm, 0)).isFalse()
    }

    @Test
    fun `ACTION_CANCEL is reported as canceled`() {
        val router = InputRouter()
        assertThat(router.isCanceled(motionEvent(action = MotionEvent.ACTION_CANCEL), 0)).isTrue()
    }

    @Test
    fun `a normal move is not canceled`() {
        val router = InputRouter()
        assertThat(router.isCanceled(motionEvent(action = MotionEvent.ACTION_MOVE), 0)).isFalse()
    }

    @Test
    fun `samplesFrom always yields at least the current point`() {
        val router = InputRouter()
        assertThat(router.samplesFrom(motionEvent(), 0)).hasSize(1)
    }
}
