// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.CornerPathEffect
import android.graphics.Paint
import com.erdlabs.penpop.tools.BrushType

/**
 * Encapsulates how different brush presets render on Canvas for both live wet strokes
 * and dried rasterisation.
 */
object BrushRenderer {

    /** Shared, never mutated: the grain matrix for a canvas that is the document. */
    val IDENTITY = Matrix()

    fun configurePaint(
        paint: Paint,
        brushType: BrushType,
        colorArgb: Int,
        strokeWidth: Float,
        opacity: Float,
        /**
         * Maps DOCUMENT pixels onto the canvas this paint is used on, so the
         * grain of pencil and charcoal stays with the paper (see [Grain]). The
         * identity is right for the layer bitmap itself. Null draws no grain at
         * all, for a caller that applies it once to the finished stroke with
         * [Grain.maskPaint].
         */
        grain: Matrix? = IDENTITY,
    ) {
        val baseAlpha = Color.alpha(colorArgb) / 255f
        val effectiveAlpha = (baseAlpha * opacity.coerceIn(0.01f, 1f) * 255).toInt().coerceIn(1, 255)
        
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.color = Color.argb(
            effectiveAlpha,
            Color.red(colorArgb),
            Color.green(colorArgb),
            Color.blue(colorArgb)
        )
        paint.strokeWidth = strokeWidth

        when (brushType) {
            BrushType.PEN -> {
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                paint.maskFilter = null
                paint.pathEffect = null
            }
            BrushType.PAINTBRUSH -> {
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                // A soft, painterly wet brush edge: solid stroke core with feathering
                paint.maskFilter = BlurMaskFilter(
                    (strokeWidth * 0.18f).coerceAtLeast(1.2f),
                    BlurMaskFilter.Blur.SOLID
                )
                paint.pathEffect = null
            }
            BrushType.PENCIL -> {
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                paint.pathEffect = CornerPathEffect(strokeWidth * 0.5f)
                // No blur. Graphite is crisp and grainy, and the grain (see Grain)
                // is what makes it read as graphite now. The blur mask filter was
                // also the whole of the pencil's extra cost: measured on the
                // Lenovo (2026-10-05) it took the median frame from 8 ms to 9-10
                // ms and the legacy jank from about 1 % to 1.5-7 %.
                paint.maskFilter = null
            }
            BrushType.CHARCOAL -> {
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                // Soft textured charcoal edge
                paint.maskFilter = BlurMaskFilter(
                    (strokeWidth * 0.25f).coerceAtLeast(1.5f),
                    BlurMaskFilter.Blur.NORMAL
                )
                paint.pathEffect = null
            }
            BrushType.FOUNTAIN_PEN -> {
                // Calligraphic chisel-tip square nib feel
                paint.strokeCap = Paint.Cap.SQUARE
                paint.strokeJoin = Paint.Join.BEVEL
                paint.maskFilter = null
                paint.pathEffect = null
            }
        }
        if (grain != null) Grain.apply(paint, brushType, colorArgb, grain)
    }
}
