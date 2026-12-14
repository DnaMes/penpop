// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Which stroke a tap was aimed at, on plain numbers. */
class StrokeHitTestTest {

    private fun stroke(width: Float = 10f, vararg xy: Float): StrokeEntry {
        val flat = FloatArray(xy.size / 2 * 3)
        for (i in 0 until xy.size / 2) {
            flat[i * 3] = xy[i * 2]; flat[i * 3 + 1] = xy[i * 2 + 1]; flat[i * 3 + 2] = 0.5f
        }
        return StrokeEntry(StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), width, 1f, flat)
    }

    private fun shape(type: String, x0: Float, y0: Float, x1: Float, y1: Float, width: Float = 6f) =
        StrokeEntry(StrokeEntryKind.SHAPE, type, 0xFF000000.toInt(), width, 1f,
            floatArrayOf(x0, y0, 1f, x1, y1, 1f), brush = "PEN")

    private val horizontal = stroke(10f, 0f, 50f, 100f, 50f)
    private val vertical = stroke(10f, 50f, 0f, 50f, 100f)

    @Test
    fun `a tap on a stroke picks it`() {
        val log = StrokeLog(listOf(horizontal, vertical))
        assertThat(StrokeHitTest.pick(log, 10f, 50f)).isSameInstanceAs(horizontal)
        assertThat(StrokeHitTest.pick(log, 50f, 10f)).isSameInstanceAs(vertical)
    }

    @Test
    fun `where two strokes cross, the newest one, which is on top, wins`() {
        // The thing #33 could not do, and the reason this exists.
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(horizontal, vertical)), 50f, 50f))
            .isSameInstanceAs(vertical)
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(vertical, horizontal)), 50f, 50f))
            .isSameInstanceAs(horizontal)
    }

    @Test
    fun `a tap just off a stroke still counts, within the slack`() {
        // Half width at the widest is 8; 5 px further out is inside the slack.
        val log = StrokeLog(listOf(horizontal))
        assertThat(StrokeHitTest.pick(log, 10f, 50f + 8f + 5f)).isSameInstanceAs(horizontal)
    }

    @Test
    fun `a tap well clear of everything picks nothing`() {
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(horizontal)), 10f, 90f)).isNull()
    }

    @Test
    fun `inside one stroke beats merely near another`() {
        val near = stroke(10f, 0f, 60f, 100f, 60f)
        val under = stroke(10f, 0f, 50f, 100f, 50f)
        // 52 is inside `under`, and only near `near` (its edge is at 52 too, so
        // put the tap clearly inside the older one).
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(under, near)), 20f, 47f)).isSameInstanceAs(under)
    }

    @Test
    fun `a single-point stroke, a dot, can be picked`() {
        val dot = stroke(12f, 30f, 30f)
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(dot)), 33f, 31f)).isSameInstanceAs(dot)
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(dot)), 80f, 80f)).isNull()
    }

    @Test
    fun `a rectangle is hit on its outline, not in its middle`() {
        val rect = shape("RECTANGLE", 10f, 10f, 90f, 70f)
        val log = StrokeLog(listOf(rect))
        assertThat(StrokeHitTest.pick(log, 50f, 10f)).isSameInstanceAs(rect)
        assertThat(StrokeHitTest.pick(log, 90f, 40f)).isSameInstanceAs(rect)
        assertThat(StrokeHitTest.pick(log, 50f, 40f)).isNull()
    }

    @Test
    fun `a circle is hit on its outline, not in its middle`() {
        val circle = shape("CIRCLE", 0f, 0f, 100f, 100f)
        val log = StrokeLog(listOf(circle))
        assertThat(StrokeHitTest.pick(log, 50f, 0f)).isSameInstanceAs(circle)
        assertThat(StrokeHitTest.pick(log, 100f, 50f)).isSameInstanceAs(circle)
        assertThat(StrokeHitTest.pick(log, 50f, 50f)).isNull()
    }

    @Test
    fun `a line shape is hit along its length`() {
        val line = shape("LINE", 0f, 0f, 100f, 100f)
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(line)), 40f, 40f)).isSameInstanceAs(line)
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(line)), 80f, 20f)).isNull()
    }

    @Test
    fun `erases and recolours are never picked`() {
        val erase = StrokeEntry(StrokeEntryKind.ERASE, "ERASER", 0, 40f, 1f, floatArrayOf(0f, 50f, 1f, 100f, 50f, 1f))
        val swap = StrokeEntry(StrokeEntryKind.RECOLOUR, "RECOLOUR", 0xFFE53935.toInt(), 0f, 1f, floatArrayOf(10f, 50f, 1f))
        assertThat(StrokeHitTest.pick(StrokeLog(listOf(erase, swap)), 10f, 50f)).isNull()
    }

    @Test
    fun `an empty log picks nothing`() {
        assertThat(StrokeHitTest.pick(StrokeLog(), 1f, 1f)).isNull()
    }

    @Test
    fun `a tap on a triangle's edge picks it and a tap in its empty middle does not`() {
        // Apex (50, 0), base from (0, 100) to (100, 100): the left edge passes (25, 50).
        val triangle = shape("TRIANGLE", 0f, 0f, 100f, 100f)
        val log = StrokeLog(listOf(triangle))
        assertThat(StrokeHitTest.pick(log, 25f, 50f)).isSameInstanceAs(triangle)
        assertThat(StrokeHitTest.pick(log, 50f, 100f)).isSameInstanceAs(triangle)
        assertThat(StrokeHitTest.pick(log, 50f, 60f)).isNull()
    }
}
