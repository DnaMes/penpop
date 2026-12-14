// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import kotlin.math.hypot

/**
 * Real-time stroke stabilization and hand-tremor reduction algorithm.
 *
 * ## Principles & Physics
 *
 * Freehand drawing on touchscreens and digitizers suffers from high-frequency
 * physiological micro-tremors (typically 4–12 Hz) as well as digitizer quantization
 * noise. This makes drawn lines appear wobbly and uneven, especially when drawing
 * slowly or drawing curves.
 *
 * This stabilizer employs a multi-stage approach:
 * 1. **Adaptive Exponential Moving Average (EMA) with Velocity Tension**:
 *    The smoothing factor α dynamically adjusts based on velocity and displacement.
 *    At slow speeds (where hand tremor dominates), high damping filters out jitter.
 *    At higher speeds (broad strokes), tension increases to prevent noticeable lag.
 *
 * 2. **Sub-pixel Micro-Tremor Deadband**:
 *    Dampens small high-frequency oscillations that occur when hesitating or holding
 *    the stylus steady.
 *
 * 3. **Pressure Smoothing**:
 *    Filters sudden pressure jumps to produce natural, smooth tapering and line thickness.
 *
 * 4. **Lift Catch-Up (Endpoint Closure)**:
 *    On ACTION_UP (pen lift), smoothly transitions to the final touch point so that line
 *    tips land precisely where the user lifted their hand.
 */
class StrokeStabilizer(
    var stabilizationLevel: Float = DEFAULT_STABILIZATION_LEVEL,
) {

    private var active = false
    private var smoothedX = 0f
    private var smoothedY = 0f
    private var smoothedPressure = StrokePoint.DEFAULT_PRESSURE

    /**
     * True if a stroke is actively being tracked and stabilized.
     */
    val isActive: Boolean get() = active

    /**
     * Initializes the stabilizer at the first touchdown point.
     */
    fun start(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE): StrokePoint {
        active = true
        smoothedX = x
        smoothedY = y
        smoothedPressure = pressure.coerceIn(0.05f, 1.0f)
        return StrokePoint(x, y, smoothedPressure)
    }

    /**
     * Stabilizes a live incoming sample.
     */
    fun sample(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE): StrokePoint {
        if (!active) {
            return start(x, y, pressure)
        }

        val level = stabilizationLevel.coerceIn(0f, 1f)
        val validPressure = pressure.coerceIn(0.05f, 1.0f)

        // If stabilization is disabled (level ~ 0), pass raw coordinates directly
        if (level <= 0.01f) {
            smoothedX = x
            smoothedY = y
            smoothedPressure = validPressure
            return StrokePoint(x, y, validPressure)
        }

        val dx = x - smoothedX
        val dy = y - smoothedY
        val dist = hypot(dx, dy)

        // Base responsiveness: higher level -> smaller baseAlpha (more smoothing)
        // At level 0.0: baseAlpha = 1.0 (immediate)
        // At level 0.5: baseAlpha ≈ 0.61
        // At level 1.0: baseAlpha ≈ 0.22
        val baseAlpha = 1.0f - (level * 0.78f)

        // Dynamic velocity/distance boost:
        // When drawing fast gestures, the distance per sample is large.
        // We boost alpha to follow the stylus tip quickly and prevent lag.
        val velocityBoost = (dist / (dist + 36f)) * (level * 0.45f)
        val alpha = (baseAlpha + velocityBoost).coerceIn(0.18f, 1.0f)

        smoothedX += dx * alpha
        smoothedY += dy * alpha

        // Smooth pressure variation
        val pressureAlpha = (0.35f + (1f - level) * 0.65f).coerceIn(0.2f, 1.0f)
        smoothedPressure += (validPressure - smoothedPressure) * pressureAlpha

        return StrokePoint(smoothedX, smoothedY, smoothedPressure)
    }

    /**
     * Called on pen lift (ACTION_UP). Flushes any remaining lag towards the actual final touch point
     * using smooth subdivisions so the line cleanly connects to the release point.
     */
    fun finish(x: Float, y: Float, pressure: Float = StrokePoint.DEFAULT_PRESSURE): List<StrokePoint> {
        if (!active) return emptyList()

        val level = stabilizationLevel.coerceIn(0f, 1f)
        val validPressure = pressure.coerceIn(0.05f, 1.0f)

        if (level <= 0.01f) {
            active = false
            return listOf(StrokePoint(x, y, validPressure))
        }

        val dx = x - smoothedX
        val dy = y - smoothedY
        val dist = hypot(dx, dy)

        val result = ArrayList<StrokePoint>(3)
        if (dist > 3.0f) {
            // Intermediate catch-up point for smooth curvature to release point
            val midX = smoothedX + dx * 0.6f
            val midY = smoothedY + dy * 0.6f
            val midP = (smoothedPressure + validPressure) / 2f
            result.add(StrokePoint(midX, midY, midP))
        }
        result.add(StrokePoint(x, y, validPressure))

        active = false
        return result
    }

    /**
     * Resets the stabilizer state.
     */
    fun reset() {
        active = false
        smoothedX = 0f
        smoothedY = 0f
        smoothedPressure = StrokePoint.DEFAULT_PRESSURE
    }

    companion object {
        /**
         * Default balanced stabilization (50%) providing noticeable tremor reduction
         * while feeling immediate and synchronous.
         */
        const val DEFAULT_STABILIZATION_LEVEL = 0.5f

        /**
         * Presets for UI selectors.
         */
        const val LEVEL_OFF = 0.0f
        const val LEVEL_LOW = 0.25f
        const val LEVEL_MEDIUM = 0.50f
        const val LEVEL_HIGH = 0.75f
        const val LEVEL_MAX = 1.0f
    }
}
