// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntry
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryTest {

    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()
    private val black = 0xFF000000.toInt()

    private fun entryPainting(layer: Layer, color: Int, x: Int, y: Int, w: Int, h: Int): HistoryEntry {
        val history = History()
        val before = history.captureRegion(layer, x, y, w, h)
        val after = IntArray(w * h) { color }
        return HistoryEntry(layer, x, y, w, h, before, after)
    }

    @Test
    fun `a fresh history can neither undo nor redo`() {
        val h = History()
        assertThat(h.canUndo).isFalse()
        assertThat(h.canRedo).isFalse()
    }

    @Test
    fun `undo restores the previous pixels`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()

        val entry = entryPainting(layer, red, 2, 2, 4, 4)
        entry.applyAfter()
        h.record(entry)
        assertThat(d.readPixels(layer)[2 * 8 + 2]).isEqualTo(red)

        assertThat(h.undo()).isTrue()
        assertThat(d.readPixels(layer)[2 * 8 + 2]).isEqualTo(0)
    }

    @Test
    fun `redo reapplies an undone change`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()

        val entry = entryPainting(layer, red, 2, 2, 4, 4)
        entry.applyAfter()
        h.record(entry)
        h.undo()

        assertThat(h.redo()).isTrue()
        assertThat(d.readPixels(layer)[2 * 8 + 2]).isEqualTo(red)
    }

    @Test
    fun `recording a new action clears the redo stack`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()

        val first = entryPainting(layer, red, 0, 0, 4, 4)
        first.applyAfter()
        h.record(first)
        h.undo()
        assertThat(h.canRedo).isTrue()

        val second = entryPainting(layer, blue, 4, 4, 4, 4)
        second.applyAfter()
        h.record(second)
        assertThat(h.canRedo).isFalse()
    }

    @Test
    fun `history is capped at maxEntries`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History(maxEntries = 3)

        repeat(5) {
            val e = entryPainting(layer, red, 0, 0, 2, 2)
            e.applyAfter()
            h.record(e)
        }
        var undos = 0
        while (h.undo()) undos++
        assertThat(undos).isEqualTo(3)
    }

    @Test
    fun `history drops old entries when the byte ceiling is exceeded`() {
        val d = Drawing.createKidMode(64, 64)
        val layer = d.layerOf(LayerRole.PAINT)
        // Each entry stores 32x32 before + after = 2048 ints = 8192 bytes.
        val h = History(maxEntries = 100, maxBytes = 20_000L)

        repeat(10) {
            val e = entryPainting(layer, red, 0, 0, 32, 32)
            e.applyAfter()
            h.record(e)
        }
        assertThat(h.totalBytes).isAtMost(20_000L)
    }

    @Test
    fun `a dirty region snapshot is far smaller than a full layer`() {
        // The reason this design exists: 16 MB per step is not viable.
        val d = Drawing.createKidMode(1600, 2560)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()
        // A typical brush stroke touching a 200x200 area.
        val entry = entryPainting(layer, red, 100, 100, 200, 200)
        val fullLayerBytes = 1600 * 2560 * 4
        assertThat(entry.byteSize).isLessThan(fullLayerBytes / 10)
    }

    @Test
    fun `thirty full strokes stay under the memory ceiling`() {
        // Spec section 6: 30 steps must not breach the ceiling.
        val d = Drawing.createKidMode(1600, 2560)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History(maxEntries = 30, maxBytes = 64L * 1024 * 1024)
        repeat(30) {
            val e = entryPainting(layer, red, 0, 0, 400, 400)
            e.applyAfter()
            h.record(e)
        }
        assertThat(h.totalBytes).isAtMost(64L * 1024 * 1024)
    }

    @Test
    fun `undo on an empty history returns false rather than throwing`() {
        val h = History()
        assertThat(h.undo()).isFalse()
        assertThat(h.redo()).isFalse()
    }

    @Test
    fun `clear drops both stacks and the byte count`() {
        // Switching drawings must reset history. Otherwise undo would replay
        // entries that hold references to the PREVIOUS drawing's layers, and
        // pressing it would write old pixels into the new drawing.
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val history = History()
        history.record(
            HistoryEntry(
                layer = layer, x = 0, y = 0, width = 4, height = 4,
                before = IntArray(16), after = IntArray(16) { 0xFFFF0000.toInt() },
            )
        )
        assertThat(history.canUndo).isTrue()
        assertThat(history.totalBytes).isGreaterThan(0L)

        history.clear()

        assertThat(history.canUndo).isFalse()
        assertThat(history.canRedo).isFalse()
        assertThat(history.totalBytes).isEqualTo(0L)
    }

    @Test
    fun `clear also discards anything that was undone`() {
        val d = Drawing.createKidMode(8, 8)
        val history = History()
        history.record(
            HistoryEntry(
                layer = d.layerOf(LayerRole.PAINT), x = 0, y = 0, width = 4, height = 4,
                before = IntArray(16), after = IntArray(16) { 1 },
            )
        )
        history.undo()
        assertThat(history.canRedo).isTrue()

        history.clear()
        assertThat(history.canRedo).isFalse()
    }

    @Test
    fun `a group of edits is one undo step and one redo step`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()

        h.grouped {
            val a = entryPainting(layer, red, 0, 0, 2, 2)
            a.applyAfter(); h.record(a)
            val b = entryPainting(layer, blue, 6, 6, 2, 2)
            b.applyAfter(); h.record(b)
        }

        assertThat(h.undo()).isTrue()
        assertThat(d.readPixels(layer).all { it == 0 }).isTrue()
        assertThat(h.undo()).isFalse()

        assertThat(h.redo()).isTrue()
        assertThat(d.readPixels(layer)[0]).isEqualTo(red)
        assertThat(d.readPixels(layer)[7 * 8 + 7]).isEqualTo(blue)
    }

    @Test
    fun `an edit recorded by another thread during a group is its own step`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()
        val other = entryPainting(layer, blue, 6, 6, 2, 2)
        other.applyAfter()

        h.grouped {
            val mine = entryPainting(layer, red, 0, 0, 2, 2)
            mine.applyAfter(); h.record(mine)
            Thread { h.record(other) }.also { it.start() }.join()
        }

        // Two separate steps: the group's own, and the other thread's.
        assertThat(h.undo()).isTrue()
        assertThat(h.undo()).isTrue()
        assertThat(h.undo()).isFalse()
    }

    @Test
    fun `a block that throws keeps the undo entries of what it already applied`() {
        val d = Drawing.createKidMode(8, 8)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()

        runCatching {
            h.grouped {
                val a = entryPainting(layer, red, 0, 0, 2, 2)
                a.applyAfter(); h.record(a)
                error("boom")
            }
        }

        assertThat(h.undo()).isTrue()
        assertThat(d.readPixels(layer)[0]).isEqualTo(0)
    }

    @Test
    fun `an empty group records nothing and a failed one still ends the group`() {
        val h = History()
        h.grouped { }
        assertThat(h.canUndo).isFalse()

        runCatching { h.grouped { error("boom") } }
        // The group is closed: a normal record afterwards is recorded.
        val layer = Drawing.createKidMode(8, 8).layerOf(LayerRole.PAINT)
        val e = entryPainting(layer, red, 0, 0, 1, 1)
        e.applyAfter(); h.record(e)
        assertThat(h.undo()).isTrue()
    }

    @Test
    fun `compressed history entry accurately restores pixels and compresses repetitive data`() {
        val d = Drawing.createKidMode(100, 100)
        val layer = d.layerOf(LayerRole.PAINT)
        val h = History()

        val before = IntArray(100 * 100) { 0 }
        val after = IntArray(100 * 100) { red }
        val entry = com.erdlabs.penpop.document.history.CompressedHistoryEntry(
            layer = layer, x = 0, y = 0, width = 100, height = 100, before = before, after = after,
        )

        // Raw size would be 100 * 100 * 4 * 2 = 80,000 bytes.
        // Deflated size is vastly smaller.
        assertThat(entry.byteSize).isLessThan(2000)

        entry.applyAfter()
        h.record(entry)
        assertThat(d.readPixels(layer)[50 * 100 + 50]).isEqualTo(red)

        assertThat(h.undo()).isTrue()
        assertThat(d.readPixels(layer)[50 * 100 + 50]).isEqualTo(0)

        assertThat(h.redo()).isTrue()
        assertThat(d.readPixels(layer)[50 * 100 + 50]).isEqualTo(red)
    }

    @Test
    fun `multiple large fills do not evict prior drawing strokes`() {
        val d = Drawing.createKidMode(800, 800)
        val lineLayer = d.layerOf(LayerRole.LINE)
        val paintLayer = d.layerOf(LayerRole.PAINT)
        val h = History(maxEntries = 30, maxBytes = 64L * 1024 * 1024)

        // Child draws 10 strokes on LINE
        repeat(10) { i ->
            val stroke = entryPainting(lineLayer, black, i * 10, i * 10, 8, 8)
            stroke.applyAfter()
            h.record(stroke)
        }
        assertThat(h.canUndo).isTrue()

        // Child accidentally fills whole canvas twice
        repeat(2) {
            val fillBefore = h.captureRegion(paintLayer, 0, 0, 800, 800)
            val fillAfter = IntArray(800 * 800) { red }
            val fillEntry = com.erdlabs.penpop.document.history.HistoryEntries.create(
                layer = paintLayer, x = 0, y = 0, width = 800, height = 800,
                before = fillBefore, after = fillAfter,
            )
            fillEntry.applyAfter()
            h.record(fillEntry)
        }

        // All 10 strokes + 2 fills must remain in undo history!
        // We must be able to undo both fills AND get back to all strokes.
        var undos = 0
        while (h.undo()) undos++
        assertThat(undos).isEqualTo(12)
    }
}
