// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.canvas.CanvasTransform
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.tools.BucketTool
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How long a worst-case bucket fill actually takes.
 *
 * Issue #2 proposes an overlay while a fill runs, with a delay before it
 * appears so ordinary fills do not make it flash. That delay was reasoned from
 * perception rather than measured — a guess wearing a number. This measures it,
 * so the threshold can be chosen from evidence.
 *
 * Deliberately prints rather than asserts a duration. A fill that got slower is
 * a different concern from a fill that got wrong, and a timing assertion on
 * shared, software-rendered CI hardware is a flake waiting to happen. The
 * number lands in logcat as `PENPOP_FILL_MS`.
 */
@RunWith(AndroidJUnit4::class)
class FillDurationOnDeviceTest {

    @Test
    fun measure_a_whole_canvas_fill() = runTest {
        // The worst case the app can actually meet: the target tablet's own
        // document size, filled edge to edge from an empty canvas.
        val drawing = Drawing.createKidMode(WIDTH, HEIGHT)
        val tool = BucketTool(BucketFill(FillConfig.KID_DEFAULT))

        val started = System.nanoTime()
        tool.applyAt(
            drawing = drawing,
            transform = CanvasTransform.IDENTITY,
            screenX = (WIDTH / 2).toFloat(),
            screenY = (HEIGHT / 2).toFloat(),
            colorArgb = Color.RED,
            history = History(),
        )
        val millis = (System.nanoTime() - started) / 1_000_000

        println("PENPOP_FILL_MS whole-canvas ${WIDTH}x$HEIGHT = $millis ms")
    }

    private companion object {
        /** The Lenovo TB336FU's document size. */
        const val WIDTH = 1600
        const val HEIGHT = 2560
    }
}
