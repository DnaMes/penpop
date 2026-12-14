// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ViewportTest {

    private val tolerance = 0.01f

    /** A view-sized document, which is the normal case in this app. */
    private fun fitted(): Viewport = Viewport().apply {
        setSizes(viewWidth = 1000, viewHeight = 800, docWidth = 1000, docHeight = 800)
    }

    @Test
    fun `a view sized document fits at scale one and no offset`() {
        val v = fitted()
        assertThat(v.fit.scale).isWithin(tolerance).of(1f)
        assertThat(v.fit.offsetX).isWithin(tolerance).of(0f)
        assertThat(v.fit.offsetY).isWithin(tolerance).of(0f)
        assertThat(v.isTransformed).isFalse()
    }

    @Test
    fun `a differently shaped document is letterboxed and centred`() {
        // A restored portrait drawing on a landscape screen: the case the
        // handoff records as deliberately letterboxed rather than stretched.
        val v = Viewport().apply {
            setSizes(viewWidth = 2000, viewHeight = 1000, docWidth = 500, docHeight = 1000)
        }
        assertThat(v.fit.scale).isWithin(tolerance).of(1f)
        assertThat(v.fit.offsetX).isWithin(tolerance).of(750f)
        assertThat(v.fit.offsetY).isWithin(tolerance).of(0f)
    }

    @Test
    fun `pinching in raises the scale`() {
        val v = fitted()
        v.pinch(scaleFactor = 2f, focusX = 500f, focusY = 400f, panX = 0f, panY = 0f)
        assertThat(v.userScale).isWithin(tolerance).of(2f)
        assertThat(v.transform.scale).isWithin(tolerance).of(2f)
        assertThat(v.isTransformed).isTrue()
    }

    @Test
    fun `the document point under the fingers stays under the fingers`() {
        // The property that makes a pinch feel attached to the hand. Without
        // focus-aware zooming the drawing slides away from the fingers.
        val v = fitted()
        val focusX = 300f
        val focusY = 200f
        val before = v.transform.screenToDocument(focusX, focusY)

        v.pinch(scaleFactor = 2.5f, focusX = focusX, focusY = focusY, panX = 0f, panY = 0f)

        val after = v.transform.screenToDocument(focusX, focusY)
        assertThat(after.first).isWithin(0.5f).of(before.first)
        assertThat(after.second).isWithin(0.5f).of(before.second)
    }

    @Test
    fun `zoom is capped at the maximum`() {
        val v = fitted()
        repeat(10) { v.pinch(4f, 500f, 400f, 0f, 0f) }
        assertThat(v.userScale).isWithin(tolerance).of(Viewport.MAX_SCALE)
    }

    @Test
    fun `zooming out stops at the fitted view`() {
        // A child must not be able to shrink the drawing into a speck; the
        // fitted view already shows all of it.
        val v = fitted()
        repeat(10) { v.pinch(0.5f, 500f, 400f, 0f, 0f) }
        assertThat(v.userScale).isWithin(tolerance).of(Viewport.MIN_SCALE)
        assertThat(v.transform.offsetX).isWithin(tolerance).of(0f)
        assertThat(v.transform.offsetY).isWithin(tolerance).of(0f)
    }

    @Test
    fun `panning at the fitted view cannot move the document at all`() {
        // Nothing is off screen, so there is nothing to pan to. Allowing it
        // would let a drawing be dragged out of sight at 100%.
        val v = fitted()
        v.pinch(1f, 500f, 400f, panX = 400f, panY = 300f)
        assertThat(v.transform.offsetX).isWithin(tolerance).of(0f)
        assertThat(v.transform.offsetY).isWithin(tolerance).of(0f)
    }

    @Test
    fun `panning while zoomed stops at the edge of the paper`() {
        val v = fitted()
        v.pinch(2f, 500f, 400f, 0f, 0f)
        // Shove hard to the right; the left edge of the paper may not come
        // inside the view.
        v.pinch(1f, 500f, 400f, panX = 5000f, panY = 0f)
        assertThat(v.transform.offsetX).isWithin(tolerance).of(0f)

        // And hard the other way: the right edge may not come inside either.
        v.pinch(1f, 500f, 400f, panX = -5000f, panY = 0f)
        val paintedWidth = 1000f * v.transform.scale
        assertThat(v.transform.offsetX).isWithin(tolerance).of(1000f - paintedWidth)
    }

    @Test
    fun `panning while zoomed moves the view by the drag`() {
        val v = fitted()
        v.pinch(4f, 500f, 400f, 0f, 0f)
        val before = v.transform.offsetX
        v.pinch(1f, 500f, 400f, panX = -100f, panY = 0f)
        assertThat(v.transform.offsetX).isWithin(tolerance).of(before - 100f)
    }

    @Test
    fun `reset returns to the fitted view`() {
        val v = fitted()
        v.pinch(3f, 200f, 100f, panX = -50f, panY = -70f)
        assertThat(v.isTransformed).isTrue()

        v.reset()

        assertThat(v.isTransformed).isFalse()
        assertThat(v.userScale).isWithin(tolerance).of(1f)
        assertThat(v.transform.scale).isWithin(tolerance).of(v.fit.scale)
        assertThat(v.transform.offsetX).isWithin(tolerance).of(v.fit.offsetX)
        assertThat(v.transform.offsetY).isWithin(tolerance).of(v.fit.offsetY)
    }

    @Test
    fun `zoom composes with a letterboxed fit instead of replacing it`() {
        // The regression this guards: applying the user's zoom in document
        // space would leave a restored, letterboxed drawing drifting
        // off-centre as it was pinched.
        val v = Viewport().apply {
            setSizes(viewWidth = 2000, viewHeight = 1000, docWidth = 500, docHeight = 1000)
        }
        val centreX = 1000f
        val centreY = 500f
        val before = v.transform.screenToDocument(centreX, centreY)

        v.pinch(2f, centreX, centreY, 0f, 0f)

        val after = v.transform.screenToDocument(centreX, centreY)
        assertThat(after.first).isWithin(0.5f).of(before.first)
        assertThat(after.second).isWithin(0.5f).of(before.second)
        assertThat(v.transform.scale).isWithin(tolerance).of(v.fit.scale * 2f)
    }

    @Test
    fun `a resize keeps the zoom and re-fits the baseline`() {
        // Rotating the tablet must not throw away a zoom mid-use: the view is
        // still magnified afterwards, and the baseline has been refitted to the
        // new size.
        //
        // `userScale` itself is deliberately NOT asserted to be unchanged. It
        // is re-expressed against the new baseline so the on-screen transform
        // holds still — see `the view widening under a zoom does not move the
        // picture`, which is the bug that behaviour exists to prevent.
        val v = fitted()
        v.pinch(2f, 500f, 400f, 0f, 0f)
        v.setSizes(viewWidth = 800, viewHeight = 1000, docWidth = 1000, docHeight = 800)

        assertThat(v.fit.scale).isWithin(tolerance).of(0.8f)
        assertThat(v.isTransformed).isTrue()
        // Still magnified relative to simply fitting the document.
        assertThat(v.transform.scale).isGreaterThan(v.fit.scale)
    }

    @Test
    fun `the view widening under a zoom does not move the picture`() {
        // The rail slides out of the layout when the pen goes down, so the view
        // gets WIDER mid-stroke. That must not disturb what is on screen.
        //
        // Reported as: zoom in, put the pen down, and the picture jumps.
        // Measured on the Lenovo's numbers — a 2434 px view widening to 2560 px
        // over a 2560x1435 document at 3x — the fitted scale went 0.951 -> 1.0,
        // so the drawing jumped from 2.85x to 3.0x and slid 106 px vertically
        // while the child was drawing on it.
        val v = Viewport().apply { setSizes(2434, 1435, 2560, 1435) }
        v.pinch(3f, 1200f, 700f, 0f, 0f)
        val before = v.transform

        v.setSizes(2560, 1435, 2560, 1435)

        val after = v.transform
        assertThat(after.scale).isWithin(tolerance).of(before.scale)
        assertThat(after.offsetX).isWithin(0.5f).of(before.offsetX)
        assertThat(after.offsetY).isWithin(0.5f).of(before.offsetY)
    }

    @Test
    fun `the view widening while fitted still refits to the new width`() {
        // The counterpart: with no user zoom, a wider view SHOULD hand the extra
        // width to the paper rather than leaving a band where the rail was.
        val v = Viewport().apply { setSizes(2434, 1435, 2560, 1435) }
        assertThat(v.isTransformed).isFalse()

        v.setSizes(2560, 1435, 2560, 1435)

        assertThat(v.transform.scale).isWithin(tolerance).of(1f)
        assertThat(v.transform.offsetX).isWithin(tolerance).of(0f)
    }

    @Test
    fun `zoom percent reports the user scale`() {
        val v = fitted()
        assertThat(v.zoomPercent).isEqualTo(100)
        v.pinch(2f, 500f, 400f, 0f, 0f)
        assertThat(v.zoomPercent).isEqualTo(200)
    }

    @Test
    fun `a degenerate size is ignored rather than crashing`() {
        val v = Viewport()
        v.setSizes(0, 0, 100, 100)
        v.setSizes(100, 100, 0, 0)
        assertThat(v.fit).isEqualTo(CanvasTransform.IDENTITY)
    }

    @Test
    fun `the fill sees document pixels that do not move when zoomed`() {
        // The constraint from issue #17: FillConfig is calibrated in DOCUMENT
        // pixels, so the same screen tap on the same artwork must resolve to
        // the same document pixel regardless of zoom.
        val v = fitted()
        val docBefore = v.transform.screenToDocumentPixel(400f, 300f, 1000, 800)

        v.pinch(3f, 400f, 300f, 0f, 0f)

        val docAfter = v.transform.screenToDocumentPixel(400f, 300f, 1000, 800)
        assertThat(docAfter).isEqualTo(docBefore)
    }

    // --- paper margin (issue #42) ---

    private fun withMargin(): Viewport = Viewport().apply {
        setSizes(viewWidth = 1000, viewHeight = 800, docWidth = 1000, docHeight = 800, margin = 40f)
    }

    @Test
    fun `a margin keeps the fitted paper off every edge of the view`() {
        val t = withMargin().transform
        assertThat(t.offsetX).isAtLeast(40f - tolerance)
        assertThat(t.offsetY).isAtLeast(40f - tolerance)
        assertThat(t.offsetX + 1000f * t.scale).isAtMost(1000f - 40f + tolerance)
        assertThat(t.offsetY + 800f * t.scale).isAtMost(800f - 40f + tolerance)
    }

    @Test
    fun `a zoomed page can be panned until its edge is a margin inside the view`() {
        val v = withMargin()
        v.pinch(scaleFactor = 4f, focusX = 500f, focusY = 400f, panX = 0f, panY = 0f)
        v.pinch(scaleFactor = 1f, focusX = 0f, focusY = 0f, panX = 5000f, panY = 5000f)
        val t = v.transform
        assertThat(t.offsetX).isWithin(tolerance).of(40f)
        assertThat(t.offsetY).isWithin(tolerance).of(40f)
        v.pinch(scaleFactor = 1f, focusX = 0f, focusY = 0f, panX = -50000f, panY = -50000f)
        val u = v.transform
        assertThat(u.offsetX + 1000f * u.scale).isWithin(tolerance).of(1000f - 40f)
        assertThat(u.offsetY + 800f * u.scale).isWithin(tolerance).of(800f - 40f)
    }

    @Test
    fun `resetting a margin viewport returns to the fitted view`() {
        val v = withMargin()
        v.pinch(scaleFactor = 3f, focusX = 100f, focusY = 100f, panX = 20f, panY = 20f)
        v.reset()
        assertThat(v.userScale).isEqualTo(1f)
        assertThat(v.transform.scale).isWithin(tolerance).of(v.fit.scale)
    }
}
