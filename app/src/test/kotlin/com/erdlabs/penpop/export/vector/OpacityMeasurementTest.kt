// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.tools.BrushType
import kotlin.math.sin
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OpacityMeasurementTest {
    @Test fun `measure opacity rules`() {
        RsvgOracle.requireAvailable()
        for (brush in BrushType.values()) for (spacing in floatArrayOf(2f, 14f)) for (pressure in floatArrayOf(0.3f, 0.6f, 1f)) {
            val points = FloatArray(30 * 3)
            for (i in 0 until 30) {
                points[i * 3] = 20f + i * spacing
                points[i * 3 + 1] = 100f + sin(i / 3f) * 25f
                points[i * 3 + 2] = pressure
            }
            val entry = StrokeEntry(StrokeEntryKind.STROKE, brush.name, 0xff000000.toInt(), 8f, 1f, points)
            val replay = StrokeRecording.replayToPixels(StrokeLog(listOf(entry)), 320, 200)
            val segments = StrokeSegments.of(entry)
            val path = CapsuleOutline.pathData(segments, brush == BrushType.FOUNTAIN_PEN)
            for ((name, opacity) in listOf("plain" to StrokeOpacity.plainMean(segments) * GrainTone.of(brush), "overlap" to StrokeOpacity.overlapCorrected(segments) * GrainTone.of(brush))) {
                val rendered = RsvgOracle.render(strokeSvg(320, 200, path, entry.colour, opacity), 320, 200)
                val metrics = compare(rendered, replay)
                println("MEASURE $brush $spacing $pressure $name ${metrics.iou} ${metrics.meanAlphaDelta} ${metrics.maxRgbDelta}")
                if (name == "overlap") assertWithinFrozenBounds(brush, spacing, pressure, metrics)
            }
        }
    }

    /**
     * Frozen from the first measurement (2026-09-25, worst cases: hard-edged 20.4
     * alpha levels of 255 and IoU 0.977; blurred 36.9 levels and IoU 0.55), with
     * headroom for rounding only. The blurred brushes have a much lower alpha>0
     * IoU by design: their raster carries a soft halo the crisp SVG outline
     * does not, so what is frozen for them is "the same place", not "the same
     * edge".
     *
     * Unchanged at 40 after pencil and charcoal gained a paper grain (#24,
     * 2026-10-05). The exported SVG stays flat, but it is dimmed by the grain's
     * mean tone (GrainTone), so the line sits at the same overall tone as the
     * raster: measured worst 36.1 (pencil) and 36.3 (charcoal), against 64.7
     * for charcoal without the dimming. What is lost is the speckle, nothing else.
     */
    private fun assertWithinFrozenBounds(brush: BrushType, spacing: Float, pressure: Float, m: Metrics) {
        val hard = brush == BrushType.PEN || brush == BrushType.FOUNTAIN_PEN
        val where = "$brush spacing=$spacing pressure=$pressure"
        assertWithMessage("IoU $where").that(m.iou).isAtLeast(if (hard) 0.95 else 0.50)
        assertWithMessage("mean alpha delta $where").that(m.meanAlphaDelta).isAtMost(if (hard) 22.0 else 40.0)
        assertWithMessage("max RGB delta $where").that(m.maxRgbDelta).isAtMost(2)
    }
}
