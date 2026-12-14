// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Locale
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class VectorLineWriterTest {
    private val width = 240
    private val height = 160

    @Test
    fun `stroke only log writes one path and no mask`() {
        val output = write(StrokeLog(listOf(stroke(linePoints()))))
        assertThat(countToken(output, "<path")).isEqualTo(1)
        assertThat(output).doesNotContain("<mask")
    }

    @Test
    fun `erase masks only earlier nearby strokes and shares one mask`() {
        val erase = erase(floatArrayOf(100f, 70f, 1f, 100f, 90f, 1f))
        val log = StrokeLog(listOf(
            stroke(horizontal(20f, 180f, 80f)),
            stroke(horizontal(20f, 180f, 80f)),
            stroke(horizontal(20f, 180f, 12f)),
            erase,
            stroke(horizontal(20f, 180f, 80f)),
        ))
        val output = write(log)
        println("MASK FIXTURE: $output")
        assertThat(countToken(output, "<mask id=")).isEqualTo(1)
        assertThat(output).contains("<mask id=\"m1\" maskUnits=\"userSpaceOnUse\"")
        val elements = output.lines().filter { it.startsWith("    <path d=") }
        assertThat(elements).hasSize(4)
        assertThat(elements[0]).contains("mask=\"url(#m1)\"")
        assertThat(elements[1]).contains("mask=\"url(#m1)\"")
        assertThat(elements[2]).doesNotContain("mask=")
        assertThat(elements[3]).doesNotContain("mask=")
    }

    @Test
    fun `empty and erase only logs write nothing`() {
        assertThat(write(StrokeLog())).isEmpty()
        assertThat(write(StrokeLog(listOf(erase(linePoints()))))).isEmpty()
    }

    @Test
    fun `recolour and non finite points are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            write(StrokeLog(listOf(StrokeEntry(StrokeEntryKind.RECOLOUR, "RECOLOUR", 0, 1f, 1f, linePoints()))))
        }
        for (kind in listOf(StrokeEntryKind.STROKE, StrokeEntryKind.SHAPE)) {
            val entry = if (kind == StrokeEntryKind.STROKE) {
                StrokeEntry(kind, BrushType.PEN.name, BLACK, 6f, 1f, floatArrayOf(Float.NaN, 10f, 1f))
            } else {
                StrokeEntry(kind, "RECTANGLE", BLACK, 6f, 1f, floatArrayOf(10f, 10f, 1f, Float.POSITIVE_INFINITY, 20f, 1f), BrushType.PEN.name)
            }
            assertThrows(IllegalArgumentException::class.java) { write(StrokeLog(listOf(entry))) }
        }
    }

    @Test
    fun `numbers are locale independent`() {
        val log = StrokeLog(listOf(stroke(floatArrayOf(1.25f, 2.5f, 0.7f, 40.75f, 20.125f, 0.8f))))
        val us = withLocale(Locale.US) { write(log) }
        val germany = withLocale(Locale.GERMANY) { write(log) }
        assertThat(germany).isEqualTo(us)
        assertThat(us.substringAfter(" d=\"").substringBefore('"')).doesNotContain(",")
    }

    @Test
    fun `zero sided rectangle and circle become lines`() {
        for (tool in listOf("RECTANGLE", "CIRCLE", "TRIANGLE")) {
            val entry = StrokeEntry(StrokeEntryKind.SHAPE, tool, BLACK, 6f, 1f,
                floatArrayOf(20f, 40f, 1f, 20f, 110f, 1f), BrushType.PEN.name)
            val output = write(StrokeLog(listOf(entry)))
            assertThat(output).contains("<line")
            assertThat(output).doesNotContain("<$tool")
            assertThat(output).doesNotContain("<polygon")
            assertThat(output).doesNotContain("<rect")
            assertThat(output).doesNotContain("<ellipse")
        }
    }

    @Test
    fun `two hundred point stroke stays below size budget`() {
        val points = FloatArray(600) { i -> when (i % 3) { 0 -> (i / 3) * 0.8f; 1 -> 80f + (i / 3 % 5); else -> 0.8f } }
        val output = write(StrokeLog(listOf(stroke(points))))
        println("SIZE bytes per 200-point stroke: ${output.toByteArray(Charsets.UTF_8).size}")
        assertThat(output.toByteArray(Charsets.UTF_8).size).isLessThan(60_000)
    }

    @Test
    fun `all fixture svgs are accepted by xmllint`() {
        val fixtures = listOf(
            write(StrokeLog(listOf(stroke(linePoints())))),
            write(StrokeLog(listOf(stroke(horizontal(20f, 180f, 80f)), erase(linePoints())))),
            write(StrokeLog(listOf(shape("RECTANGLE", 20f, 30f, 90f, 80f)))),
        )
        for (fragment in fixtures) {
            val file = File.createTempFile("penpop-vector-", ".svg")
            try {
                file.writeText(wrap(fragment))
                val process = runCatching { ProcessBuilder("xmllint", "--noout", file.absolutePath).start() }.getOrNull()
                assumeTrue("xmllint missing: XML check SKIPPED", process != null)
                assertThat(process!!.waitFor()).isEqualTo(0)
            } finally { file.delete() }
        }
    }

    @Test
    fun `rsvg shapes match replay and erase ordering`() {
        RsvgOracle.requireAvailable()
        for (brush in BrushType.entries) {
            for (tool in listOf("LINE", "RECTANGLE", "CIRCLE", "TRIANGLE")) {
                val entry = shape(tool, 30f, 45f, 190f, 110f, brush)
                val log = StrokeLog(listOf(entry))
                val actual = RsvgOracle.render(wrap(write(log)), width, height)
                val metrics = compare(actual, StrokeRecording.replayToPixels(log, width, height))
                println("SHAPE $tool $brush ${metrics.iou} ${metrics.meanAlphaDelta} ${metrics.maxRgbDelta}")
                if (brush == BrushType.PEN || brush == BrushType.FOUNTAIN_PEN) {
                    assertThat(metrics.iou).isAtLeast(0.95)
                    assertThat(metrics.maxRgbDelta).isAtMost(2)
                } else {
                    // Frozen from the first run (IoU 0.50-0.64, delta up to 32.7): the blurred
                    // brushes' raster carries a soft halo the crisp SVG shape does not.
                    // Still 40 with the paper grain of pencil and charcoal (#24): the
                    // flat SVG is dimmed by the grain's mean tone (GrainTone).
                    assertThat(metrics.iou).isAtLeast(0.45)
                    assertThat(metrics.meanAlphaDelta).isAtMost(40.0)
                    assertThat(metrics.maxRgbDelta).isAtMost(2)
                }
            }
        }

        val eraseX = 120f
        val before = stroke(horizontal(30f, 210f, 80f, 30))
        val eraser = erase(floatArrayOf(eraseX, 50f, 1f, eraseX, 110f, 1f))
        val after = stroke(horizontal(30f, 210f, 80f, 30))
        val erasedLog = StrokeLog(listOf(before, eraser))
        val erasedSvg = RsvgOracle.render(wrap(write(erasedLog)), width, height)
        val replay = StrokeRecording.replayToPixels(erasedLog, width, height)
        // The stroke is ~10 px thick around y = 80, so only the centreline rows are solid.
        var erasedPixels = 0
        for (y in 70..90) {
            // Out to 6.4 px: the rubber is 10 px wide and widens itself by the 2 px
            // fringe on each side, so pixels 5..6.4 from the centre are erased too. A mask
            // without the fringe leaves them standing.
            for (x in (eraseX.toInt() - 7)..(eraseX.toInt() + 6)) {
                val index = y * width + x
                if (kotlin.math.abs(x + 0.5f - eraseX) <= 6.4f && (replay[index] ushr 24) == 0 && y in 78..82) {
                    erasedPixels++
                    assertThat(erasedSvg[index] ushr 24).isAtMost(8)
                }
            }
        }
        // Not vacuous: the replay really did clear the crossing, and the stroke is there beside it.
        assertThat(erasedPixels).isGreaterThan(20)
        for (y in 78..82) assertThat(erasedSvg[y * width + 60] ushr 24).isGreaterThan(100)
        val full = RsvgOracle.render(wrap(write(StrokeLog(listOf(before, eraser, after)))), width, height)
        for (y in 78..82) assertThat(full[y * width + eraseX.toInt()] ushr 24).isGreaterThan(100)
    }

    private fun write(log: StrokeLog): String = StringBuilder().also { VectorLineWriter.write(log, width, height, it) }.toString()
    private fun countToken(value: String, token: String): Int = value.windowed(token.length).count { it == token }
    private fun wrap(fragment: String) = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$width\" height=\"$height\" viewBox=\"0 0 $width $height\"><g>$fragment</g></svg>"
    private fun withLocale(locale: Locale, block: () -> String): String {
        val old = Locale.getDefault()
        Locale.setDefault(locale)
        return try { block() } finally { Locale.setDefault(old) }
    }
    private fun stroke(points: FloatArray, brush: BrushType = BrushType.PEN, width: Float = 8f) = StrokeEntry(StrokeEntryKind.STROKE, brush.name, BLACK, width, 1f, points)
    private fun erase(points: FloatArray) = StrokeEntry(StrokeEntryKind.ERASE, "ERASER", 0, 10f, 1f, points)
    private fun shape(tool: String, x0: Float, y0: Float, x1: Float, y1: Float, brush: BrushType = BrushType.PEN) = StrokeEntry(StrokeEntryKind.SHAPE, tool, BLACK, 6f, 0.8f, floatArrayOf(x0, y0, 1f, x1, y1, 1f), brush.name)
    private fun linePoints() = floatArrayOf(20f, 80f, 0.8f, 220f, 80f, 0.8f)
    private fun horizontal(x0: Float, x1: Float, y: Float, count: Int = 2): FloatArray = FloatArray(count * 3) { i -> when (i % 3) { 0 -> x0 + (x1 - x0) * (i / 3) / (count - 1); 1 -> y; else -> 0.8f } }
    companion object { private const val BLACK = 0xFF000000.toInt() }
}
