// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.erdlabs.penpop.tools.BrushType
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Represents a single sampled point along a drawing stroke, capturing its position and
 * stylus/touch pressure.
 */
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = DEFAULT_PRESSURE,
) {
    companion object {
        const val DEFAULT_PRESSURE = 0.5f
    }
}

/**
 * An individual segmented path step with interpolated dynamic brush width and opacity
 * calculated from stylus pressure dynamics.
 */
data class RenderSegment(
    val path: Path,
    val width: Float,
    val opacity: Float,
    val isDot: Boolean = false,
    val dotX: Float = 0f,
    val dotY: Float = 0f,
)

/**
 * Pressure-sensitive dynamics calculator.
 * Converts raw MotionEvent pressure (0..1) into scaled dynamic brush size and opacity.
 */
object PressureDynamics {

    /**
     * Calculates dynamic width based on base width, brush type, and stylus pressure.
     * When pressure is available (e.g. from active stylus / S-Pen / USI pen), light pressure
     * creates delicate thin strokes while heavy pressure produces thick bold marks.
     */
    fun computeDynamicWidth(
        baseWidth: Float,
        pressure: Float,
        brushType: BrushType,
    ): Float {
        val p = pressure.coerceIn(0.05f, 1.0f)
        return when (brushType) {
            BrushType.PEN -> {
                // Smooth progressive dynamic response (35% at lightest to 145% at full pressure)
                baseWidth * (0.35f + 1.10f * (p * p * 0.4f + p * 0.6f))
            }
            BrushType.PAINTBRUSH -> {
                // Bristles spread broadly under pressure (30% fine tip to 170% full sweep)
                baseWidth * (0.30f + 1.40f * (p * 0.7f + p * p * 0.3f))
            }
            BrushType.PENCIL -> {
                // Pencil tip varies from fine sketch to broad side stroke (40% to 130%)
                baseWidth * (0.40f + 0.90f * p)
            }
            BrushType.CHARCOAL -> {
                // Soft charcoal compresses heavily under pressure (50% to 150%)
                baseWidth * (0.50f + 1.00f * p)
            }
            BrushType.FOUNTAIN_PEN -> {
                // Calligraphic flex nib spreads under pressure (30% to 160%)
                baseWidth * (0.30f + 1.30f * (p * p))
            }
        }
    }

    /**
     * Calculates dynamic opacity based on base opacity, brush type, and stylus pressure.
     */
    fun computeDynamicOpacity(
        baseOpacity: Float,
        pressure: Float,
        brushType: BrushType,
    ): Float {
        val p = pressure.coerceIn(0.05f, 1.0f)
        val factor = when (brushType) {
            BrushType.PEN -> {
                // Solid ink: stays relatively opaque, but softens slightly on feather-light touch
                0.70f + 0.30f * p
            }
            BrushType.PAINTBRUSH -> {
                // Responsive paint wash to rich opaque laydown (55% to 100%)
                0.55f + 0.45f * p
            }
            BrushType.PENCIL -> {
                // Graphite responds strongly in shading opacity (25% to 100%)
                0.25f + 0.75f * p
            }
            BrushType.CHARCOAL -> {
                // Charcoal is very sensitive in tonal darkness (30% to 100%)
                0.30f + 0.70f * p
            }
            BrushType.FOUNTAIN_PEN -> {
                // Fountain pen ink pooling (50% to 100%)
                0.50f + 0.50f * p
            }
        }
        return (baseOpacity * factor).coerceIn(0.01f, 1.0f)
    }
}
