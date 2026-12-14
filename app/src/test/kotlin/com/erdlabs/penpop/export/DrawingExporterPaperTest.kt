// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import android.graphics.Color
import com.erdlabs.penpop.document.Drawing
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The exported picture has to be the one on the screen.
 *
 * The paper colour was a setting the app stored, offered in the settings
 * screen, and then ignored in all three places that decide what paper looks
 * like: the canvas background, the eraser, and here. The exporter burned an
 * opaque white ground into every PNG and an `#ffffff` rect into every SVG, so
 * a child drawing on cream paper exported a picture they had not drawn.
 *
 * There was no exporter test at all before this one, which is how a hardcoded
 * constant survived in a file whose entire job is colour.
 */
@RunWith(RobolectricTestRunner::class)
class DrawingExporterPaperTest {

    @Test
    fun a_png_export_uses_the_paper_colour_it_was_given() {
        val bitmap = DrawingExporter.createFlattenedBitmap(
            drawing = Drawing.createKidMode(WIDTH, HEIGHT),
            includeWhiteBackground = true,
            paperColour = CREAM,
        )

        // Every pixel: the drawing is empty, so the whole page is paper.
        val pixels = IntArray(WIDTH * HEIGHT)
        bitmap.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        assertThat(pixels.toSet()).containsExactly(CREAM)
    }

    @Test
    fun a_png_export_still_defaults_to_white() {
        // The counterpart. Without it the test above would pass against an
        // exporter that ignored the argument and happened to be cream.
        val bitmap = DrawingExporter.createFlattenedBitmap(
            drawing = Drawing.createKidMode(WIDTH, HEIGHT),
            includeWhiteBackground = true,
        )

        val pixels = IntArray(WIDTH * HEIGHT)
        bitmap.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        assertThat(pixels.toSet()).containsExactly(Color.WHITE)
    }

    @Test
    fun a_transparent_export_ignores_the_paper_colour_entirely() {
        // "No background" must mean no background, not "cream instead of
        // white" — the whole point of the switch is a cut-out picture.
        val bitmap = DrawingExporter.createFlattenedBitmap(
            drawing = Drawing.createKidMode(WIDTH, HEIGHT),
            includeWhiteBackground = false,
            paperColour = CREAM,
        )

        val pixels = IntArray(WIDTH * HEIGHT)
        bitmap.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        assertThat(pixels.toSet()).containsExactly(0)
    }

    @Test
    fun an_svg_export_paints_its_background_rect_in_the_paper_colour() {
        val svg = DrawingExporter.generateSvg(
            drawing = Drawing.createKidMode(WIDTH, HEIGHT),
            includeWhiteBackground = true,
            paperColour = CREAM,
        )

        // Six hex digits, no alpha: SVG fill takes RGB here.
        assertThat(svg).contains("""fill="#fdf6e3"""")
        assertThat(svg).doesNotContain("""fill="#ffffff"""")
    }

    private companion object {
        const val WIDTH = 8
        const val HEIGHT = 6

        /** Matches PaperColour.CREAM. */
        const val CREAM = 0xFFFDF6E3.toInt()
    }
}
