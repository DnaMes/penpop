// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import android.graphics.Bitmap
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DrawingTest {

    @Test
    fun `kid mode creates exactly two layers`() {
        val d = Drawing.createKidMode(width = 64, height = 64)
        assertThat(d.layers).hasSize(2)
    }

    @Test
    fun `kid mode puts PAINT below LINE`() {
        // Draw order is first-to-last, so PAINT must come first for colour to
        // sit underneath the outline. This is what makes fill non-destructive.
        val d = Drawing.createKidMode(64, 64)
        assertThat(d.layers[0].role).isEqualTo(LayerRole.PAINT)
        assertThat(d.layers[1].role).isEqualTo(LayerRole.LINE)
    }

    @Test
    fun `new layers start fully transparent`() {
        val d = Drawing.createKidMode(8, 8)
        for (layer in d.layers) {
            val pixels = d.readPixels(layer)
            assertThat(pixels.all { it == 0 }).isTrue()
        }
    }

    @Test
    fun `layers use ARGB_8888`() {
        val d = Drawing.createKidMode(8, 8)
        for (layer in d.layers) {
            assertThat(layer.bitmap.config).isEqualTo(Bitmap.Config.ARGB_8888)
        }
    }

    @Test
    fun `layerOf finds a layer by role`() {
        val d = Drawing.createKidMode(16, 16)
        assertThat(d.layerOf(LayerRole.LINE).role).isEqualTo(LayerRole.LINE)
        assertThat(d.layerOf(LayerRole.PAINT).role).isEqualTo(LayerRole.PAINT)
    }

    @Test
    fun `pixels round trip through read and write`() {
        val d = Drawing.createKidMode(4, 4)
        val layer = d.layerOf(LayerRole.PAINT)
        val pixels = IntArray(16) { 0xFF00FF00.toInt() }
        d.writePixels(layer, pixels)
        assertThat(d.readPixels(layer).toList()).isEqualTo(pixels.toList())
    }

    @Test
    fun `writing one layer leaves the other untouched`() {
        // The guarantee that makes filling safe: touching PAINT can never
        // damage the outline on LINE.
        val d = Drawing.createKidMode(4, 4)
        val lineBefore = d.readPixels(d.layerOf(LayerRole.LINE))
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(16) { 0xFFFF0000.toInt() })
        assertThat(d.readPixels(d.layerOf(LayerRole.LINE)).toList())
            .isEqualTo(lineBefore.toList())
    }

    @Test
    fun `writePixels rejects a wrong sized array`() {
        val d = Drawing.createKidMode(4, 4)
        val result = runCatching { d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(5)) }
        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun `rejects non positive dimensions`() {
        assertThat(runCatching { Drawing.createKidMode(0, 10) }.isFailure).isTrue()
        assertThat(runCatching { Drawing.createKidMode(10, -1) }.isFailure).isTrue()
    }

    @Test
    fun `expanding to a larger canvas grows every layer`() {
        val d = Drawing.createKidMode(100, 80)
        val grown = d.expandedTo(200, 80)

        assertThat(grown.width).isEqualTo(200)
        assertThat(grown.height).isEqualTo(80)
        assertThat(grown.layers).hasSize(2)
        for (layer in grown.layers) {
            assertThat(layer.width).isEqualTo(200)
            assertThat(layer.height).isEqualTo(80)
        }
    }

    @Test
    fun `expanding keeps the existing artwork bit exact at the same coordinates`() {
        // The reason this method copies instead of rescaling: resampling the
        // LINE layer would smear the antialiased edges the bucket fill's colour
        // tolerance is calibrated against.
        val d = Drawing.createKidMode(4, 4)
        val line = d.layerOf(LayerRole.LINE)
        line.bitmap.setPixel(1, 2, 0xFF123456.toInt())
        line.bitmap.setPixel(3, 3, 0xFFABCDEF.toInt())

        val grown = d.expandedTo(10, 4)
        val grownLine = grown.layerOf(LayerRole.LINE)

        assertThat(grownLine.bitmap.getPixel(1, 2)).isEqualTo(0xFF123456.toInt())
        assertThat(grownLine.bitmap.getPixel(3, 3)).isEqualTo(0xFFABCDEF.toInt())
    }

    @Test
    fun `the newly added area is blank`() {
        val d = Drawing.createKidMode(4, 4)
        d.layerOf(LayerRole.LINE).bitmap.eraseColor(0xFF000000.toInt())

        val grown = d.expandedTo(8, 4)

        // Inside the original area: still the old pixels.
        assertThat(grown.layerOf(LayerRole.LINE).bitmap.getPixel(0, 0))
            .isEqualTo(0xFF000000.toInt())
        // Outside it: transparent new paper.
        assertThat(grown.layerOf(LayerRole.LINE).bitmap.getPixel(6, 2)).isEqualTo(0)
    }

    @Test
    fun `a canvas that is already large enough is returned unchanged`() {
        val d = Drawing.createKidMode(100, 80)
        assertThat(d.expandedTo(100, 80)).isSameInstanceAs(d)
        assertThat(d.expandedTo(50, 40)).isSameInstanceAs(d)
    }

    @Test
    fun `a drawing saved beside the rail grows to fill the screen`() {
        // The concrete regression, with the numbers measured on the Lenovo: a
        // 2308x1600 drawing — the canvas width left over once the 74 dp rail
        // had taken its share — reopened on a 2560x1600 screen sat letterboxed
        // with dead bands either side, reported as "cut off left and right".
        val saved = Drawing.createKidMode(2308, 1600)
        val onScreen = saved.expandedTo(2560, 1600)

        assertThat(onScreen.width).isEqualTo(2560)
        assertThat(onScreen.height).isEqualTo(1600)
    }

    @Test
    fun `expanding preserves layer roles names and visibility`() {
        val d = Drawing.createKidMode(4, 4)
        d.layerOf(LayerRole.PAINT).visible = false
        d.layerOf(LayerRole.PAINT).opacity = 0.5f

        val grown = d.expandedTo(8, 8)

        assertThat(grown.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE).inOrder()
        assertThat(grown.layerOf(LayerRole.PAINT).visible).isFalse()
        assertThat(grown.layerOf(LayerRole.PAINT).opacity).isWithin(0.001f).of(0.5f)
        assertThat(grown.layerOf(LayerRole.LINE).name)
            .isEqualTo(d.layerOf(LayerRole.LINE).name)
    }

    // --- user layers (issue #37) ---

    @Test
    fun `a user layer goes on top, and below the TEXT layer when there is one`() {
        val d = Drawing.createKidMode(8, 8)
        val a = d.addUserLayer("A")!!
        assertThat(d.layers.last()).isSameInstanceAs(a)

        d.textLayer()
        val b = d.addUserLayer("B")!!
        assertThat(d.layers.map { it.role }).containsExactly(
            LayerRole.PAINT, LayerRole.LINE, LayerRole.USER, LayerRole.USER, LayerRole.TEXT,
        ).inOrder()
        assertThat(d.layers[3]).isSameInstanceAs(b)
    }

    @Test
    fun `the number of user layers is capped`() {
        val d = Drawing.createKidMode(8, 8)
        repeat(Drawing.MAX_USER_LAYERS) { assertThat(d.addUserLayer("L$it")).isNotNull() }
        assertThat(d.addUserLayer("one too many")).isNull()
        assertThat(d.userLayers()).hasSize(Drawing.MAX_USER_LAYERS)
    }

    @Test
    fun `a user layer moves past PAINT and LINE but not below the reference or above the TEXT layer`() {
        val d = Drawing.createKidMode(8, 8)
        d.setBackgroundReference(android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888))
        d.textLayer()
        val u = d.addUserLayer("U")!!
        // BACKGROUND, PAINT, LINE, USER, TEXT
        assertThat(d.moveUserLayer(u, up = true)).isFalse() // TEXT must stay on top
        assertThat(d.moveUserLayer(u, up = false)).isTrue()
        assertThat(d.moveUserLayer(u, up = false)).isTrue()
        assertThat(d.layers.map { it.role }).containsExactly(
            LayerRole.BACKGROUND, LayerRole.USER, LayerRole.PAINT, LayerRole.LINE, LayerRole.TEXT,
        ).inOrder()
        assertThat(d.moveUserLayer(u, up = false)).isFalse() // not under the reference image
    }

    @Test
    fun `only user layers can be removed`() {
        val d = Drawing.createKidMode(8, 8)
        val u = d.addUserLayer("U")!!
        assertThat(d.removeUserLayer(u)).isTrue()
        assertThat(d.userLayers()).isEmpty()
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            d.removeUserLayer(d.layerOf(LayerRole.LINE))
        }
    }
}
