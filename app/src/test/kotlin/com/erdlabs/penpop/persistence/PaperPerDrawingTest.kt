// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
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

/**
 * A drawing keeps the paper it was made on (#14).
 *
 * Before this, the paper was one global preference: switching it to cream put
 * every picture already drawn onto cream paper the next time it was opened —
 * the picture changed underneath the person who drew it. The setting now
 * decides what a *new* drawing starts on, and nothing else.
 *
 * These go through the real store rather than asserting on the manifest alone,
 * because the defect this prevents lives in the round trip: a field that is
 * written but not read, or read but not applied, looks correct in isolation at
 * every single step.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PaperPerDrawingTest {

    @get:Rule val folder = TemporaryFolder()

    // Real IO on the test scheduler, so runTest waits for the write rather
    // than asserting against a file still being produced.
    private fun TestScope.store() = DrawingStore(folder.root, StandardTestDispatcher(testScheduler))

    private fun drawing(paper: Int) = Drawing.createKidMode(8, 6, paper)

    @Test
    fun `a saved drawing comes back on the paper it was made on`() = runTest {
        val store = store()
        val id = "d1"
        store.save(drawing(CREAM), id)

        assertThat(store.load(id)!!.paper).isEqualTo(CREAM)
    }

    @Test
    fun `two drawings on different paper do not affect each other`() = runTest {
        // The real shape of the bug: one global value meant the last one
        // written won for everybody.
        val store = store()
        store.save(drawing(CREAM), "cream")
        store.save(drawing(BLUE), "blue")

        assertThat(store.load("cream")!!.paper).isEqualTo(CREAM)
        assertThat(store.load("blue")!!.paper).isEqualTo(BLUE)
    }

    @Test
    fun `a drawing saved before the field existed loads as white`() = runTest {
        // Written by hand in the old format, because that is what is actually
        // sitting on the tablet: no `paper` key at all.
        val store = store()
        val id = "old"
        store.save(drawing(CREAM), id)
        val dir = folder.root.resolve(id)
        val manifest = dir.resolve("manifest.json")
        manifest.writeText(manifest.readText().replace(Regex("\\s*\"paper\":\\s*-?\\d+,"), ""))
        assertThat(manifest.readText()).doesNotContain("paper")

        assertThat(store.load(id)!!.paper).isEqualTo(Drawing.DEFAULT_PAPER)
    }

    @Test
    fun `a new drawing starts on the paper it was asked for`() {
        // The other half of #14: the setting still decides something, just
        // only for pictures that do not exist yet.
        assertThat(Drawing.createKidMode(8, 6, BLUE).paper).isEqualTo(BLUE)
    }

    @Test
    fun `a drawing created without a paper is white`() {
        // The counterpart, so the test above cannot pass against a default
        // that happens to be blue.
        assertThat(Drawing.createKidMode(8, 6).paper).isEqualTo(Drawing.DEFAULT_PAPER)
    }

    @Test
    fun `the pixels survive alongside the paper`() = runTest {
        // Paranoia with a reason: the paper is written into the same manifest
        // as the layer table, and a serialisation mistake there would take the
        // drawing with it. Assert the picture is still a picture.
        val store = store()
        val original = drawing(CREAM).apply {
            layerOf(LayerRole.LINE).bitmap.setPixel(1, 1, INK)
        }
        store.save(original, "d")

        val restored = store.load("d")!!
        assertThat(restored.paper).isEqualTo(CREAM)
        assertThat(restored.layerOf(LayerRole.LINE).bitmap.getPixel(1, 1)).isEqualTo(INK)
        assertThat(restored.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE).inOrder()
    }

    private companion object {
        /** Matches PaperColour.CREAM and .BLUE. */
        const val CREAM = 0xFFFDF6E3.toInt()
        const val BLUE = 0xFFEAF4FF.toInt()
        const val INK = 0xFF000000.toInt()
    }
}
