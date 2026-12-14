// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.graphics.Path
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The eraser must remove pixels, not paint transparent ones over them.
 *
 * Issue #5: `currentBrush` gave the eraser `colorIntArgb = 0x00000000`, and
 * source-over compositing leaves the destination untouched when the source is
 * fully transparent — so the eraser was a no-op even once it was reachable.
 */
@RunWith(RobolectricTestRunner::class)
class EraserToolTest {

    private val red = 0xFFFF0000.toInt()
    private val black = 0xFF000000.toInt()

    private val W = 40
    private val H = 40

    /** Both layers fully painted, so an erase is visible on either one. */
    private fun filledDrawing(): Drawing {
        val d = Drawing.createKidMode(W, H)
        d.writePixels(d.layerOf(LayerRole.LINE), IntArray(W * H) { black })
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(W * H) { red })
        return d
    }

    /**
     * A stroke straight down the middle. The path is a bare centreline; the
     * eraser gives it width from its own [EraserTool.size], the same way the
     * brush does.
     */
    private fun verticalStroke(): Path = Path().apply {
        moveTo(W / 2f, 4f)
        lineTo(W / 2f, H - 4f)
    }

    private fun pixel(d: Drawing, role: LayerRole, x: Int, y: Int): Int =
        d.readPixels(d.layerOf(role))[y * W + x]

    @Test
    fun `erasing clears the LINE layer to transparent`() {
        val d = filledDrawing()
        val tool = EraserTool(size = 8f)

        tool.erase(d, verticalStroke(), History())

        assertThat(pixel(d, LayerRole.LINE, W / 2, H / 2)).isEqualTo(0)
    }

    @Test
    fun `erasing clears the PAINT layer too`() {
        // Chosen behaviour: the eraser is a real rubber and takes away whatever
        // is under it, outline and colouring alike. A child expects "gone is
        // gone"; an eraser that slides uselessly over a filled area reads as
        // broken.
        val d = filledDrawing()
        val tool = EraserTool(size = 8f)

        tool.erase(d, verticalStroke(), History())

        assertThat(pixel(d, LayerRole.PAINT, W / 2, H / 2)).isEqualTo(0)
    }

    @Test
    fun `pixels away from the stroke are untouched`() {
        val d = filledDrawing()
        val tool = EraserTool(size = 8f)

        tool.erase(d, verticalStroke(), History())

        assertThat(pixel(d, LayerRole.LINE, 2, 2)).isEqualTo(black)
        assertThat(pixel(d, LayerRole.PAINT, 2, 2)).isEqualTo(red)
    }

    @Test
    fun `an erase can be undone on both layers`() {
        val d = filledDrawing()
        val history = History()
        val tool = EraserTool(size = 8f)

        tool.erase(d, verticalStroke(), history)
        assertThat(history.canUndo).isTrue()

        // One user gesture must undo in one step, even though it touched two
        // layers — otherwise the child presses undo and half the erasure
        // comes back.
        history.undo()

        assertThat(pixel(d, LayerRole.LINE, W / 2, H / 2)).isEqualTo(black)
        assertThat(pixel(d, LayerRole.PAINT, W / 2, H / 2)).isEqualTo(red)
        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `an erase that changes nothing records no history entry`() {
        val d = Drawing.createKidMode(W, H) // both layers already transparent
        val history = History()
        val tool = EraserTool(size = 8f)

        tool.erase(d, verticalStroke(), history)

        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `the history entry covers only the erased region`() {
        // A full-layer entry costs 32 MB per stroke at the target resolution.
        val d = filledDrawing()
        val history = History()
        val tool = EraserTool(size = 4f)

        tool.erase(d, verticalStroke(), history)

        val fullLayerBytes = W * H * 4 * 2 * 2 // two layers, before + after
        assertThat(history.totalBytes).isLessThan(fullLayerBytes.toLong() / 2)
    }

    @Test
    fun `a diagonal erase does not retain its whole bounding rectangle`() {
        val width = 160
        val height = 160
        val d = Drawing.createKidMode(width, height)
        d.writePixels(d.layerOf(LayerRole.LINE), IntArray(width * height) { black })
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(width * height) { red })
        val path = Path().apply {
            moveTo(4f, 4f)
            lineTo(155f, 155f)
        }
        val history = History()
        val fullLayerBytes = width * height * 4 * 2 * 2

        EraserTool(size = 4f).erase(d, path, history)

        assertThat(history.canUndo).isTrue()
        assertThat(history.totalBytes).isLessThan(fullLayerBytes.toLong() / 4)
        history.undo()
        assertThat(d.readPixels(d.layerOf(LayerRole.LINE)).all { it == black }).isTrue()
        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT)).all { it == red }).isTrue()
        assertThat(history.canUndo).isFalse()
    }

    /**
     * The defect behind "the eraser still does not work" (issue #5, reopened).
     *
     * Every earlier test filled the layers with a SOLID colour, so a hard-edged
     * eraser cleared them completely and the tests passed. A real stroke is not
     * solid: androidx.ink draws it ANTIALIASED, so its edge is a fringe of
     * partially transparent pixels lying just outside the stroke's geometric
     * outline.
     *
     * [android.graphics.Region] rasterises without antialiasing, so a rubber of
     * exactly the stroke's width clears the opaque core and leaves that fringe
     * behind. On the tablet the result is two thin parallel ghost lines where
     * the stroke used to be — which a six-year-old reads, correctly, as an
     * eraser that does not erase.
     *
     * This models the fringe directly: a 3px opaque core with a half-alpha
     * pixel on each side, erased by a rubber the width of the core only.
     */
    @Test
    fun `erasing a stroke removes its antialiased edge fringe too`() {
        val d = Drawing.createKidMode(W, H)
        val line = IntArray(W * H)
        val centre = W / 2
        val fringe = 0x80000000.toInt()   // half-alpha black, as ink's edge is
        for (y in 4 until H - 4) {
            for (x in centre - 1..centre + 1) line[y * W + x] = black
            line[y * W + (centre - 2)] = fringe
            line[y * W + (centre + 2)] = fringe
        }
        d.writePixels(d.layerOf(LayerRole.LINE), line)

        // A rubber as wide as the opaque core, which is what the UI hands it.
        EraserTool(size = 3f).erase(d, verticalStroke(), History())

        val after = d.readPixels(d.layerOf(LayerRole.LINE))
        val survivors = after.count { it != 0 }
        assertThat(survivors).isEqualTo(0)
    }

    /**
     * The eraser must clear the same pixels however its coverage is computed.
     *
     * [EraserTool] originally asked [android.graphics.Region.contains] about
     * every pixel of the touched rectangle in turn. That is one JNI call per
     * pixel: a single diagonal stroke on the 2410x1600 Lenovo document produced
     * a 1018x718 region, so 730924 calls, and the erase took **959 ms** — long
     * enough that the stroke visibly lingered after the pen lifted.
     *
     * RegionIterator returns the covered rectangles directly. This test pins
     * the behaviour that the optimisation must not change: a diagonal stroke
     * clears its own pixels and leaves the far corners of its bounding
     * rectangle alone.
     */
    @Test
    fun `a diagonal erase clears the stroke and spares the far corners`() {
        val size = 120
        val d = Drawing.createKidMode(size, size)
        d.writePixels(d.layerOf(LayerRole.LINE), IntArray(size * size) { black })
        val path = Path().apply {
            moveTo(10f, 10f)
            lineTo(110f, 110f)
        }

        EraserTool(size = 10f).erase(d, path, History())

        val after = d.readPixels(d.layerOf(LayerRole.LINE))
        // On the stroke: cleared.
        assertThat(after[60 * size + 60]).isEqualTo(0)
        // Off the stroke, in the corners the bounding rectangle also spans:
        // untouched. This is what separates real coverage from a naive
        // bounding-box erase.
        assertThat(after[15 * size + 105]).isEqualTo(black)
        assertThat(after[105 * size + 15]).isEqualTo(black)
    }

    @Test
    fun `the eraser rubs out a visible user layer but leaves a hidden one alone`() {
        val d = filledDrawing()
        val shown = d.addUserLayer("shown")!!
        val hidden = d.addUserLayer("hidden")!!
        d.writePixels(shown, IntArray(W * H) { red })
        d.writePixels(hidden, IntArray(W * H) { red })
        hidden.visible = false

        EraserTool(size = 8f).erase(d, verticalStroke(), History())

        assertThat(d.readPixels(shown)[(H / 2) * W + W / 2]).isEqualTo(0)
        assertThat(d.readPixels(hidden)[(H / 2) * W + W / 2]).isEqualTo(red)
    }
}
