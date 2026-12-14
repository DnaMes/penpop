// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PinchTrackerTest {

    private val tolerance = 0.01f

    @Test
    fun `is inactive until two pointers are anchored`() {
        val t = PinchTracker()
        assertThat(t.isActive).isFalse()
        assertThat(t.pointerIds).isNull()
        assertThat(t.update(0f, 0f, 100f, 0f)).isNull()
    }

    @Test
    fun `anchors on the two pointers it is given`() {
        val t = PinchTracker()
        t.begin(idA = 3, ax = 0f, ay = 0f, idB = 7, bx = 100f, by = 0f)
        assertThat(t.isActive).isTrue()
        assertThat(t.pointerIds).isEqualTo(3 to 7)
    }

    @Test
    fun `fingers moving apart report a scale factor above one`() {
        val t = PinchTracker()
        t.begin(1, 0f, 0f, 2, 100f, 0f)
        val step = t.update(0f, 0f, 200f, 0f)!!
        assertThat(step.scaleFactor).isWithin(tolerance).of(2f)
    }

    @Test
    fun `fingers moving together report a scale factor below one`() {
        val t = PinchTracker()
        t.begin(1, 0f, 0f, 2, 200f, 0f)
        val step = t.update(0f, 0f, 100f, 0f)!!
        assertThat(step.scaleFactor).isWithin(tolerance).of(0.5f)
    }

    @Test
    fun `a step is relative to the previous frame, not to the start`() {
        // Successive frames must each report their own delta; reporting against
        // the anchor would apply the whole gesture again every frame and the
        // zoom would run away.
        val t = PinchTracker()
        t.begin(1, 0f, 0f, 2, 100f, 0f)
        assertThat(t.update(0f, 0f, 200f, 0f)!!.scaleFactor).isWithin(tolerance).of(2f)
        assertThat(t.update(0f, 0f, 400f, 0f)!!.scaleFactor).isWithin(tolerance).of(2f)
    }

    @Test
    fun `both fingers sliding together is pure panning`() {
        val t = PinchTracker()
        t.begin(1, 0f, 0f, 2, 100f, 0f)
        val step = t.update(50f, 30f, 150f, 30f)!!
        assertThat(step.scaleFactor).isWithin(tolerance).of(1f)
        assertThat(step.panX).isWithin(tolerance).of(50f)
        assertThat(step.panY).isWithin(tolerance).of(30f)
    }

    @Test
    fun `the focus is the midpoint at the start of the step`() {
        // The zoom is applied about where the fingers were, and the midpoint's
        // movement is reported separately as the pan. Using the new midpoint
        // for both would count the drag twice.
        val t = PinchTracker()
        t.begin(1, 0f, 0f, 2, 100f, 0f)
        val step = t.update(100f, 0f, 300f, 0f)!!
        assertThat(step.focusX).isWithin(tolerance).of(50f)
        assertThat(step.panX).isWithin(tolerance).of(150f)
    }

    @Test
    fun `fingers touching do not throw the scale to infinity`() {
        // Dividing by a near-zero span is how a pinch turns into a wild jump.
        val t = PinchTracker()
        t.begin(1, 100f, 100f, 2, 101f, 100f)
        val step = t.update(100f, 100f, 200f, 100f)!!
        assertThat(step.scaleFactor).isWithin(tolerance).of(1f)
        assertThat(step.scaleFactor.isFinite()).isTrue()
    }

    @Test
    fun `clearing makes it inactive again`() {
        val t = PinchTracker()
        t.begin(1, 0f, 0f, 2, 100f, 0f)
        t.clear()
        assertThat(t.isActive).isFalse()
        assertThat(t.update(0f, 0f, 200f, 0f)).isNull()
    }

    @Test
    fun `a pinch drives the viewport to the expected zoom`() {
        // The two halves together, which is what the view actually runs.
        val tracker = PinchTracker()
        val viewport = Viewport().apply { setSizes(1000, 800, 1000, 800) }

        tracker.begin(1, 400f, 400f, 2, 600f, 400f)
        val step = tracker.update(300f, 400f, 700f, 400f)!!
        viewport.pinch(step.scaleFactor, step.focusX, step.focusY, step.panX, step.panY)

        assertThat(viewport.userScale).isWithin(tolerance).of(2f)
    }
}
