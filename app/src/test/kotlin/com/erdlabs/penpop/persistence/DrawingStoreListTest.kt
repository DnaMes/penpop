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
import java.io.File

/**
 * Enumerating saved drawings, for the gallery.
 *
 * Listing has to be forgiving: a directory left behind by an interrupted first
 * save has no readable manifest, and one bad drawing must not make the whole
 * gallery fail to open.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DrawingStoreListTest {

    @get:Rule val temp = TemporaryFolder()

    private val red = 0xFFFF0000.toInt()

    private fun TestScope.store() =
        DrawingStore(temp.root, StandardTestDispatcher(testScheduler))

    private fun drawing(w: Int = 8, h: Int = 6): Drawing {
        val d = Drawing.createKidMode(w, h)
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(w * h) { red })
        return d
    }

    @Test
    fun `listing an empty store returns nothing and does not throw`() = runTest {
        assertThat(store().list()).isEmpty()
    }

    @Test
    fun `listing returns every saved drawing`() = runTest {
        val s = store()
        s.save(drawing(), "a")
        s.save(drawing(), "b")
        s.save(drawing(), "c")
        assertThat(s.list().map { it.id }).containsExactly("a", "b", "c")
    }

    @Test
    fun `the newest drawing comes first`() = runTest {
        val s = store()
        s.save(drawing(), "older")
        s.save(drawing(), "newer")
        // Timestamps can land in the same millisecond, so make the order real
        // rather than relying on the filesystem clock.
        File(temp.root, "older/manifest.json").setLastModified(1_000L)
        File(temp.root, "newer/manifest.json").setLastModified(9_000L)

        assertThat(s.list().map { it.id }).containsExactly("newer", "older").inOrder()
    }

    @Test
    fun `a directory without a manifest is skipped rather than failing`() = runTest {
        // Left behind by an interrupted first save.
        val s = store()
        s.save(drawing(), "good")
        File(temp.root, "halfwritten").mkdirs()

        assertThat(s.list().map { it.id }).containsExactly("good")
    }

    @Test
    fun `a drawing with a corrupt manifest is skipped rather than failing`() = runTest {
        // One damaged drawing must not stop the gallery from opening.
        val s = store()
        s.save(drawing(), "good")
        s.save(drawing(), "broken")
        File(temp.root, "broken/manifest.json").writeText("{ not json")

        assertThat(s.list().map { it.id }).containsExactly("good")
    }

    @Test
    fun `a loose file in the root is ignored`() = runTest {
        val s = store()
        s.save(drawing(), "good")
        File(temp.root, "stray.txt").writeText("hello")

        assertThat(s.list().map { it.id }).containsExactly("good")
    }

    @Test
    fun `newId does not collide when called in quick succession`() = runTest {
        // A bare timestamp collides for two drawings made in the same
        // millisecond, and the second would overwrite the first.
        val ids = (1..200).map { DrawingStore.newId() }
        assertThat(ids.toSet()).hasSize(ids.size)
    }

    @Test
    fun `newId produces a filesystem-safe name`() = runTest {
        // The id becomes a directory name.
        for (id in (1..20).map { DrawingStore.newId() }) {
            assertThat(id).matches("[A-Za-z0-9_-]+")
        }
    }
}
