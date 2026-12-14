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
 * Gallery previews.
 *
 * A tile must never cost a full-size layer decode: at 2560x1490 two ARGB layers
 * are about 30 MB, so a grid of them would exhaust memory immediately.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ThumbnailTest {

    @get:Rule val temp = TemporaryFolder()

    private val red = 0xFFFF0000.toInt()
    private val id = "thumbed"

    private fun TestScope.store() =
        DrawingStore(temp.root, StandardTestDispatcher(testScheduler))

    private fun drawing(w: Int, h: Int): Drawing {
        val d = Drawing.createKidMode(w, h)
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(w * h) { red })
        return d
    }

    @Test
    fun `saving writes a thumbnail`() = runTest {
        val s = store()
        s.save(drawing(64, 48), id)
        assertThat(File(temp.root, "$id/thumb.png").isFile).isTrue()
    }

    @Test
    fun `a large drawing is scaled down`() = runTest {
        val s = store()
        s.save(drawing(2560, 1490), id)
        val thumb = s.loadThumbnail(id)

        assertThat(thumb).isNotNull()
        assertThat(maxOf(thumb!!.width, thumb.height))
            .isAtMost(DrawingStore.THUMB_MAX_PX)
    }

    @Test
    fun `a small drawing is not scaled up`() = runTest {
        // Enlarging a tiny drawing wastes memory and looks worse than the
        // original; the scale is capped at 1.
        val s = store()
        s.save(drawing(32, 24), id)
        val thumb = s.loadThumbnail(id)!!
        assertThat(thumb.width).isEqualTo(32)
        assertThat(thumb.height).isEqualTo(24)
    }

    @Test
    fun `the aspect ratio is preserved`() = runTest {
        val s = store()
        s.save(drawing(1000, 500), id)
        val thumb = s.loadThumbnail(id)!!
        assertThat(thumb.width.toFloat() / thumb.height).isWithin(0.05f).of(2f)
    }

    @Test
    fun `the thumbnail is opaque so it is visible on a light grid`() = runTest {
        // Layers are transparent. A thumbnail without paper under it would be
        // invisible in the gallery.
        val s = store()
        val d = Drawing.createKidMode(40, 30)   // both layers left empty
        s.save(d, id)

        val thumb = s.loadThumbnail(id)!!
        assertThat(thumb.getPixel(20, 15)).isEqualTo(0xFFFFFFFF.toInt())
    }

    @Test
    fun `the thumbnail shows what was drawn`() = runTest {
        val s = store()
        s.save(drawing(40, 30), id)   // PAINT filled red
        val thumb = s.loadThumbnail(id)!!
        assertThat(thumb.getPixel(20, 15)).isEqualTo(red)
    }

    @Test
    fun `an unknown id has no thumbnail`() = runTest {
        assertThat(store().loadThumbnail("never-saved")).isNull()
    }

    @Test
    fun `a corrupt thumbnail returns null rather than throwing`() = runTest {
        val s = store()
        s.save(drawing(64, 48), id)
        val f = File(temp.root, "$id/thumb.png")
        f.writeBytes(f.readBytes().copyOfRange(0, 10))
        assertThat(s.loadThumbnail(id)).isNull()
    }

    @Test
    fun `no thumbnail temp file survives a save`() = runTest {
        val s = store()
        s.save(drawing(64, 48), id)
        val leftovers = File(temp.root, id).listFiles()?.filter { it.name.endsWith(".tmp") }
        assertThat(leftovers).isEmpty()
    }
}
