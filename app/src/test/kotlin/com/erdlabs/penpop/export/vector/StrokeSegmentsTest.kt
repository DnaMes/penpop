// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.erdlabs.penpop.canvas.PressureDynamics
import com.erdlabs.penpop.canvas.WetStroke
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class StrokeSegmentsTest {

    @Test
    fun `derives body tail and dot segments`() {
        val entry = stroke(
            points = floatArrayOf(
                0f, 0f, 0.5f,
                10f, 0f, 0.5f,
                20f, 0f, 1f,
            ),
            width = 8f,
        )

        val segments = StrokeSegments.of(entry)

        assertThat(segments.map { listOf(it.x0, it.y0, it.x1, it.y1) }).containsExactly(
            listOf(0f, 0f, 5f, 0f),
            listOf(5f, 0f, 12.5f, 0f),
            listOf(12.5f, 0f, 20f, 0f),
        ).inOrder()
        val dot = StrokeSegments.of(stroke(floatArrayOf(4f, 7f, 0.5f), width = 8f)).single()
        assertThat(dot.x0).isEqualTo(4f)
        assertThat(dot.y0).isEqualTo(7f)
        assertThat(dot.x1).isEqualTo(4f)
        assertThat(dot.y1).isEqualTo(7f)
    }

    @Test
    fun `clamps pressure before computing segment dynamics`() {
        val low = StrokeSegments.of(stroke(floatArrayOf(0f, 0f, 0f), width = 8f)).single()
        val clamped = StrokeSegments.of(stroke(floatArrayOf(0f, 0f, 0.05f), width = 8f)).single()

        assertThat(low.width).isWithin(1e-6f).of(clamped.width)
        assertThat(low.opacity).isWithin(1e-6f).of(clamped.opacity)
    }

    @Test
    fun `clamps pressure before it is averaged into a segment`() {
        // Clamping inside computeDynamicWidth is not enough: (0 + 1) / 2 and
        // (0.05 + 1) / 2 are different pressures, and WetStroke clamps first.
        val body = StrokeSegments.of(stroke(floatArrayOf(0f, 0f, 0f, 10f, 0f, 1f), width = 8f)).first()

        assertThat(body.width)
            .isWithin(1e-6f)
            .of(PressureDynamics.computeDynamicWidth(8f, (0.05f + 1f) / 2f, BrushType.PEN))
    }

    @Test
    fun `matches WetStroke render segments for seeded strokes`() {
        for (brush in listOf(BrushType.PEN, BrushType.FOUNTAIN_PEN)) {
            for (seed in 0 until 5) {
                val points = seededStroke(seed)
                val entry = stroke(points, brush = brush, width = 8f, opacity = 0.83f)
                val wet = WetStroke().apply {
                    stabilizationLevel = 0f
                    width = entry.width
                    opacity = entry.opacity
                    brushType = brush
                    pressureEnabled = true
                }
                wet.start(points[0], points[1], points[2])
                for (i in 1 until points.size / 3 - 1) {
                    val offset = i * 3
                    wet.moveTo(points[offset], points[offset + 1], points[offset + 2])
                }
                val last = points.size - 3
                wet.finish(points[last], points[last + 1], points[last + 2])

                val actual = wet.buildRenderSegments()
                val expected = StrokeSegments.of(entry)

                assertThat(expected).hasSize(actual.size)
                expected.zip(actual).forEach { (segment, render) ->
                    val approximate = render.path.approximate(0.05f)
                    val end = approximate.size - 3
                    assertThat(segment.x0).isWithin(1e-3f).of(approximate[1])
                    assertThat(segment.y0).isWithin(1e-3f).of(approximate[2])
                    assertThat(segment.x1).isWithin(1e-3f).of(approximate[end + 1])
                    assertThat(segment.y1).isWithin(1e-3f).of(approximate[end + 2])
                    assertThat(segment.width).isWithin(1e-6f).of(render.width)
                    assertThat(segment.opacity).isWithin(1e-6f).of(render.opacity)
                }
            }
        }
    }

    private fun stroke(
        points: FloatArray,
        brush: BrushType = BrushType.PEN,
        width: Float,
        opacity: Float = 1f,
    ) = StrokeEntry(
        kind = StrokeEntryKind.STROKE,
        tool = brush.name,
        colour = 0xFF000000.toInt(),
        width = width,
        opacity = opacity,
        points = points,
    )

    private fun seededStroke(seed: Int): FloatArray = FloatArray(18) { index ->
        when (index % 3) {
            0 -> index / 3 * 12f + seed
            1 -> 60f + 9f * sin(index / 3f + seed)
            else -> (0.1f + 0.17f * ((index / 3 + seed) % 5)).coerceAtMost(1f)
        }
    }
}
