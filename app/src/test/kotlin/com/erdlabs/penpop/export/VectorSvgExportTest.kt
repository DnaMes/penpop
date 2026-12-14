// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.ui.exportSavedNotice
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The exporter's three-way choice, end to end: a drawing whose log may be
 * believed gets vector lines; every other drawing gets exactly the file it always
 * got. The golden file is that "always": captured from the commit before vector
 * export existed (be559ac), not from this code.
 */
@RunWith(RobolectricTestRunner::class)
class VectorSvgExportTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun stroke() = StrokeEntry(
        kind = StrokeEntryKind.STROKE,
        tool = "PEN",
        colour = 0xFF112233.toInt(),
        width = 6f,
        opacity = 1f,
        points = floatArrayOf(10f, 20f, 0.5f, 40f, 25f, 0.7f, 80f, 20f, 0.9f),
    )

    /** A drawing whose LINE layer is exactly what its log replays to. */
    private fun drawnWith(log: StrokeLog): Drawing {
        val d = Drawing.createKidMode(96, 48)
        StrokeRecording.replayInto(d.layerOf(LayerRole.LINE), log)
        d.strokeLog = log
        return d
    }

    private fun count(text: String, needle: String) = text.split(needle).size - 1

    @Test
    fun a_legacy_drawing_exports_byte_for_byte_what_it_always_did() {
        val d = Drawing.createKidMode(8, 8)
        val line = d.layerOf(LayerRole.LINE)
        for (i in 0 until 8) line.bitmap.setPixel(i, i, 0xFF112233.toInt())
        d.strokeLog = StrokeLog(complete = false)

        val export = DrawingExporter.generateSvgReport(d)

        val golden = javaClass.getResourceAsStream("/golden/legacy-drawing.svg")!!.readBytes().toString(Charsets.UTF_8)
        assertThat(export.svg).isEqualTo(golden)
        assertThat(export.lineMode).isEqualTo(LineMode.PICTURE_LEGACY)
    }

    @Test
    fun a_drawing_with_a_recorded_stroke_gets_vector_lines_and_a_picture_for_the_rest() {
        val d = drawnWith(StrokeLog(listOf(stroke())))

        val export = DrawingExporter.generateSvgReport(d)

        assertThat(export.lineMode).isEqualTo(LineMode.VECTOR)
        assertThat(count(export.svg, "<path")).isEqualTo(1)
        // Two layers, PAINT and LINE: only PAINT is still a picture.
        assertThat(count(export.svg, "<image")).isEqualTo(1)
        assertThat(export.svg).contains("Lines are vector paths")
    }

    @Test
    fun a_complete_but_empty_log_writes_an_empty_line_layer_not_a_picture() {
        val export = DrawingExporter.generateSvgReport(drawnWith(StrokeLog()))

        assertThat(export.lineMode).isEqualTo(LineMode.VECTOR)
        assertThat(count(export.svg, "<path")).isEqualTo(0)
        assertThat(count(export.svg, "<image")).isEqualTo(1)
    }

    @Test
    fun a_recolour_entry_keeps_the_lines_as_a_picture() {
        val recolour = StrokeEntry(StrokeEntryKind.RECOLOUR, "RECOLOUR", 0xFFFF0000.toInt(), 1f, 1f, floatArrayOf(5f, 5f, 1f))
        val d = Drawing.createKidMode(96, 48)
        d.strokeLog = StrokeLog(listOf(recolour))

        val export = DrawingExporter.generateSvgReport(d)

        assertThat(export.lineMode).isEqualTo(LineMode.PICTURE_RECOLOURED)
        assertThat(count(export.svg, "<path")).isEqualTo(0)
        assertThat(count(export.svg, "<image")).isEqualTo(2)
    }

    @Test
    fun a_number_the_writer_will_not_guess_at_falls_back_to_the_picture() {
        val broken = StrokeEntry(
            StrokeEntryKind.STROKE, "PEN", 0xFF000000.toInt(), 6f, 1f,
            floatArrayOf(10f, 10f, 0.5f, Float.NaN, 20f, 0.5f),
        )
        val d = Drawing.createKidMode(96, 48)
        d.strokeLog = StrokeLog(listOf(broken))

        // The gate is told the log is fine, so it is the writer that has to refuse.
        val export = DrawingExporter.generateSvgReport(d, lineDecision = { LineMode.VECTOR })

        assertThat(export.lineMode).isEqualTo(LineMode.PICTURE_UNVERIFIED)
        assertThat(count(export.svg, "<path")).isEqualTo(0)
        assertThat(count(export.svg, "<image")).isEqualTo(2)
    }

    @Test
    fun a_hidden_line_layer_is_not_exported_at_all() {
        val d = drawnWith(StrokeLog(listOf(stroke())))
        d.layerOf(LayerRole.LINE).visible = false

        val export = DrawingExporter.generateSvgReport(d)

        assertThat(export.lineMode).isNull()
        assertThat(count(export.svg, "<path")).isEqualTo(0)
    }

    @Test
    fun the_save_notice_names_what_was_written_in_english() {
        for (mode in listOf(null) + LineMode.values()) {
            val text = exportSavedNotice(context, ExportResult(null, null, "PenPop_1.svg", ExportFormat.SVG, mode))
            assertThat(text).contains("PenPop_1.svg")
        }
        val vector = exportSavedNotice(context, ExportResult(null, null, "a.svg", ExportFormat.SVG, LineMode.VECTOR))
        val legacy = exportSavedNotice(context, ExportResult(null, null, "a.svg", ExportFormat.SVG, LineMode.PICTURE_LEGACY))
        assertThat(vector).contains("vector")
        assertThat(legacy).contains("picture")
        assertThat(legacy).contains("older")
    }

    @Test
    @Config(qualifiers = "de")
    fun the_save_notice_names_what_was_written_in_german() {
        val vector = exportSavedNotice(context, ExportResult(null, null, "a.svg", ExportFormat.SVG, LineMode.VECTOR))
        val recoloured = exportSavedNotice(context, ExportResult(null, null, "a.svg", ExportFormat.SVG, LineMode.PICTURE_RECOLOURED))
        assertThat(vector).contains("Vektorlinien")
        assertThat(recoloured).contains("Bild")
        assertThat(recoloured).contains("flächig")
    }
}
