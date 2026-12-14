// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Which points of the drawing a new shape can catch on, on plain numbers. */
class SnapTargetsTest {

    private fun shape(tool: String, x0: Float, y0: Float, x1: Float, y1: Float) =
        StrokeEntry(StrokeEntryKind.SHAPE, tool, 0xFF000000.toInt(), 6f, 1f,
            floatArrayOf(x0, y0, 1f, x1, y1, 1f), brush = "PEN")

    private fun stroke(vararg xy: Float): StrokeEntry {
        val flat = FloatArray(xy.size / 2 * 3)
        for (i in 0 until xy.size / 2) { flat[i * 3] = xy[i * 2]; flat[i * 3 + 1] = xy[i * 2 + 1]; flat[i * 3 + 2] = 0.5f }
        return StrokeEntry(StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 6f, 1f, flat)
    }

    private fun pairs(a: FloatArray): List<Pair<Float, Float>> = a.toList().chunked(2).map { it[0] to it[1] }

    @Test
    fun `a line offers both of its ends`() {
        val t = SnapTargets.of(StrokeLog(listOf(shape("LINE", 10f, 20f, 110f, 80f))))
        assertThat(pairs(t)).containsExactly(10f to 20f, 110f to 80f).inOrder()
    }

    @Test
    fun `a rectangle offers its four corners, whichever way it was dragged`() {
        val t = SnapTargets.of(StrokeLog(listOf(shape("RECTANGLE", 100f, 100f, 40f, 30f))))
        assertThat(pairs(t)).containsExactly(100f to 100f, 40f to 100f, 40f to 30f, 100f to 30f)
    }

    @Test
    fun `a triangle offers its apex and the two base corners`() {
        val t = SnapTargets.of(StrokeLog(listOf(shape("TRIANGLE", 0f, 0f, 100f, 80f))))
        assertThat(pairs(t)).containsExactly(50f to 0f, 100f to 80f, 0f to 80f)
    }

    @Test
    fun `an ellipse offers its centre and four axis points`() {
        val t = SnapTargets.of(StrokeLog(listOf(shape("CIRCLE", 0f, 0f, 100f, 60f))))
        assertThat(pairs(t)).containsExactly(50f to 30f, 0f to 30f, 100f to 30f, 50f to 0f, 50f to 60f)
    }

    @Test
    fun `a freehand stroke offers where it began and where it ended`() {
        val t = SnapTargets.of(StrokeLog(listOf(stroke(5f, 6f, 40f, 40f, 90f, 12f))))
        assertThat(pairs(t)).containsExactly(5f to 6f, 90f to 12f).inOrder()
    }

    @Test
    fun `erases and colour swaps offer nothing, and an empty log has no targets`() {
        val erase = StrokeEntry(StrokeEntryKind.ERASE, "ERASER", 0, 20f, 1f, floatArrayOf(10f, 10f, 1f, 50f, 50f, 1f))
        val recolour = StrokeEntry(StrokeEntryKind.RECOLOUR, "RECOLOUR", 0xFFFF0000.toInt(), 0f, 1f, floatArrayOf(10f, 10f, 1f))
        assertThat(SnapTargets.of(StrokeLog(listOf(erase, recolour)))).isEmpty()
        assertThat(SnapTargets.of(StrokeLog())).isEmpty()
    }

    @Test
    fun `the nearest target within reach wins, and none outside it`() {
        val targets = floatArrayOf(0f, 0f, 100f, 0f, 30f, 0f)
        assertThat(SnapTargets.nearest(targets, 28f, 3f, 22f)).isEqualTo(2) // (30, 0), not (0, 0)
        assertThat(SnapTargets.nearest(targets, 60f, 0f, 22f)).isEqualTo(-1)
        assertThat(SnapTargets.nearest(targets, 100f, 20f, 22f)).isEqualTo(1)
        assertThat(SnapTargets.nearest(SnapTargets.NONE, 0f, 0f, 22f)).isEqualTo(-1)
    }

    @Test
    fun `of two equally near targets the first wins, so the choice does not flicker`() {
        val targets = floatArrayOf(0f, 0f, 20f, 0f)
        assertThat(SnapTargets.nearest(targets, 10f, 0f, 22f)).isEqualTo(0)
    }

    @Test
    fun `targets with no ink under them are dropped, ink near them keeps them`() {
        val targets = floatArrayOf(10f, 10f, 50f, 50f, 90f, 90f)
        // Ink only around (50, 52): within reach 3 of the second target, nowhere near the others.
        val kept = SnapTargets.visible(targets, 3) { x, y -> x in 48..52 && y in 50..54 }
        assertThat(pairs(kept)).containsExactly(50f to 50f)
        assertThat(SnapTargets.visible(targets, 3) { _, _ -> false }).isEmpty()
        assertThat(SnapTargets.visible(targets, 3) { _, _ -> true }).hasLength(6)
    }
}
