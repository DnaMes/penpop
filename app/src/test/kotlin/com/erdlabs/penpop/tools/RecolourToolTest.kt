// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Which layer a tap recolours, and that one tap is one undo step.
 */
@RunWith(RobolectricTestRunner::class)
class RecolourToolTest {

    private val black = 0xFF000000.toInt()
    private val red = 0xFFE53935.toInt()
    private val blue = 0xFF1E88E5.toInt()
    private val transparent = 0x00000000

    private fun drawing(): Drawing = Drawing.createKidMode(8, 8)

    private fun fill(d: Drawing, role: LayerRole, colour: Int, from: Int = 0, to: Int = 64) {
        val layer = d.layerOf(role)
        val pixels = d.readPixels(layer)
        for (i in from until to) pixels[i] = colour
        d.writePixels(layer, pixels)
    }

    private fun pixelsOf(d: Drawing, role: LayerRole) = d.readPixels(d.layerOf(role))

    @Test
    fun `tapping an outline recolours the line layer`() = runTest {
        val d = drawing()
        fill(d, LayerRole.LINE, black)
        fill(d, LayerRole.PAINT, blue)

        val result = RecolourTool().applyAt(d, docX = 4, docY = 4, replacementArgb = red, history = History())

        assertThat(result).isInstanceOf(RecolourResult.Recoloured::class.java)
        assertThat((result as RecolourResult.Recoloured).role).isEqualTo(LayerRole.LINE)
        assertThat(pixelsOf(d, LayerRole.LINE).toSet()).containsExactly(red)
        // The colour underneath is untouched: the child pointed at the line.
        assertThat(pixelsOf(d, LayerRole.PAINT).toSet()).containsExactly(blue)
    }

    @Test
    fun `tapping a filled area recolours the paint layer`() = runTest {
        val d = drawing()
        fill(d, LayerRole.PAINT, blue)

        val result = RecolourTool().applyAt(d, 4, 4, red, History())

        assertThat((result as RecolourResult.Recoloured).role).isEqualTo(LayerRole.PAINT)
        assertThat(pixelsOf(d, LayerRole.PAINT).toSet()).containsExactly(red)
    }

    @Test
    fun `tapping paper changes nothing`() = runTest {
        val d = drawing()
        val result = RecolourTool().applyAt(d, 4, 4, red, History())
        assertThat(result).isEqualTo(RecolourResult.NothingThere)
        assertThat(pixelsOf(d, LayerRole.PAINT).toSet()).containsExactly(transparent)
    }

    @Test
    fun `tapping outside the document reports out of bounds`() = runTest {
        val d = drawing()
        assertThat(RecolourTool().applyAt(d, 99, 0, red, History()))
            .isEqualTo(RecolourResult.OutOfBounds)
    }

    @Test
    fun `one tap is one undo step, and it restores the old colour`() = runTest {
        val d = drawing()
        fill(d, LayerRole.LINE, black)
        val history = History()

        RecolourTool().applyAt(d, 4, 4, red, history)
        assertThat(pixelsOf(d, LayerRole.LINE).toSet()).containsExactly(red)

        assertThat(history.canUndo).isTrue()
        history.undo()
        assertThat(pixelsOf(d, LayerRole.LINE).toSet()).containsExactly(black)
        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `only the tapped colour changes when a layer holds two`() = runTest {
        val d = drawing()
        fill(d, LayerRole.PAINT, blue, from = 0, to = 32)
        fill(d, LayerRole.PAINT, black, from = 32, to = 64)

        // Row 0 is blue; rows 4-7 are black.
        RecolourTool().applyAt(d, docX = 0, docY = 0, replacementArgb = red, history = History())

        val pixels = pixelsOf(d, LayerRole.PAINT)
        assertThat(pixels[0]).isEqualTo(red)
        assertThat(pixels[63]).isEqualTo(black)
    }

    @Test
    fun `a half-transparent line keeps its own alpha`() = runTest {
        val d = drawing()
        val soft = 0x80000000.toInt()
        fill(d, LayerRole.LINE, soft)

        RecolourTool().applyAt(d, 4, 4, red, History())

        val pixels = pixelsOf(d, LayerRole.LINE)
        assertThat(pixels[0] ushr 24).isEqualTo(0x80)

        // Within a channel or two, not exactly: an ARGB_8888 bitmap stores
        // premultiplied alpha, so writing a half-transparent pixel and reading
        // it back rounds. 0xE53935 comes back as 0xE53A36 at alpha 0x80. The
        // recolour tolerance is 24, comfortably above that drift, so a pixel
        // recoloured twice still matches the colour it was given.
        val channels = listOf(16, 8, 0)
        channels.forEach { shift ->
            val got = (pixels[0] shr shift) and 0xFF
            val want = (red shr shift) and 0xFF
            assertThat(got).isIn((want - 2)..(want + 2))
        }
    }

    @Test
    fun `tapping ink on a user layer recolours that layer, the topmost one with ink`() = runTest {
        val d = drawing()
        fill(d, LayerRole.LINE, black)
        val user = d.addUserLayer("U")!!
        val pixels = d.readPixels(user)
        for (i in 0 until 64) pixels[i] = blue
        d.writePixels(user, pixels)

        val result = RecolourTool().applyAt(d, 4, 4, red, History())

        assertThat((result as RecolourResult.Recoloured).role).isEqualTo(LayerRole.USER)
        assertThat(d.readPixels(user).toSet()).containsExactly(red)
        // The outline underneath is untouched.
        assertThat(pixelsOf(d, LayerRole.LINE).toSet()).containsExactly(black)
    }

    @Test
    fun `a hidden user layer is not what the tap points at`() = runTest {
        val d = drawing()
        fill(d, LayerRole.LINE, black)
        val user = d.addUserLayer("U")!!
        user.visible = false
        val pixels = d.readPixels(user)
        for (i in 0 until 64) pixels[i] = blue
        d.writePixels(user, pixels)

        val result = RecolourTool().applyAt(d, 4, 4, red, History())

        assertThat((result as RecolourResult.Recoloured).role).isEqualTo(LayerRole.LINE)
        assertThat(d.readPixels(user).toSet()).containsExactly(blue)
    }
}
