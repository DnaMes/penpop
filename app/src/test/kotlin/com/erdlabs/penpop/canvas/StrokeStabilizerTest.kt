// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StrokeStabilizerTest {

    @Test
    fun `stabilizer with zero level preserves exact raw coordinates`() {
        val stabilizer = StrokeStabilizer(stabilizationLevel = 0.0f)
        val p0 = stabilizer.start(10f, 20f)
        assertThat(p0.x).isEqualTo(10f)
        assertThat(p0.y).isEqualTo(20f)

        val p1 = stabilizer.sample(35f, 45f)
        assertThat(p1.x).isEqualTo(35f)
        assertThat(p1.y).isEqualTo(45f)

        val finish = stabilizer.finish(50f, 60f)
        assertThat(finish).hasSize(1)
        assertThat(finish[0].x).isEqualTo(50f)
        assertThat(finish[0].y).isEqualTo(60f)
    }

    @Test
    fun `stabilizer smooths simulated high-frequency hand tremors along a line`() {
        val stabilizer = StrokeStabilizer(stabilizationLevel = 0.6f)
        stabilizer.start(0f, 100f)

        var totalRawOscillation = 0f
        var totalSmoothedOscillation = 0f

        var prevRawY = 100f
        var prevSmoothedY = 100f

        // Simulate drawing a horizontal line across x=10..200 with 8 Hz hand tremor (+/- 12px wobble)
        for (i in 1..20) {
            val x = i * 10f
            val tremor = sin(i * 1.5f) * 12f
            val rawY = 100f + tremor

            val smoothed = stabilizer.sample(x, rawY)

            totalRawOscillation += abs(rawY - prevRawY)
            totalSmoothedOscillation += abs(smoothed.y - prevSmoothedY)

            prevRawY = rawY
            prevSmoothedY = smoothed.y
        }

        // Smoothed total vertical oscillation should be substantially lower than raw tremor
        assertThat(totalSmoothedOscillation).isLessThan(totalRawOscillation * 0.70f)
    }

    @Test
    fun `higher stabilization level produces smoother curve than lower level`() {
        val lowStabilizer = StrokeStabilizer(stabilizationLevel = 0.2f)
        val highStabilizer = StrokeStabilizer(stabilizationLevel = 0.8f)

        lowStabilizer.start(0f, 50f)
        highStabilizer.start(0f, 50f)

        var lowOscillation = 0f
        var highOscillation = 0f
        var prevLowY = 50f
        var prevHighY = 50f

        for (i in 1..15) {
            val x = i * 10f
            val wobble = (if (i % 2 == 0) 10f else -10f)
            val rawY = 50f + wobble

            val low = lowStabilizer.sample(x, rawY)
            val high = highStabilizer.sample(x, rawY)

            lowOscillation += abs(low.y - prevLowY)
            highOscillation += abs(high.y - prevHighY)

            prevLowY = low.y
            prevHighY = high.y
        }

        assertThat(highOscillation).isLessThan(lowOscillation)
    }

    @Test
    fun `finish catches up to the final physical contact point on lift`() {
        val stabilizer = StrokeStabilizer(stabilizationLevel = 0.7f)
        stabilizer.start(10f, 10f)
        stabilizer.sample(50f, 50f)
        stabilizer.sample(100f, 100f)

        val catchup = stabilizer.finish(150f, 150f)
        assertThat(catchup.isNotEmpty()).isTrue()
        val finalPoint = catchup.last()
        assertThat(finalPoint.x).isEqualTo(150f)
        assertThat(finalPoint.y).isEqualTo(150f)
    }

    @Test
    fun `wet stroke with stabilization renders smoothly and maintains tip tracking`() {
        val s = WetStroke().apply {
            width = 8f
            colour = Color.BLACK
            stabilizationLevel = 0.6f
        }

        s.start(10f, 10f)
        for (i in 1..10) {
            s.moveTo(i * 15f, 10f + sin(i.toFloat()) * 5f)
        }
        s.finish(160f, 10f)

        val points = s.pointsSnapshot()
        assertThat(points.size).isAtLeast(10)
        assertThat(points.last().x).isEqualTo(160f)
        assertThat(points.last().y).isEqualTo(10f)
    }
}
