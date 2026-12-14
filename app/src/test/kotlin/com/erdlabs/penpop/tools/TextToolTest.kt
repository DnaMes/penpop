// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import android.graphics.Color
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Typed words land in the TEXT layer above the pen, undo as one step, and never throw.
 *
 * Asserts *that* pixels landed in the right layer and region, never the exact
 * glyph shapes: font metrics and typeface resolution differ between the JVM and
 * a device, and pinning glyphs here would only pin Robolectric's fonts.
 */
@RunWith(RobolectricTestRunner::class)
class TextToolTest {

    private val w = 400
    private val h = 200
    private val black = Color.BLACK

    private fun drawing() = Drawing.createKidMode(w, h)

    private fun pixels(d: Drawing, role: LayerRole): IntArray {
        val out = IntArray(w * h)
        // A drawing has no TEXT layer until a word is written.
        d.layerOfOrNull(role)?.bitmap?.getPixels(out, 0, w, 0, 0, w, h)
        return out
    }

    private fun inked(px: IntArray) = px.count { Color.alpha(it) != 0 }

    @Test
    fun `committing text writes pixels to TEXT and none to PAINT or LINE`() {
        val d = drawing()
        val rect = TextTool.applyAt(d, 40f, 100f, "Anna", 48f, black, History())

        assertThat(rect).isNotNull()
        assertThat(inked(pixels(d, LayerRole.TEXT))).isGreaterThan(50)
        assertThat(inked(pixels(d, LayerRole.PAINT))).isEqualTo(0)
        assertThat(inked(pixels(d, LayerRole.LINE))).isEqualTo(0)
    }

    @Test
    fun `the text sits on its baseline, above the point that was tapped`() {
        val d = drawing()
        TextTool.applyAt(d, 40f, 100f, "Hi", 48f, black, History())

        val px = pixels(d, LayerRole.TEXT)
        val aboveBaseline = (0 until 100).any { y -> (40 until 120).any { x -> Color.alpha(px[y * w + x]) != 0 } }
        val wellBelowBaseline = (130 until h).any { y -> (0 until w).any { x -> Color.alpha(px[y * w + x]) != 0 } }
        assertThat(aboveBaseline).isTrue()
        assertThat(wellBelowBaseline).isFalse()
    }

    @Test
    fun `undo restores TEXT exactly and redo reapplies it`() {
        val d = drawing()
        val history = History()
        val before = pixels(d, LayerRole.TEXT)

        TextTool.applyAt(d, 40f, 100f, "Anna", 48f, black, history)
        val after = pixels(d, LayerRole.TEXT)
        assertThat(after).isNotEqualTo(before)

        assertThat(history.undo()).isTrue()
        assertThat(pixels(d, LayerRole.TEXT)).isEqualTo(before)

        assertThat(history.redo()).isTrue()
        assertThat(pixels(d, LayerRole.TEXT)).isEqualTo(after)
    }

    @Test
    fun `one commit is one history step`() {
        val d = drawing()
        val history = History()
        TextTool.applyAt(d, 40f, 100f, "Anna", 48f, black, history)

        assertThat(history.undo()).isTrue()
        assertThat(history.undo()).isFalse()
    }

    @Test
    fun `text that runs past the right edge is clipped and does not throw`() {
        val d = drawing()
        val rect = TextTool.applyAt(d, 380f, 100f, "A very long line of text", 48f, black, History())

        assertThat(rect).isNotNull()
        assertThat(rect!!.right).isAtMost(w)
        assertThat(inked(pixels(d, LayerRole.TEXT))).isGreaterThan(0)
    }

    @Test
    fun `text wholly outside the drawing changes nothing and records nothing`() {
        val d = drawing()
        val history = History()
        val before = pixels(d, LayerRole.TEXT)

        assertThat(TextTool.applyAt(d, -900f, 100f, "Anna", 48f, black, history)).isNull()
        assertThat(TextTool.applyAt(d, 40f, 5000f, "Anna", 48f, black, history)).isNull()

        assertThat(pixels(d, LayerRole.TEXT)).isEqualTo(before)
        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `an empty or blank string records nothing`() {
        val d = drawing()
        val history = History()

        assertThat(TextTool.applyAt(d, 40f, 100f, "", 48f, black, history)).isNull()
        assertThat(TextTool.applyAt(d, 40f, 100f, "   ", 48f, black, history)).isNull()

        assertThat(inked(pixels(d, LayerRole.TEXT))).isEqualTo(0)
        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `a colour with alpha under 255 is honoured`() {
        val d = drawing()
        val translucent = Color.argb(100, 200, 0, 0)
        TextTool.applyAt(d, 40f, 100f, "Anna", 48f, translucent, History())

        val opaque = pixels(d, LayerRole.TEXT).count { Color.alpha(it) > 200 }
        val faint = pixels(d, LayerRole.TEXT).count { Color.alpha(it) in 1..140 }
        assertThat(opaque).isEqualTo(0)
        assertThat(faint).isGreaterThan(20)
    }

    @Test
    fun `the four sizes are strictly increasing and the smallest is legible`() {
        val sizes = TextSize.entries.map { it.dp }
        assertThat(sizes).isInStrictOrder()
        assertThat(sizes.first()).isAtLeast(20f)
        assertThat(TextSize.entries).hasSize(4)
    }

    @Test
    fun `a second line is drawn below the first, sharing its left edge`() {
        val one = drawing()
        TextTool.applyAt(one, 40f, 100f, "Anna", 48f, black, History())
        val two = drawing()
        TextTool.applyAt(two, 40f, 100f, "Anna\nAnna", 48f, black, History())

        // Twice the ink, give or take antialiasing of the second copy.
        val single = inked(pixels(one, LayerRole.TEXT))
        val double = inked(pixels(two, LayerRole.TEXT))
        assertThat(double).isGreaterThan((single * 1.8f).toInt())

        // And the second line starts at the same left edge as the first.
        val px = pixels(two, LayerRole.TEXT)
        fun firstInkedColumn(rows: IntRange): Int? =
            (0 until w).firstOrNull { x -> rows.any { y -> Color.alpha(px[y * w + x]) != 0 } }
        val spacing = TextTool.lineSpacingPx(48f).toInt()
        assertThat(firstInkedColumn(60..100)).isEqualTo(firstInkedColumn((60 + spacing)..(100 + spacing)))
    }

    @Test
    fun `the region grows by one line spacing per extra line`() {
        val one = drawing()
        val single = TextTool.applyAt(one, 40f, 100f, "Anna", 48f, black, History())!!
        val two = drawing()
        val double = TextTool.applyAt(two, 40f, 100f, "Anna\nAnna", 48f, black, History())!!

        val spacing = TextTool.lineSpacingPx(48f)
        assertThat((double.height() - single.height()).toFloat()).isWithin(1.5f).of(spacing)
        // The top does not move: the anchor is the first line's baseline.
        assertThat(double.top).isEqualTo(single.top)
    }

    @Test
    fun `two lines are still one undo step`() {
        val d = drawing()
        val history = History()
        TextTool.applyAt(d, 40f, 100f, "Für\nMama", 48f, black, history)

        assertThat(history.canUndo).isTrue()
        history.undo()
        assertThat(inked(pixels(d, LayerRole.TEXT))).isEqualTo(0)
        assertThat(history.canUndo).isFalse()
    }

    @Test
    fun `trailing blank lines do not stretch the region over empty paper`() {
        val plain = drawing()
        val withoutBreaks = TextTool.applyAt(plain, 40f, 100f, "Anna", 48f, black, History())!!
        val padded = drawing()
        val withBreaks = TextTool.applyAt(padded, 40f, 100f, "Anna\n\n\n", 48f, black, History())!!

        assertThat(withBreaks.height()).isEqualTo(withoutBreaks.height())
    }

    @Test
    fun `a blank line between two lines is kept, because it was meant`() {
        // Smaller and higher than the other cases on purpose: three lines of
        // 48 px from a baseline at 100 run past the bottom of a 200 px fixture,
        // and a clipped region would measure the clip rather than the spacing.
        val size = 32f
        val d = drawing()
        val gapped = TextTool.applyAt(d, 40f, 40f, "Anna\n\nAnna", size, black, History())!!
        val spacing = TextTool.lineSpacingPx(size)

        val tight = drawing()
        val together = TextTool.applyAt(tight, 40f, 40f, "Anna\nAnna", size, black, History())!!
        assertThat((gapped.height() - together.height()).toFloat()).isWithin(1.5f).of(spacing)
    }

    @Test
    fun `the first word adds the TEXT layer above LINE and a drawing without one stays valid`() {
        val d = drawing()
        assertThat(d.hasLayer(LayerRole.TEXT)).isFalse()

        TextTool.applyAt(d, 40f, 100f, "Anna", 48f, black, History())

        val roles = d.layers.map { it.role }
        assertThat(roles).containsExactly(LayerRole.PAINT, LayerRole.LINE, LayerRole.TEXT).inOrder()
    }

    @Test
    fun `a word that changes nothing leaves no empty layer behind`() {
        val d = drawing()
        TextTool.applyAt(d, 40f, 5000f, "Anna", 48f, black, History())
        TextTool.applyAt(d, 40f, 100f, "   ", 48f, black, History())
        assertThat(d.hasLayer(LayerRole.TEXT)).isFalse()
    }

    @Test
    fun `a pen stroke on LINE does not cover a word`() {
        val d = drawing()
        TextTool.applyAt(d, 40f, 100f, "Anna", 48f, black, History())
        val inkX = (0 until w).first { x -> (0 until h).any { y -> Color.alpha(pixels(d, LayerRole.TEXT)[y * w + x]) != 0 } }
        val inkY = (0 until h).first { y -> Color.alpha(pixels(d, LayerRole.TEXT)[y * w + inkX]) != 0 }

        // Scribble red over the same pixel on LINE.
        d.layerOf(LayerRole.LINE).bitmap.setPixel(inkX, inkY, Color.RED)

        val top = d.layers.last { Color.alpha(it.bitmap.getPixel(inkX, inkY)) != 0 }
        assertThat(top.role).isEqualTo(LayerRole.TEXT)
    }
}
