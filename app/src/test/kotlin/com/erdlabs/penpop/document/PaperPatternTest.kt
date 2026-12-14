// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import com.erdlabs.penpop.export.DrawingExporter
import com.erdlabs.penpop.persistence.DrawingManifest
import com.erdlabs.penpop.persistence.DrawingStore
import com.erdlabs.penpop.persistence.LayerManifest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The printed rule on the paper (#48): its geometry, its persistence, its export. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PaperPatternTest {

    @get:Rule val folder = TemporaryFolder()

    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun `plain paper has no rule`() {
        val g = PaperPattern.NONE.geometry(1000, 1600)
        assertThat(g.segments).isEmpty()
        assertThat(g.dots).isEmpty()
    }

    @Test
    fun `every segment of every pattern lies on the page`() {
        for (p in PaperPattern.entries) {
            val g = p.geometry(1000, 1600)
            for (i in g.segments.indices) {
                // x, y, x, y: even indices run across the 1000 wide page, odd down the 1600 tall one.
                val limit = if (i % 2 == 0) 1000f else 1600f
                assertThat(g.segments[i]).isAtLeast(-0.01f)
                assertThat(g.segments[i]).isAtMost(limit + 0.01f)
            }
        }
    }

    @Test
    fun `lines are horizontal and a fixed count across the short side`() {
        val g = PaperPattern.LINES.geometry(1000, 1600)
        val step = 1000f / 18
        assertThat(g.segments.size % 4).isEqualTo(0)
        for (i in g.segments.indices step 4) assertThat(g.segments[i + 1]).isEqualTo(g.segments[i + 3])
        assertThat(g.segments[1]).isWithin(0.01f).of(step)
        // 1600 / (1000/18) = 28.8 -> 28 rules below the top edge
        assertThat(g.segments.size / 4).isEqualTo(28)
    }

    @Test
    fun `squares are lines in both directions, big squares are fewer than small`() {
        val small = PaperPattern.SQUARES.geometry(1000, 1600)
        val big = PaperPattern.BIG_SQUARES.geometry(1000, 1600)
        val vertical = (small.segments.indices step 4).count { small.segments[it] == small.segments[it + 2] }
        assertThat(vertical).isEqualTo(25)
        assertThat(big.segments.size).isLessThan(small.segments.size)
    }

    @Test
    fun `dots sit on the grid and nowhere else`() {
        val g = PaperPattern.DOTS.geometry(1000, 1600)
        val step = 1000f / 26
        assertThat(g.segments).isEmpty()
        assertThat(g.dots.size / 2).isEqualTo(25 * 41)
        assertThat(g.dots[0]).isWithin(0.01f).of(step)
        assertThat(g.dots[1]).isWithin(0.01f).of(step)
    }

    @Test
    fun `the triangle grid has rows and both diagonals, at sixty degrees`() {
        val g = PaperPattern.TRIANGLES.geometry(1000, 1000)
        val s = g.segments
        val diagonals = (s.indices step 4).filter { s[it] != s[it + 2] && s[it + 1] != s[it + 3] }
        assertThat(diagonals).isNotEmpty()
        // A clipped interior diagonal climbs sqrt(3) rows per column.
        val long = diagonals.map { kotlin.math.abs(s[it + 3] - s[it + 1]) / kotlin.math.abs(s[it + 2] - s[it]) }
        assertThat(long.maxOrNull()!!).isWithin(0.01f).of(1.7320508f)
        assertThat(diagonals.count { s[it + 2] > s[it] }).isGreaterThan(10)
        assertThat(diagonals.count { s[it + 2] < s[it] }).isGreaterThan(10)
    }

    @Test
    fun `the rule is a blend of the paper, lighter paper gets a darker rule`() {
        val rule = PaperPattern.ruleColour(white)
        assertThat(rule ushr 24).isEqualTo(0xFF)
        assertThat(rule and 0xFF).isLessThan(0xFF)
        assertThat(PaperPattern.ruleColour(0xFF101010.toInt()) and 0xFF).isGreaterThan(0x10)
    }

    @Test
    fun `an unknown name is plain paper`() {
        assertThat(PaperPattern.fromName(null)).isEqualTo(PaperPattern.NONE)
        assertThat(PaperPattern.fromName("WALLPAPER")).isEqualTo(PaperPattern.NONE)
        assertThat(PaperPattern.fromName("DOTS")).isEqualTo(PaperPattern.DOTS)
    }

    @Test
    fun `the manifest keeps the pattern, and a file without one reads as plain`() {
        val m = DrawingManifest(
            DrawingManifest.FORMAT_VERSION, 10, 10,
            listOf(LayerManifest(LayerRole.LINE, "Linien", true, 1f)),
            pattern = PaperPattern.SQUARES,
        )
        assertThat(DrawingManifest.fromJson(m.toJson())!!.pattern).isEqualTo(PaperPattern.SQUARES)
        val old = m.toJson().lines().filterNot { "pattern" in it }.joinToString("\n")
        assertThat(DrawingManifest.fromJson(old)!!.pattern).isEqualTo(PaperPattern.NONE)
    }

    @Test
    fun `a saved drawing comes back on the same pattern`() = runTest {
        val store = DrawingStore(folder.root, StandardTestDispatcher(testScheduler))
        store.save(Drawing.createKidMode(8, 6, white, PaperPattern.DOTS), "p1")
        assertThat(store.load("p1")!!.pattern).isEqualTo(PaperPattern.DOTS)
    }

    @Test
    fun `a png export carries the rule, and a transparent one does not`() {
        val drawing = Drawing.createKidMode(300, 300, white, PaperPattern.SQUARES)
        val px = IntArray(300 * 300)
        DrawingExporter.createFlattenedBitmap(drawing, true).getPixels(px, 0, 300, 0, 0, 300, 300)
        assertThat(px.toSet().size).isGreaterThan(1)
        assertThat(px[0]).isEqualTo(white)
        assertThat(px.toSet()).contains(PaperPattern.ruleColour(white))

        DrawingExporter.createFlattenedBitmap(drawing, false).getPixels(px, 0, 300, 0, 0, 300, 300)
        assertThat(px.toSet()).containsExactly(0)
    }

    @Test
    fun `an svg export draws the rule after the paper and before the layers`() {
        val svg = DrawingExporter.generateSvg(Drawing.createKidMode(300, 300, white, PaperPattern.DOTS), true)
        assertThat(svg.indexOf("paper-pattern")).isGreaterThan(svg.indexOf("<rect"))
        assertThat(svg.indexOf("paper-pattern")).isLessThan(svg.indexOf("id=\"Farbe\""))
        assertThat(DrawingExporter.generateSvg(Drawing.createKidMode(300, 300, white), true)).doesNotContain("paper-pattern")
        assertThat(DrawingExporter.generateSvg(Drawing.createKidMode(300, 300, white, PaperPattern.LINES), false))
            .doesNotContain("paper-pattern")
    }

    @Test
    fun `a gallery thumbnail is on the drawing's own paper, rule included`() = runTest {
        val cream = 0xFFFDF6E3.toInt()
        val store = DrawingStore(folder.root, StandardTestDispatcher(testScheduler))
        store.save(Drawing.createKidMode(300, 300, cream, PaperPattern.SQUARES), "t1")
        val thumb = store.loadThumbnail("t1")!!
        val px = IntArray(thumb.width * thumb.height)
        thumb.getPixels(px, 0, thumb.width, 0, 0, thumb.width, thumb.height)
        assertThat(px[0]).isEqualTo(cream)
        assertThat(px.toSet()).contains(PaperPattern.ruleColour(cream))
    }
}
