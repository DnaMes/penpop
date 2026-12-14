// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class CapsuleOutlineTest {

    private val W = 240
    private val H = 160

    @Test
    fun `round capsule uses half the segment width as its radius`() {
        val path = CapsuleOutline.pathData(listOf(Segment(10f, 20f, 30f, 20f, 8f, 1f)), false)

        assertThat(path).isEqualTo("M 10 24 L 30 24 A 4 4 0 0 0 30 16 L 10 16 A 4 4 0 0 0 10 24 Z")
    }

    @Test
    fun `zero length round segment is a circle`() {
        val path = CapsuleOutline.pathData(listOf(Segment(10f, 20f, 10f, 20f, 8f, 1f)), false)

        assertThat(path).isEqualTo("M 6 20 A 4 4 0 1 0 14 20 A 4 4 0 1 0 6 20 Z")
    }

    @Test
    fun `square capsule extends the rectangle by its radius`() {
        val path = CapsuleOutline.pathData(listOf(Segment(10f, 20f, 30f, 20f, 8f, 1f)), true)

        assertThat(path).isEqualTo("M 6 24 L 34 24 L 34 16 L 6 16 Z")
    }

    @Test
    fun `all capsule subpaths have the same winding`() {
        val segments = listOf(
            Segment(20f, 30f, 80f, 35f, 8f, 1f),
            Segment(80f, 35f, 70f, 90f, 12f, 1f),
            Segment(70f, 90f, 10f, 40f, 6f, 1f),
            Segment(50f, 50f, 50f, 50f, 9f, 1f),
        )

        for (square in listOf(false, true)) {
            val path = CapsuleOutline.pathData(segments, square)
            val subpaths = path.split(" Z").filter { it.isNotBlank() }.map { "$it Z" }
            assertThat(subpaths).hasSize(segments.size)
            // The chord polygon fixes the direction of the straight sides ...
            val signs = subpaths.filter { !it.contains(" A ") || segments.size > 0 }
                .mapIndexed { i, sp -> if (segments[i].x0 == segments[i].x1 && segments[i].y0 == segments[i].y1) 0 else windingSign(sp) }
                .filter { it != 0 }
            assertThat(signs.toSet()).hasSize(1)
            // ... and every arc has to turn the same way, or a cap bulges inwards.
            val sweeps = path.split(' ').withIndex().filter { it.value == "A" }.map { (i, _) -> path.split(' ')[i + 5] }
            assertThat(sweeps.toSet().size).isAtMost(1)
        }
    }

    @Test
    fun `outline follows the replayed pen and fountain pen silhouette`() {
        for (brush in listOf(BrushType.PEN, BrushType.FOUNTAIN_PEN)) {
            for (seed in 0 until 4) {
                val iou = silhouetteIou(entry(brush, seed))
                println("$brush seed=$seed capsule IoU=$iou")
                assertThat(iou).isAtLeast(0.95)
            }
        }
    }

    @Test
    fun `pencil and charcoal oracle values are reported`() {
        for (brush in listOf(BrushType.PENCIL, BrushType.CHARCOAL)) {
            for (seed in 0 until 4) {
                val iou = silhouetteIou(entry(brush, seed))
                println("$brush seed=$seed capsule IoU=$iou")
                assertThat(iou).isGreaterThan(0.5)
            }
        }
    }

    @Test
    fun `the emitted path data, filled non-zero, covers the replayed silhouette`() {
        for (brush in listOf(BrushType.PEN, BrushType.FOUNTAIN_PEN)) {
            for (seed in 0 until 4) {
                val entry = entry(brush, seed)
                val data = CapsuleOutline.pathData(StrokeSegments.of(entry), brush == BrushType.FOUNTAIN_PEN)
                val filled = fillPathData(data)
                val replay = StrokeRecording.replayToPixels(StrokeLog(listOf(entry)), W, H)
                val expected = BooleanArray(replay.size) { replay[it] ushr 24 != 0 }
                val iou = iou(expected, filled)
                println("$brush seed=$seed emitted path IoU=$iou")
                assertThat(iou).isAtLeast(0.95)
            }
        }
    }

    /**
     * Fills SVG path data — only the commands [CapsuleOutline] writes: M, L, A, Z,
     * with every arc a half circle — with real Skia and the non-zero rule, and
     * returns which pixels got any alpha.
     */
    private fun fillPathData(data: String): BooleanArray {
        val path = Path().apply { fillType = Path.FillType.WINDING }
        val t = data.split(' ')
        var i = 0
        var cx = 0f
        var cy = 0f
        while (i < t.size) {
            when (t[i]) {
                "M" -> { cx = t[i + 1].toFloat(); cy = t[i + 2].toFloat(); path.moveTo(cx, cy); i += 3 }
                "L" -> { cx = t[i + 1].toFloat(); cy = t[i + 2].toFloat(); path.lineTo(cx, cy); i += 3 }
                "A" -> {
                    val r = t[i + 1].toFloat()
                    val sweep = t[i + 5].toInt()
                    val x = t[i + 6].toFloat()
                    val y = t[i + 7].toFloat()
                    val mx = (cx + x) / 2f
                    val my = (cy + y) / 2f
                    // Both ends of a half circle are 2r apart; the centre is their midpoint.
                    assertThat(hypot(x - cx, y - cy)).isWithin(0.05f).of(2f * r)
                    val start = Math.toDegrees(kotlin.math.atan2((cy - my).toDouble(), (cx - mx).toDouble())).toFloat()
                    path.arcTo(RectF(mx - r, my - r, mx + r, my + r), start, if (sweep == 1) 180f else -180f)
                    cx = x; cy = y; i += 8
                }
                "Z" -> { path.close(); i++ }
                else -> error("unexpected token ${t[i]}")
            }
        }
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.BLACK })
        val px = IntArray(W * H)
        bitmap.getPixels(px, 0, W, 0, 0, W, H)
        bitmap.recycle()
        return BooleanArray(px.size) { px[it] ushr 24 != 0 }
    }

    private fun silhouetteIou(entry: StrokeEntry): Double {
        val brush = BrushType.valueOf(entry.tool)
        val segments = StrokeSegments.of(entry)
        val replay = StrokeRecording.replayToPixels(StrokeLog(listOf(entry)), W, H)
        val expected = BooleanArray(replay.size) { replay[it] ushr 24 != 0 }
        val analytic = BooleanArray(replay.size)
        // Skia gives a pixel some alpha as soon as the shape touches it, so the
        // analytic side asks the same question: is any of 3x3 sub-samples inside?
        val offsets = floatArrayOf(1f / 6f, 0.5f, 5f / 6f)
        for (y in 0 until H) for (x in 0 until W) {
            analytic[y * W + x] = offsets.any { oy ->
                offsets.any { ox ->
                    segments.any {
                        if (brush == BrushType.FOUNTAIN_PEN) insideSquareCapsule(it, x + ox, y + oy)
                        else distanceToSegment(it, x + ox, y + oy) <= it.width / 2f
                    }
                }
            }
        }
        return iou(expected, analytic)
    }

    /** A wandering stroke with a pressure ramp and a hairpin, so turns and joins are exercised. */
    private fun entry(brush: BrushType, seed: Int): StrokeEntry {
        val n = 36
        val pts = FloatArray(n * 3)
        for (i in 0 until n) {
            val t = i / (n - 1f)
            pts[i * 3] = 20f + t * 190f
            pts[i * 3 + 1] = 80f + (35f + seed * 4f) * sin(t * (6f + seed)) 
            pts[i * 3 + 2] = (0.1f + 0.9f * abs(sin(t * (3f + seed)))).coerceIn(0f, 1f)
        }
        return StrokeEntry(StrokeEntryKind.STROKE, brush.name, Color.BLACK, 9f, 1f, pts)
    }

    private fun distanceToSegment(segment: Segment, x: Float, y: Float): Float {
        val dx = segment.x1 - segment.x0
        val dy = segment.y1 - segment.y0
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0f) 0f else ((x - segment.x0) * dx + (y - segment.y0) * dy) / lengthSquared
        val clamped = t.coerceIn(0f, 1f)
        return hypot(x - (segment.x0 + clamped * dx), y - (segment.y0 + clamped * dy))
    }

    private fun insideSquareCapsule(segment: Segment, x: Float, y: Float): Boolean {
        val dx = segment.x1 - segment.x0
        val dy = segment.y1 - segment.y0
        val length = hypot(dx, dy)
        val r = segment.width / 2f
        if (length == 0f) return abs(x - segment.x0) <= r && abs(y - segment.y0) <= r
        val ux = dx / length
        val uy = dy / length
        val px = x - (segment.x0 - ux * r)
        val py = y - (segment.y0 - uy * r)
        val along = px * ux + py * uy
        return along >= 0f && along <= length + 2f * r && abs(px * -uy + py * ux) <= r
    }

    private fun iou(a: BooleanArray, b: BooleanArray): Double {
        var intersection = 0
        var union = 0
        for (i in a.indices) {
            if (a[i] && b[i]) intersection++
            if (a[i] || b[i]) union++
        }
        return intersection.toDouble() / union
    }

    private fun windingSign(path: String): Int {
        val tokens = path.trim().split(' ').filter { it.isNotBlank() }
        val points = ArrayList<Pair<Float, Float>>()
        var i = 0
        while (i < tokens.size) {
            when (tokens[i]) {
                "M", "L" -> {
                    points += tokens[i + 1].toFloat() to tokens[i + 2].toFloat()
                    i += 3
                }
                "A" -> {
                    // A rx ry rotation large-arc sweep x y
                    i += 8
                    points += tokens[i - 2].toFloat() to tokens[i - 1].toFloat()
                }
                "Z" -> i++
                else -> i++
            }
        }
        var area = 0f
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            area += a.first * b.second - b.first * a.second
        }
        return if (area >= 0f) 1 else -1
    }
}
