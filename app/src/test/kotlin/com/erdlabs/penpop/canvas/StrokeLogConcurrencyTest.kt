// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Matrix
import android.graphics.Path
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.RecolourResult
import com.erdlabs.penpop.tools.RecolourTool
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * The log is written while drying runs on one thread and serialised by autosave
 * on another. A deadlock or a lost update there would not show in any single
 * threaded test, and on the tablet it would look like a frozen app.
 */
@RunWith(RobolectricTestRunner::class)
class StrokeLogConcurrencyTest {

    private fun busyPage(strokes: Int, w: Int, h: Int): Drawing {
        val drawing = Drawing.createKidMode(w, h)
        val drier = StrokeDrier()
        val history = History(maxEntries = 30, maxBytes = 64L * 1024 * 1024)
        val identity = Matrix()
        for (i in 0 until strokes) {
            val y = 40f + (i % 20) * 30f
            val x0 = 40f + (i / 20) * 240f
            val wet = WetStroke().apply {
                stabilizationLevel = 0.5f; width = 8f; brushType = BrushType.PEN
            }
            wet.start(x0, y, 0.5f)
            for (k in 1..10) wet.moveTo(x0 + k * 18f, y + if (k % 2 == 0) 0f else 9f, 0.6f)
            wet.finish(x0 + 200f, y, 0.5f)
            val entry = StrokeRecording.freehand(wet.pointsSnapshot(), identity, 0xFF000000.toInt(), 8f, 1f, BrushType.PEN, true)
            drier.dryPath(
                Path(wet.pathForDrying()), drawing.layerOf(LayerRole.LINE), identity, 0xFF000000.toInt(), 8f,
                history, BrushType.PEN, 1f, wet.buildRenderSegments(), drawing.strokeLog, entry,
            )
        }
        return drawing
    }

    @Test
    fun `serialising the log while strokes are being added neither deadlocks nor throws`() {
        val log = StrokeLog()
        val stop = AtomicBoolean(false)
        val serialised = AtomicInteger()
        val failure = arrayOfNulls<Throwable>(1)
        // The writer starts only after the reader has finished one full pass.
        // Without this the writer's 400 adds can all be over before the reader
        // thread is even scheduled, and the test then fails its own
        // "at least one pass" check for a reason that has nothing to do with
        // the log.
        val firstPass = java.util.concurrent.CountDownLatch(1)

        val autosave = thread(name = "autosave") {
            try {
                while (!stop.get()) {
                    StrokeLog.fromJson(log.toJson())
                    log.entries.size
                    serialised.incrementAndGet()
                    firstPass.countDown()
                }
            } catch (t: Throwable) {
                failure[0] = t
                firstPass.countDown()
            }
        }
        assertThat(firstPass.await(20, java.util.concurrent.TimeUnit.SECONDS)).isTrue()

        repeat(400) { i ->
            log.add(
                com.erdlabs.penpop.document.StrokeEntry(
                    com.erdlabs.penpop.document.StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 8f, 1f,
                    FloatArray(36) { (it + i).toFloat() },
                ),
            )
            if (i % 7 == 0) log.removeLast()
        }
        stop.set(true)
        autosave.join(20_000)

        assertThat(autosave.isAlive).isFalse()
        assertThat(failure[0]).isNull()
        assertThat(serialised.get()).isGreaterThan(0)
    }

    @Test
    fun `recolouring one stroke of a busy page takes a measured, bounded time`() {
        // 1353 x 880 is the emulator's canvas; the JVM on a workstation is faster
        // than a tablet, so this is a floor for the tablet's cost, not a promise.
        val drawing = busyPage(strokes = 60, w = 1353, h = 880)
        val history = History()
        val started = System.nanoTime()
        val result = runBlocking {
            RecolourTool().applyAt(drawing, 70, 40, 0xFFE53935.toInt(), history, log = drawing.strokeLog)
        }
        val ms = (System.nanoTime() - started) / 1_000_000

        println("STROKE RECOLOUR 60 strokes 1353x880 on the JVM: $ms ms")
        assertThat(result).isInstanceOf(RecolourResult.Recoloured::class.java)
        assertThat(ms).isLessThan(10_000L)
    }
}
