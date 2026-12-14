// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.export.DrawingExporter
import com.erdlabs.penpop.export.ExportFormat
import com.erdlabs.penpop.export.ExportOptions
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
import java.io.FileOutputStream

/**
 * Exporting a drawing as one flat PNG or SVG vector file, for gallery saving, sharing or printing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExportTest {

    @get:Rule val temp = TemporaryFolder()

    private val red = 0xFFFF0000.toInt()
    private val black = 0xFF000000.toInt()
    private val id = "exported"

    private fun TestScope.store() =
        DrawingStore(temp.root, StandardTestDispatcher(testScheduler))

    private fun drawing(w: Int = 20, h: Int = 16): Drawing {
        val d = Drawing.createKidMode(w, h)
        // Colour on PAINT, an outline pixel on LINE, so a flatten that drops
        // or reorders a layer is visible.
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(w * h) { red })
        val line = IntArray(w * h)
        line[0] = black
        d.writePixels(d.layerOf(LayerRole.LINE), line)
        return d
    }

    @Test
    fun `export writes a png of the drawing's size`() = runTest {
        val out = File(temp.root, "out.png")
        store().export(drawing(20, 16), out)

        assertThat(out.isFile).isTrue()
        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)
        assertThat(decoded).isNotNull()
        assertThat(decoded.width).isEqualTo(20)
        assertThat(decoded.height).isEqualTo(16)
    }

    @Test
    fun `the export is opaque, with white paper behind the layers`() = runTest {
        // Layers are transparent. Exported without paper, the picture would be
        // invisible in anything that shows transparency as white-on-white or
        // as a checkerboard.
        val d = Drawing.createKidMode(8, 8)   // both layers empty
        val out = File(temp.root, "blank.png")
        store().export(d, out)

        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)!!
        assertThat(decoded.getPixel(4, 4)).isEqualTo(0xFFFFFFFF.toInt())
    }

    @Test
    fun `painted colour survives the flatten`() = runTest {
        val out = File(temp.root, "painted.png")
        store().export(drawing(), out)

        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)!!
        assertThat(decoded.getPixel(10, 8)).isEqualTo(red)
    }

    @Test
    fun `the outline stays on top of the colour`() = runTest {
        // LINE composites above PAINT. If the order were reversed the outline
        // would vanish under the fill — the exact failure the layer model
        // exists to prevent, and it must not reappear at export time.
        val out = File(temp.root, "ordered.png")
        store().export(drawing(), out)

        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)!!
        assertThat(decoded.getPixel(0, 0)).isEqualTo(black)
    }

    @Test
    fun `an invisible layer is left out`() = runTest {
        val d = drawing()
        d.layerOf(LayerRole.PAINT).visible = false
        val out = File(temp.root, "hidden.png")
        store().export(d, out)

        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)!!
        // Paper shows through where the hidden colour would have been.
        assertThat(decoded.getPixel(10, 8)).isEqualTo(0xFFFFFFFF.toInt())
    }

    @Test
    fun `export overwrites an existing file`() = runTest {
        val out = File(temp.root, "twice.png")
        out.writeText("stale content")
        store().export(drawing(), out)

        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)
        assertThat(decoded).isNotNull()
    }

    @Test
    fun `export creates the parent directory if it is missing`() = runTest {
        val out = File(File(temp.root, "nested/deeper"), "out.png")
        store().export(drawing(), out)
        assertThat(out.isFile).isTrue()
    }

    @Test
    fun `drawing exporter creates valid svg with correct viewBox and layer tags`() {
        val d = drawing(100, 80)
        val svg = DrawingExporter.generateSvg(d, includeWhiteBackground = true)

        assertThat(svg).contains("""<svg xmlns="http://www.w3.org/2000/svg"""")
        assertThat(svg).contains("""viewBox="0 0 100 80"""")
        assertThat(svg).contains("""<rect width="100%" height="100%" fill="#ffffff" />""")
        assertThat(svg).contains("""<g id="Farbe"""")
        assertThat(svg).contains("""<g id="Linien"""")
        assertThat(svg).contains("""xlink:href="data:image/png;base64,""")
    }

    @Test
    fun `drawing exporter creates svg without white background when option disabled`() {
        val d = drawing(50, 50)
        val svg = DrawingExporter.generateSvg(d, includeWhiteBackground = false)

        assertThat(svg).doesNotContain("""fill="#ffffff"""")
    }

    @Test
    fun `drawing exporter writes png stream correctly`() {
        val d = drawing(32, 32)
        val out = File(temp.root, "exporter_out.png")
        FileOutputStream(out).use { stream ->
            DrawingExporter.writeToStream(d, ExportOptions(ExportFormat.PNG, true), stream)
        }
        assertThat(out.isFile).isTrue()
        val decoded = android.graphics.BitmapFactory.decodeFile(out.path)
        assertThat(decoded).isNotNull()
        assertThat(decoded.width).isEqualTo(32)
        assertThat(decoded.height).isEqualTo(32)
    }

    @Test
    fun `drawing exporter writes svg stream correctly`() {
        val d = drawing(40, 30)
        val out = File(temp.root, "exporter_out.svg")
        FileOutputStream(out).use { stream ->
            DrawingExporter.writeToStream(d, ExportOptions(ExportFormat.SVG, true), stream)
        }
        assertThat(out.isFile).isTrue()
        val content = out.readText()
        assertThat(content).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        assertThat(content).contains("</svg>")
    }
}

