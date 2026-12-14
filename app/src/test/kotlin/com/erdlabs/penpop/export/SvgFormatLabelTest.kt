// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.erdlabs.penpop.R
import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the export dialog promises has to be what the exporter writes.
 *
 * History: the SVG entry once called itself a "scalable vector file" while the
 * exporter wrapped a PNG in an `<image>` — the label was the defect. Since #20
 * the LINE layer of a drawing with a usable stroke log really is vector paths,
 * so the wording may say so — but only conditionally, because a drawing made
 * before the log existed, or one recoloured by area, still exports its lines as
 * a picture. This test ties the claim to both halves, in both languages, so it
 * cannot drift either way.
 */
@RunWith(RobolectricTestRunner::class)
class SvgFormatLabelTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun drawingWithAStroke(): Drawing {
        val d = Drawing.createKidMode(16, 16)
        val log = StrokeLog(
            listOf(
                StrokeEntry(
                    StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 3f, 1f,
                    floatArrayOf(2f, 2f, 0.5f, 12f, 12f, 0.5f),
                ),
            ),
        )
        StrokeRecording.replayInto(d.layerOf(LayerRole.LINE), log)
        d.strokeLog = log
        return d
    }

    @Test
    fun a_drawing_with_a_stroke_log_exports_its_lines_as_paths_and_only_the_paint_as_a_picture() {
        val svg = DrawingExporter.generateSvg(drawingWithAStroke())

        // The premise of the wording below. Not an empty drawing: an empty log is
        // complete too, emits no <path>, and would pass while proving nothing.
        assertThat(svg).contains("<path")
        assertThat(svg.split("<image").size - 1).isEqualTo(1)
    }

    @Test
    fun a_legacy_drawing_still_exports_its_lines_as_a_picture() {
        val d = drawingWithAStroke().also { it.strokeLog = StrokeLog(complete = false) }
        val svg = DrawingExporter.generateSvg(d)

        assertThat(svg).doesNotContain("<path")
        assertThat(svg.split("<image").size - 1).isEqualTo(2)
    }

    @Test
    fun the_svg_subtitle_promises_vector_lines_only_conditionally() {
        // English "where the drawing allows it"; German "wo die Zeichnung es zulässt".
        val subtitle = context.getString(R.string.export_format_svg_subtitle)
        assertThat(subtitle.lowercase()).contains("vector")
        assertThat(subtitle).contains("where")
        // The title still makes no vector claim of its own.
        assertThat(context.getString(R.string.export_format_svg).lowercase()).doesNotContain("vector")
    }

    @Test
    @Config(qualifiers = "de")
    fun the_german_svg_subtitle_promises_vector_lines_only_conditionally() {
        val subtitle = context.getString(R.string.export_format_svg_subtitle)
        assertThat(subtitle).contains("Vektor")
        assertThat(subtitle).contains("wo ")
        assertThat(context.getString(R.string.export_format_svg).lowercase()).doesNotContain("vektor")
    }

    @Test
    fun the_svg_labels_say_what_the_format_actually_keeps() {
        // Not only "does not lie" but "says something useful": both languages
        // name the layers, which is the reason the format is offered at all.
        val en = context.getString(R.string.export_format_svg) +
            " " + context.getString(R.string.export_format_svg_subtitle)
        assertThat(en.lowercase()).contains("layer")
    }
}
