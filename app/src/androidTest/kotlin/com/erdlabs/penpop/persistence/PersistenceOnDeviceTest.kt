// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Persistence against the **real Android runtime**, not the JVM.
 *
 * This exists because of a bug the 26 JVM unit tests could not catch: the
 * manifest parser used the regex `\{(.*?)}`, with an unescaped closing brace.
 * The JVM's regex engine accepts that; Android's ICU engine rejects it with a
 * `PatternSyntaxException`. Every unit test passed, and every drawing on the
 * tablet silently failed to restore.
 *
 * Anything whose behaviour can differ between the two runtimes — regex, text
 * encoding, image codecs, file system semantics — needs a test that actually
 * runs on a device.
 */
@RunWith(AndroidJUnit4::class)
class PersistenceOnDeviceTest {

    private lateinit var root: File
    private val id = "instrumented"
    private val blue = 0xFF1E88E5.toInt()
    private val black = 0xFF000000.toInt()

    @Before
    fun setUp() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(ctx.cacheDir, "persistence-test").apply {
            deleteRecursively()
            mkdirs()
        }
    }

    private fun drawing(w: Int = 40, h: Int = 24): Drawing {
        val d = Drawing.createKidMode(w, h)
        // Distinct content per layer, so a flattened or swapped restore shows up.
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(w * h) { if (it % 2 == 0) blue else 0 })
        d.writePixels(d.layerOf(LayerRole.LINE), IntArray(w * h) { if (it % 7 == 0) black else 0 })
        return d
    }

    @Test
    fun manifestParsesOnAndroidsRegexEngine() {
        // The exact failure that shipped: valid JSON, correct on the JVM,
        // PatternSyntaxException on device.
        val json = DrawingManifest(
            version = DrawingManifest.FORMAT_VERSION,
            width = 2560,
            height = 1490,
            layers = listOf(
                LayerManifest(LayerRole.PAINT, "Farbe", true, 1f),
                LayerManifest(LayerRole.LINE, "Linien", true, 1f),
            ),
        ).toJson()

        val parsed = DrawingManifest.fromJson(json)
        assertThat(parsed).isNotNull()
        assertThat(parsed!!.width).isEqualTo(2560)
        assertThat(parsed.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE).inOrder()
    }

    @Test
    fun aSavedDrawingLoadsBackOnDevice() = runBlocking {
        val store = DrawingStore(root)
        val original = drawing()
        store.save(original, id)

        val loaded = store.load(id)
        assertThat(loaded).isNotNull()
        assertThat(loaded!!.readPixels(loaded.layerOf(LayerRole.PAINT)).toList())
            .isEqualTo(original.readPixels(original.layerOf(LayerRole.PAINT)).toList())
        assertThat(loaded.readPixels(loaded.layerOf(LayerRole.LINE)).toList())
            .isEqualTo(original.readPixels(original.layerOf(LayerRole.LINE)).toList())
    }

    @Test
    fun layersComeBackSeparateNotFlattened() = runBlocking {
        // The whole point of storing layers as separate files: after a reload
        // filling must still be unable to damage the outline.
        val store = DrawingStore(root)
        store.save(drawing(), id)
        val loaded = store.load(id)!!

        assertThat(loaded.layers).hasSize(2)
        assertThat(loaded.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE).inOrder()

        val paint = loaded.readPixels(loaded.layerOf(LayerRole.PAINT))
        val line = loaded.readPixels(loaded.layerOf(LayerRole.LINE))
        assertThat(paint.toList()).isNotEqualTo(line.toList())
    }

    @Test
    fun aFullScreenSizedDrawingRoundTrips() = runBlocking {
        // The real canvas is screen-sized. Bitmap handling at 2560x1490 is a
        // different proposition from a 40x24 fixture.
        val store = DrawingStore(root)
        val big = drawing(w = 2560, h = 1490)
        store.save(big, id)

        val loaded = store.load(id)
        assertThat(loaded).isNotNull()
        assertThat(loaded!!.width).isEqualTo(2560)
        assertThat(loaded.height).isEqualTo(1490)
    }

    @Test
    fun restoredLayersAreWritable() = runBlocking {
        // BitmapFactory hands back an IMMUTABLE bitmap. The first fill or
        // stroke after a restore calls setPixels, which throws
        // IllegalStateException on one — the app crashed with exactly that.
        // Robolectric's bitmaps are writable either way, so only a real device
        // catches it.
        val store = DrawingStore(root)
        store.save(drawing(), id)
        val loaded = store.load(id)!!

        for (layer in loaded.layers) {
            assertThat(layer.bitmap.isMutable).isTrue()
        }

        // And prove it by actually writing, the way a fill does.
        val paint = loaded.layerOf(LayerRole.PAINT)
        val pixels = loaded.readPixels(paint)
        pixels.fill(blue)
        loaded.writePixels(paint, pixels)
        assertThat(loaded.readPixels(paint).all { it == blue }).isTrue()
    }

    @Test
    fun aRestoredDrawingCanBeFilledWithoutDamagingTheOutline() = runBlocking {
        // The end-to-end regression: colouring in a restored drawing must
        // still leave the LINE layer byte-identical.
        val store = DrawingStore(root)
        store.save(drawing(), id)
        val loaded = store.load(id)!!

        val lineBefore = loaded.readPixels(loaded.layerOf(LayerRole.LINE)).toList()
        val paint = loaded.layerOf(LayerRole.PAINT)
        loaded.writePixels(paint, IntArray(loaded.width * loaded.height) { blue })

        assertThat(loaded.readPixels(loaded.layerOf(LayerRole.LINE)).toList())
            .isEqualTo(lineBefore)
    }

    @Test
    fun aCorruptDrawingYieldsNullRatherThanCrashing() = runBlocking {
        val store = DrawingStore(root)
        store.save(drawing(), id)
        File(root, "$id/manifest.json").writeText("{ not json")
        assertThat(store.load(id)).isNull()
    }
}
