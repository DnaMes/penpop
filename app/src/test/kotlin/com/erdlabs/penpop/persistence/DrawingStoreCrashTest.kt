// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A save that is cut off half-way, as a flat battery does.
 *
 * A drawing is several files. They are renamed into place one at a time, so a
 * power loss in between used to leave layers from the new save next to the
 * manifest of the old one. The reloaded picture was then neither version. The
 * rule now: whichever way a save is interrupted, the next load returns one
 * complete generation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DrawingStoreCrashTest {

    @get:Rule val temp = TemporaryFolder()

    private val id = "current"
    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()
    private val green = 0xFF00FF00.toInt()

    /** Fails the [crashAfter]th file move, the way a lost power supply would. */
    private class CrashingStore(
        root: File,
        io: CoroutineDispatcher,
        private val crashAfter: Int,
    ) : DrawingStore(root, io) {
        private var moved = 0
        override fun commitFile(tmp: File, target: File): Boolean {
            if (moved == crashAfter) throw IOException("simulated power loss")
            moved++
            return super.commitFile(tmp, target)
        }
    }

    private fun drawing(paint: Int, line: Int): Drawing {
        val d = Drawing.createKidMode(12, 8)
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(12 * 8) { if (it % 3 == 0) paint else 0 })
        d.writePixels(d.layerOf(LayerRole.LINE), IntArray(12 * 8) { if (it % 5 == 0) line else 0 })
        return d
    }

    private fun TestScope.dispatcher() = StandardTestDispatcher(testScheduler)

    /** A drawing whose stroke log has entries, so a stroke log file is written. */
    private fun drawingWithLog(): Drawing = drawing(red, red).also {
        it.strokeLog = StrokeLog(
            listOf(
                StrokeEntry(StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 6f, 1f, floatArrayOf(1f, 2f, 0.5f, 3f, 4f, 0.6f)),
            ),
        )
    }

    private fun strokesFile(root: File) = File(File(root, id), "strokes.json")

    private fun pixelsOf(d: Drawing, role: LayerRole) = d.readPixels(d.layerOf(role)).toList()

    @Test
    fun `a save cut off at any step loads as the new drawing, never as a mix`() = runTest {
        val old = drawing(red, red)
        val new = drawing(blue, green)

        // Every step of the commit: before the first move, between each pair, and
        // before the last one (the manifest).
        for (crashAfter in 0..4) {
            val root = File(temp.root, "after$crashAfter").apply { mkdirs() }
            DrawingStore(root, dispatcher()).save(old, id)
            runCatching { CrashingStore(root, dispatcher(), crashAfter).save(new, id) }

            // A fresh store, as after the app restarts.
            val loaded = DrawingStore(root, dispatcher()).load(id)

            assertThat(loaded).isNotNull()
            assertThat(pixelsOf(loaded!!, LayerRole.PAINT)).isEqualTo(pixelsOf(new, LayerRole.PAINT))
            assertThat(pixelsOf(loaded, LayerRole.LINE)).isEqualTo(pixelsOf(new, LayerRole.LINE))
        }
    }

    @Test
    fun `leftover temp files without a journal leave the old drawing intact`() = runTest {
        val old = drawing(red, red)
        val root = File(temp.root, "stale").apply { mkdirs() }
        DrawingStore(root, dispatcher()).save(old, id)

        // A save that died while it was still writing its temp files.
        File(File(root, id), "PAINT.png.tmp").writeBytes(byteArrayOf(1, 2, 3))
        File(File(root, id), "manifest.json.tmp").writeText("{")

        val loaded = DrawingStore(root, dispatcher()).load(id)

        assertThat(loaded).isNotNull()
        assertThat(pixelsOf(loaded!!, LayerRole.PAINT)).isEqualTo(pixelsOf(old, LayerRole.PAINT))
        // ... and the next save is not confused by them.
        DrawingStore(root, dispatcher()).save(drawing(blue, green), id)
        val again = DrawingStore(root, dispatcher()).load(id)
        assertThat(pixelsOf(again!!, LayerRole.PAINT)).isEqualTo(pixelsOf(drawing(blue, green), LayerRole.PAINT))
    }

    @Test
    fun `a save that fails before it commits keeps the old stroke log`() = runTest {
        // Clearing the picture empties the log, and the empty log means the old
        // file has to go. That removal is part of the commit, not something done
        // while the save is still preparing: a save that fails early must leave
        // the previous generation whole, log included.
        val root = File(temp.root, "early").apply { mkdirs() }
        DrawingStore(root, dispatcher()).save(drawingWithLog(), id)
        assertThat(strokesFile(root).isFile).isTrue()

        // A directory where the journal is to be published makes the save fail
        // after its files are staged and before anything is committed.
        File(File(root, id), "save.journal").mkdirs()
        val cleared = drawing(blue, green) // no log entries
        val failed = runCatching { DrawingStore(root, dispatcher()).save(cleared, id) }
        assertThat(failed.isFailure).isTrue()

        val loaded = DrawingStore(root, dispatcher()).load(id)
        assertThat(loaded).isNotNull()
        assertThat(strokesFile(root).isFile).isTrue()
        assertThat(loaded!!.strokeLog.entries).hasSize(1)
        assertThat(pixelsOf(loaded, LayerRole.PAINT)).isEqualTo(pixelsOf(drawingWithLog(), LayerRole.PAINT))
    }

    @Test
    fun `a cleared drawing cut off at its commit comes back without the old stroke log`() = runTest {
        // The other side of the same rule: once the journal exists the new
        // generation counts, and for a cleared picture that includes the log being
        // gone, not an old log describing strokes that no longer exist.
        for (crashAfter in 0..4) {
            val root = File(temp.root, "cleared$crashAfter").apply { mkdirs() }
            DrawingStore(root, dispatcher()).save(drawingWithLog(), id)
            runCatching { CrashingStore(root, dispatcher(), crashAfter).save(drawing(blue, green), id) }

            val loaded = DrawingStore(root, dispatcher()).load(id)

            assertThat(loaded).isNotNull()
            assertThat(strokesFile(root).isFile).isFalse()
            assertThat(loaded!!.strokeLog.entries).isEmpty()
        }
    }

    @Test
    fun `a load while a save is committing waits for it instead of finishing it from the other side`() = runBlocking {
        // The journal exists for the whole commit, so a load that meets one cannot
        // tell a cut-off save from one that is still running. Finishing the moves
        // under a running save made its own moves fail and, worse, its fallback
        // deleted a file that was already in place.
        val root = File(temp.root, "race").apply { mkdirs() }
        val old = drawing(red, red)
        val new = drawing(blue, green)
        DrawingStore(root, Dispatchers.IO).save(old, id)

        val inCommit = CountDownLatch(1)
        val release = CountDownLatch(1)
        val saving = object : DrawingStore(root, Dispatchers.IO) {
            private var first = true
            override fun commitFile(tmp: File, target: File): Boolean {
                if (first) {
                    first = false
                    inCommit.countDown()
                    release.await(10, TimeUnit.SECONDS)
                }
                return super.commitFile(tmp, target)
            }
        }

        val save = async(Dispatchers.IO) { saving.save(new, id) }
        check(inCommit.await(10, TimeUnit.SECONDS)) { "the save never reached its commit" }
        val load = async(Dispatchers.IO) { DrawingStore(root, Dispatchers.IO).load(id) }
        delay(500)
        assertThat(load.isCompleted).isFalse() // it waits for the commit

        release.countDown()
        save.await() // must not fail
        val loaded = load.await()
        assertThat(loaded).isNotNull()
        assertThat(pixelsOf(loaded!!, LayerRole.PAINT)).isEqualTo(pixelsOf(new, LayerRole.PAINT))
        assertThat(pixelsOf(loaded, LayerRole.LINE)).isEqualTo(pixelsOf(new, LayerRole.LINE))
    }
}
