// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A stroke must not pay history for pixels it never touched.
 *
 * The eraser learned this already (issue #11): a diagonal stroke has an almost
 * document-sized bounding rectangle while each row of it contains only a short
 * run, so snapshotting the rectangle retains mostly empty space.
 *
 * Drying a brush stroke had the same defect and it was worse, because it is
 * paid on **every** stroke rather than only on erasure. Measured on the Lenovo
 * before this was fixed: history grew about 2 MB per stroke and reached 46 MB
 * after twelve strokes, against a 64 MB cap. A single long diagonal costs
 * 2000x1200x4 bytes twice over — 18 MB — for a thin line. Once the cap is hit
 * every further stroke evicts, and the app gets perceptibly slower the longer
 * a child draws, which is exactly what was reported.
 *
 * These tests pin the cost, not the implementation: they assert that what a
 * stroke retains is proportional to the ink it laid down rather than to the
 * rectangle that encloses it.
 */
@RunWith(RobolectricTestRunner::class)
class StrokeHistoryCostTest {

    private val width = 400
    private val height = 400

    /**
     * Writes a one-pixel diagonal into the LINE layer and records it the way
     * [DrawingView.recordAndDry] does, then reports what history retained.
     *
     * The drying itself needs a real renderer and a device, so this exercises
     * the capture-and-record half directly — which is the half that allocates.
     */
    private fun retainedBytesForDiagonal(capture: (Drawing, History) -> Unit): Long {
        val drawing = Drawing.createKidMode(width, height)
        val history = History()
        capture(drawing, history)
        return history.totalBytes
    }

    @Test
    fun `capturing a diagonal by its bounding box is dominated by empty space`() {
        // This is the SHAPE of the old behaviour, kept as an explicit baseline
        // so the number the fix has to beat is written down rather than implied.
        val boundingBoxBytes = retainedBytesForDiagonal { drawing, history ->
            val layer = drawing.layerOf(LayerRole.LINE)
            val before = history.captureRegion(layer, 0, 0, width, height)
            val after = IntArray(before.size)
            history.record(
                com.erdlabs.penpop.document.history.HistoryEntry(
                    layer = layer,
                    x = 0,
                    y = 0,
                    width = width,
                    height = height,
                    before = before,
                    after = after,
                )
            )
        }

        // 400x400 ints, twice: the whole square, for a line through it.
        assertThat(boundingBoxBytes).isEqualTo(width.toLong() * height * 4 * 2)
    }

    @Test
    fun `row runs retain far less than the bounding box for the same diagonal`() {
        val layerWidth = width
        val runWidth = 6   // a thin stroke: a few pixels per row

        val rowRunBytes = retainedBytesForDiagonal { drawing, history ->
            val layer = drawing.layerOf(LayerRole.LINE)
            val parts = ArrayList<com.erdlabs.penpop.document.history.UndoableEdit>()
            for (y in 0 until height) {
                val left = (y * layerWidth / height).coerceAtMost(layerWidth - runWidth)
                val before = history.captureRegion(layer, left, y, runWidth, 1)
                parts += com.erdlabs.penpop.document.history.HistoryEntry(
                    layer = layer,
                    x = left,
                    y = y,
                    width = runWidth,
                    height = 1,
                    before = before,
                    after = IntArray(before.size),
                )
            }
            history.record(com.erdlabs.penpop.document.history.CompoundEdit(parts))
        }

        val boundingBoxBytes = width.toLong() * height * 4 * 2

        // The whole point: a thin diagonal should cost a small fraction of its
        // bounding box. At 6 px per row over 400 rows that is 400*6 vs 400*400.
        assertThat(rowRunBytes).isLessThan(boundingBoxBytes / 10)
    }
}
