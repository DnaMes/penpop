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
 * Round-tripping a drawing to disk.
 *
 * Robolectric, because real `Bitmap` compression is the point — a stubbed
 * bitmap would let a broken save pass. Verified that Robolectric genuinely
 * encodes and decodes PNG: a 4x4 ARGB bitmap survives
 * `compress(PNG)` / `decodeByteArray` with its exact pixel value.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DrawingStoreTest {

    @get:Rule val temp = TemporaryFolder()

    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()
    private val id = "current"

    // Real IO on the test scheduler, so runTest actually waits for the write
    // instead of asserting against a file that is still being produced.
    private fun TestScope.store() = DrawingStore(temp.root, StandardTestDispatcher(testScheduler))

    /** A drawing with distinguishable content on each layer. */
    private fun drawing(w: Int = 12, h: Int = 8): Drawing {
        val d = Drawing.createKidMode(w, h)
        val paint = IntArray(w * h) { if (it % 3 == 0) red else 0 }
        val line = IntArray(w * h) { if (it % 5 == 0) blue else 0 }
        d.writePixels(d.layerOf(LayerRole.PAINT), paint)
        d.writePixels(d.layerOf(LayerRole.LINE), line)
        return d
    }

    @Test
    fun `a saved drawing loads back pixel-identical`() = runTest {
        val original = drawing()
        val s = store()
        s.save(original, id)
        val loaded = s.load(id)

        assertThat(loaded).isNotNull()
        assertThat(loaded!!.readPixels(loaded.layerOf(LayerRole.PAINT)).toList())
            .isEqualTo(original.readPixels(original.layerOf(LayerRole.PAINT)).toList())
        assertThat(loaded.readPixels(loaded.layerOf(LayerRole.LINE)).toList())
            .isEqualTo(original.readPixels(original.layerOf(LayerRole.LINE)).toList())
    }

    @Test
    fun `layer order survives the round trip`() = runTest {
        // PAINT below LINE is the non-destructive guarantee. If a reload
        // reordered the layers, colour would land on top of the outline.
        val s = store()
        s.save(drawing(), id)
        val loaded = s.load(id)!!
        assertThat(loaded.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE).inOrder()
    }

    @Test
    fun `a drawing with a TEXT layer keeps it, on top, pixel-identical`() = runTest {
        val original = drawing()
        val text = original.textLayer()
        original.writePixels(text, IntArray(12 * 8) { if (it % 7 == 0) red else 0 })
        val s = store()
        s.save(original, id)
        val loaded = s.load(id)!!

        assertThat(loaded.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE, LayerRole.TEXT).inOrder()
        assertThat(loaded.readPixels(loaded.layerOf(LayerRole.TEXT)).toList())
            .isEqualTo(original.readPixels(text).toList())
    }

    @Test
    fun `a drawing saved before TEXT existed still loads and gets the layer on its first word`() = runTest {
        val s = store()
        s.save(drawing(), id) // two layers, exactly what every older build wrote
        val loaded = s.load(id)!!

        assertThat(loaded.hasLayer(LayerRole.TEXT)).isFalse()
        assertThat(loaded.textLayer().role).isEqualTo(LayerRole.TEXT)
        assertThat(loaded.layers.last().role).isEqualTo(LayerRole.TEXT)
    }

    @Test
    fun `user layers keep their order, names, opacity and pixels, each in its own file`() = runTest {
        val original = drawing()
        val a = original.addUserLayer("Sky")!!
        val b = original.addUserLayer("Grass")!!.also { it.opacity = 0.5f; it.visible = false }
        original.writePixels(a, IntArray(12 * 8) { if (it % 2 == 0) red else 0 })
        original.writePixels(b, IntArray(12 * 8) { if (it % 3 == 1) blue else 0 })
        val s = store()
        s.save(original, id)
        assertThat(File(temp.root, "$id/USER.png").isFile).isTrue()
        assertThat(File(temp.root, "$id/USER_2.png").isFile).isTrue()

        val loaded = s.load(id)!!
        assertThat(loaded.layers.map { it.name }).containsExactly("Farbe", "Linien", "Sky", "Grass").inOrder()
        val (la, lb) = loaded.userLayers()
        assertThat(lb.opacity).isEqualTo(0.5f)
        assertThat(lb.visible).isFalse()
        assertThat(loaded.readPixels(la).toList()).isEqualTo(original.readPixels(a).toList())
        assertThat(loaded.readPixels(lb).toList()).isEqualTo(original.readPixels(b).toList())
    }

    @Test
    fun `deleting a user layer removes its file on the next save, and nothing else`() = runTest {
        val d = drawing()
        d.addUserLayer("One")
        val two = d.addUserLayer("Two")!!
        val s = store()
        s.save(d, id)
        assertThat(File(temp.root, "$id/USER_2.png").isFile).isTrue()

        d.removeUserLayer(two)
        s.save(d, id)

        assertThat(File(temp.root, "$id/USER_2.png").exists()).isFalse()
        assertThat(File(temp.root, "$id/USER.png").isFile).isTrue()
        assertThat(File(temp.root, "$id/PAINT.png").isFile).isTrue()
        assertThat(s.load(id)!!.userLayers()).hasSize(1)
    }

    @Test
    fun `canvas size survives the round trip`() = runTest {
        val s = store()
        s.save(drawing(w = 37, h = 21), id)
        val loaded = s.load(id)!!
        assertThat(loaded.width).isEqualTo(37)
        assertThat(loaded.height).isEqualTo(21)
    }

    @Test
    fun `loading an unknown id returns null`() = runTest {
        assertThat(store().load("never-saved")).isNull()
    }

    @Test
    fun `exists reports what has been saved`() = runTest {
        val s = store()
        assertThat(s.exists(id)).isFalse()
        s.save(drawing(), id)
        assertThat(s.exists(id)).isTrue()
    }

    @Test
    fun `a missing layer file yields null rather than throwing`() = runTest {
        val s = store()
        s.save(drawing(), id)
        File(temp.root, "$id/${LayerRole.LINE.name}.png").delete()
        assertThat(s.load(id)).isNull()
    }

    @Test
    fun `a truncated layer file yields null rather than throwing`() = runTest {
        val s = store()
        s.save(drawing(), id)
        val png = File(temp.root, "$id/${LayerRole.PAINT.name}.png")
        png.writeBytes(png.readBytes().copyOfRange(0, 12))
        assertThat(s.load(id)).isNull()
    }

    @Test
    fun `a corrupt manifest yields null rather than throwing`() = runTest {
        val s = store()
        s.save(drawing(), id)
        File(temp.root, "$id/manifest.json").writeText("{ this is not json")
        assertThat(s.load(id)).isNull()
    }

    @Test
    fun `saving twice over the same id overwrites cleanly`() = runTest {
        val s = store()
        s.save(drawing(w = 12, h = 8), id)
        val second = drawing(w = 6, h = 4)
        s.save(second, id)

        val loaded = s.load(id)!!
        assertThat(loaded.width).isEqualTo(6)
        assertThat(loaded.readPixels(loaded.layerOf(LayerRole.PAINT)).toList())
            .isEqualTo(second.readPixels(second.layerOf(LayerRole.PAINT)).toList())
    }

    @Test
    fun `no temp files survive a successful save`() = runTest {
        // The save writes to .tmp then renames, so an interrupted write cannot
        // corrupt the previous good state. Leftover .tmp files would mean the
        // rename step did not happen.
        val s = store()
        s.save(drawing(), id)
        val leftovers = File(temp.root, id).listFiles()?.filter { it.name.endsWith(".tmp") }
        assertThat(leftovers).isEmpty()
    }

    @Test
    fun `an interrupted save leaves the previous drawing loadable`() = runTest {
        // Simulates power loss during the second save: temp files exist but
        // were never renamed. The first drawing must still load.
        val s = store()
        val first = drawing(w = 12, h = 8)
        s.save(first, id)

        val dir = File(temp.root, id)
        File(dir, "manifest.json.tmp").writeText("half-written")
        File(dir, "${LayerRole.PAINT.name}.png.tmp").writeBytes(byteArrayOf(1, 2, 3))

        val loaded = s.load(id)
        assertThat(loaded).isNotNull()
        assertThat(loaded!!.readPixels(loaded.layerOf(LayerRole.PAINT)).toList())
            .isEqualTo(first.readPixels(first.layerOf(LayerRole.PAINT)).toList())
    }
}
