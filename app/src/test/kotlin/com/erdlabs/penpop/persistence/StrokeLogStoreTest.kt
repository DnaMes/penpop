// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.google.common.truth.Truth.assertThat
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

/**
 * The stroke log travels with the drawing, and never costs the drawing itself.
 * (#23, phase 1.)
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StrokeLogStoreTest {

    @get:Rule val temp = TemporaryFolder()
    private val id = "current"

    private fun TestScope.store() = DrawingStore(temp.root, StandardTestDispatcher(testScheduler))

    private fun drawingWithLog(): Drawing = Drawing.createKidMode(12, 8).also {
        it.strokeLog = StrokeLog(
            listOf(
                StrokeEntry(StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 6f, 1f, floatArrayOf(1f, 2f, 0.5f, 3f, 4f, 0.6f)),
                StrokeEntry(StrokeEntryKind.ERASE, "ERASER", 0, 20f, 1f, floatArrayOf(2f, 3f, 1f)),
            ),
        )
    }

    private val strokesFile get() = File(File(temp.root, id), "strokes.json")

    @Test
    fun `the log is saved and loaded with the drawing`() = runTest {
        val original = drawingWithLog()
        val s = store()
        s.save(original, id)

        val loaded = s.load(id)!!
        assertThat(loaded.strokeLog.entries).containsExactlyElementsIn(original.strokeLog.entries).inOrder()
    }

    @Test
    fun `a drawing with no log writes no log file`() = runTest {
        store().save(Drawing.createKidMode(12, 8), id)
        assertThat(strokesFile.exists()).isFalse()
    }

    @Test
    fun `clearing the log removes the old file, so it cannot come back on reload`() = runTest {
        // A cleared drawing reloaded with its old log would carry strokes that
        // no longer exist in the pixels.
        val s = store()
        val d = drawingWithLog()
        s.save(d, id)
        assertThat(strokesFile.exists()).isTrue()

        d.strokeLog.clear()
        s.save(d, id)

        assertThat(strokesFile.exists()).isFalse()
        assertThat(s.load(id)!!.strokeLog.isEmpty).isTrue()
    }

    @Test
    fun `a drawing saved before the log existed opens with an empty log`() = runTest {
        // The common case: every drawing on the tablet today.
        val s = store()
        s.save(Drawing.createKidMode(12, 8), id)
        val loaded = s.load(id)
        assertThat(loaded).isNotNull()
        assertThat(loaded!!.strokeLog.isEmpty).isTrue()
    }

    @Test
    fun `a damaged log costs the geometry, never the picture`() = runTest {
        val s = store()
        val d = drawingWithLog()
        d.writePixels(d.layerOf(LayerRole.LINE), IntArray(12 * 8) { 0xFF000000.toInt() })
        s.save(d, id)
        strokesFile.writeText("{\"version\":1,\"entries\":[{\"kind\":")

        val loaded = s.load(id)
        assertThat(loaded).isNotNull()
        assertThat(loaded!!.strokeLog.isEmpty).isTrue()
        // The pixels are what matters and they are intact.
        assertThat(loaded.readPixels(loaded.layerOf(LayerRole.LINE)).all { it == 0xFF000000.toInt() }).isTrue()
    }

    // ---- completeness: may a log stand in for the pixels? --------------------

    private fun inkedLegacyDrawing(): Drawing = Drawing.createKidMode(12, 8).also {
        it.writePixels(it.layerOf(LayerRole.LINE), IntArray(12 * 8) { i -> if (i % 4 == 0) 0xFF000000.toInt() else 0 })
    }

    @Test
    fun `a drawing with line pixels and no log file loads as incomplete`() = runTest {
        // Every drawing on the tablet from before the log existed.
        val s = store()
        s.save(inkedLegacyDrawing(), id)
        assertThat(s.load(id)!!.strokeLog.complete).isFalse()
    }

    @Test
    fun `a blank drawing with no log file loads as complete`() = runTest {
        val s = store()
        s.save(Drawing.createKidMode(12, 8), id)
        assertThat(s.load(id)!!.strokeLog.complete).isTrue()
    }

    @Test
    fun `one new stroke on a legacy drawing does not make its log trustworthy`() = runTest {
        // The case the flag exists for. The log now has an entry, looks like any
        // other, and describes one stroke of a picture that has many. Rebuilding
        // the layer from it would erase the rest.
        val s = store()
        s.save(inkedLegacyDrawing(), id)
        val loaded = s.load(id)!!
        loaded.strokeLog.add(
            StrokeEntry(StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 6f, 1f, floatArrayOf(1f, 1f, 0.5f, 5f, 5f, 0.5f)),
        )
        s.save(loaded, id)

        val again = s.load(id)!!
        assertThat(again.strokeLog.entries).hasSize(1)
        assertThat(again.strokeLog.complete).isFalse()
    }

    @Test
    fun `a complete log stays complete through a save and a load`() = runTest {
        val s = store()
        s.save(drawingWithLog(), id)
        assertThat(s.load(id)!!.strokeLog.complete).isTrue()
    }

    @Test
    fun `a damaged log on an inked drawing is incomplete, never complete`() = runTest {
        val s = store()
        val d = inkedLegacyDrawing()
        d.strokeLog = StrokeLog(listOf(
            StrokeEntry(StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 6f, 1f, floatArrayOf(1f, 1f, 0.5f)),
        ))
        s.save(d, id)
        strokesFile.writeText("{\"version\":1,\"complete\":tr")

        assertThat(s.load(id)!!.strokeLog.complete).isFalse()
    }

    @Test
    fun `a log saved by the first version, before completeness existed, is refused`() = runTest {
        // No "complete" key: it cannot say whether it began blank, so it does not
        // get to claim it did. The drawing keeps its pixels and loses only the
        // geometry, and the load rule then decides from the layer.
        val s = store()
        s.save(inkedLegacyDrawing(), id)
        strokesFile.writeText("{\"version\":1,\"entries\":[]}")

        assertThat(s.load(id)!!.strokeLog.complete).isFalse()
    }
}
