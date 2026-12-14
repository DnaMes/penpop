// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.erdlabs.penpop.canvas.CanvasTransform
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.fill.BucketFill
import com.erdlabs.penpop.fill.FillConfig
import com.erdlabs.penpop.fill.FillResult
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BucketToolTest {

    private val red = 0xFFFF0000.toInt()
    private val black = 0xFF000000.toInt()

    // Canvas and box geometry mirroring BucketFillTest's fixture. A 16x16
    // canvas does NOT work here: with KID_DEFAULT (gapSize 3, dilation 2) the
    // restored and halo-dilated region reaches 256 of 256 pixels — 100% of the
    // canvas — so the runaway guard correctly fires and the fill is never
    // applied. The fixture must be large enough that a contained fill stays
    // well under runawayThreshold.
    private val CANVAS_W = 80
    private val CANVAS_H = 60
    private val BOX_L = 10
    private val BOX_T = 10
    private val BOX_R = 39   // inclusive
    private val BOX_B = 29   // inclusive
    private val BOX_SEED_X = 25
    private val BOX_SEED_Y = 20

    private fun boxDrawing(): Drawing {
        val d = Drawing.createKidMode(CANVAS_W, CANVAS_H)
        val line = IntArray(CANVAS_W * CANVAS_H)
        for (y in BOX_T..BOX_B) {
            for (x in BOX_L..BOX_R) {
                val onEdge = y == BOX_T || y == BOX_B || x == BOX_L || x == BOX_R
                if (onEdge) line[y * CANVAS_W + x] = black
            }
        }
        d.writePixels(d.layerOf(LayerRole.LINE), line)
        return d
    }

    @Test
    fun `a tap at identity transform fills the tapped region`() = runTest {
        val d = boxDrawing()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        val result = tool.applyAt(
            drawing = d,
            transform = CanvasTransform.IDENTITY,
            screenX = BOX_SEED_X.toFloat(), screenY = BOX_SEED_Y.toFloat(),
            colorArgb = red,
            history = History(),
        )
        assertThat(result).isInstanceOf(FillResult.Filled::class.java)
        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT))[BOX_SEED_Y * CANVAS_W + BOX_SEED_X])
            .isEqualTo(red)
    }

    @Test
    fun `a tap under zoom and pan fills the correct document pixel`() = runTest {
        // The Fossify issue-20 regression, exercised end to end.
        val d = boxDrawing()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        val transform = CanvasTransform(scale = 4f, offsetX = 100f, offsetY = 50f)
        // Document (25,20) sits at screen (25*4+100, 20*4+50) = (200, 130).
        val result = tool.applyAt(d, transform, 200f, 130f, red, History())

        assertThat(result).isInstanceOf(FillResult.Filled::class.java)
        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT))[BOX_SEED_Y * CANVAS_W + BOX_SEED_X])
            .isEqualTo(red)
    }

    @Test
    fun `a tap outside the document reports OutOfBounds`() = runTest {
        val d = boxDrawing()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        val result = tool.applyAt(d, CanvasTransform.IDENTITY, -5f, 20f, red, History())
        assertThat(result).isEqualTo(FillResult.OutOfBounds)
    }

    @Test
    fun `a successful fill is recorded in history and can be undone`() = runTest {
        val d = boxDrawing()
        val history = History()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        tool.applyAt(d, CanvasTransform.IDENTITY, BOX_SEED_X.toFloat(), BOX_SEED_Y.toFloat(), red, history)

        assertThat(history.canUndo).isTrue()
        history.undo()
        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT))[BOX_SEED_Y * CANVAS_W + BOX_SEED_X])
            .isEqualTo(0)
    }

    @Test
    fun `an unfilled result records no history entry`() = runTest {
        val d = boxDrawing()
        val history = History()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        // Tapping the border itself fills nothing.
        tool.applyAt(d, CanvasTransform.IDENTITY, 0f, 0f, red, history)
        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `the history entry is narrowed to the changed region`() = runTest {
        // A full-layer entry would cost 32 MB per fill at 1600x2560 and breach
        // the memory ceiling after three fills. The entry must cover only the
        // pixels that actually changed.
        val d = boxDrawing()
        val history = History()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        tool.applyAt(
            d, CanvasTransform.IDENTITY,
            BOX_SEED_X.toFloat(), BOX_SEED_Y.toFloat(), red, history,
        )

        assertThat(history.canUndo).isTrue()
        // The box interior is 28x18 on an 80x60 canvas. A full-layer entry
        // would snapshot 80*60 pixels twice; the narrowed entry must be a
        // fraction of that. Generous slack for dilation, but nowhere near the
        // whole layer.
        val fullLayerBytes = CANVAS_W * CANVAS_H * 4 * 2
        assertThat(history.totalBytes).isLessThan(fullLayerBytes.toLong() / 2)
    }

    @Test
    fun `undo after a narrowed fill still restores every changed pixel`() = runTest {
        val d = boxDrawing()
        val history = History()
        val before = d.readPixels(d.layerOf(LayerRole.PAINT)).toList()

        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))
        tool.applyAt(d, CanvasTransform.IDENTITY, BOX_SEED_X.toFloat(), BOX_SEED_Y.toFloat(), red, history)
        history.undo()

        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT)).toList()).isEqualTo(before)
    }

    @Test
    fun `a confirmed runaway fill is recorded and can be undone`() = runTest {
        val d = Drawing.createKidMode(CANVAS_W, CANVAS_H)
        val history = History()
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))

        val result = tool.applyAt(
            d,
            CanvasTransform.IDENTITY,
            screenX = 20f,
            screenY = 20f,
            colorArgb = red,
            history = history,
        )

        assertThat(result).isInstanceOf(FillResult.NeedsConfirmation::class.java)
        (result as FillResult.NeedsConfirmation).apply()

        assertThat(history.canUndo).isTrue()
        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT)).any { it == red }).isTrue()
        history.undo()
        assertThat(d.readPixels(d.layerOf(LayerRole.PAINT)).all { it == 0 }).isTrue()
    }
}
