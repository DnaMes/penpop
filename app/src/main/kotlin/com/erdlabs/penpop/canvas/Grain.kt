// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import com.erdlabs.penpop.tools.BrushType
import java.util.Random

/**
 * The paper tooth that makes graphite and charcoal read as such (issue #24).
 *
 * A blurred line is a blurred line; what graphite adds is that the pigment
 * catches on the paper unevenly. That is an alpha mask: a tileable noise bitmap,
 * multiplied into the stroke's colour with `DST_IN`, so the mark is unevenly
 * dense and builds up darker where strokes overlap.
 *
 * ## Anchored to the paper, not to the stroke
 *
 * The mask is placed by a matrix from DOCUMENT pixels to the canvas being drawn
 * on, so the grain stays with the page. Live (view space, zoomed and panned),
 * dried into the layer (document space) and replayed at another scale (sharp
 * zoom) each pass their own matrix and land the same grain on the same paper
 * spot. Sliding it along with the stroke would make a stroke re-sparkle the
 * moment it dries.
 *
 * ## Deterministic
 *
 * Fixed seeds. The log's promise is that replaying it reproduces the layer, and
 * a texture that differed between runs would break it.
 */
object Grain {

    private const val PENCIL_TILE = 128
    private const val CHARCOAL_TILE = 192

    /** Fine, tight: graphite is mostly continuous with small pits. */
    private val pencil: Bitmap by lazy {
        tile(PENCIL_TILE, seed = 24L, coarse = 0, floor = 0.62f, jitter = 0.38f, pitRate = 0.14f, pitFloor = 0.05f)
    }

    /** Coarse, wide: charcoal is dusty, with big blotchy variation. */
    private val charcoal: Bitmap by lazy {
        tile(CHARCOAL_TILE, seed = 25L, coarse = 6, floor = 0.18f, jitter = 0.82f, pitRate = 0.30f, pitFloor = 0.0f, blotch = 0.8f)
    }

    /**
     * Whether the stroke's live, not yet frozen end gets the grain too. Off.
     *
     * Measured on the Lenovo (2026-10-05, `docs/measurements/2026-10-05-frame-budget-and-sharp-zoom.md`):
     * the grain on the per-frame tail made charcoal's 99th-percentile frame 40-42
     * ms against 14-18 ms without it, and bought nothing for pencil. With it off
     * the last ~90 ms of the stroke is drawn plain and takes its grain when its
     * chunk freezes and when the stroke dries.
     */
    @JvmField
    var liveTail: Boolean = false

    /** Whether [brush] has a grain at all. */
    fun has(brush: BrushType): Boolean = brush == BrushType.PENCIL || brush == BrushType.CHARCOAL

    /**
     * A paint that multiplies whatever is on the canvas by the grain mask
     * (`DST_IN`), placed by [documentToCanvas] in the canvas's current
     * coordinate space; null for a brush without grain.
     *
     * This is how a finished stroke gets its grain: the whole stroke is drawn
     * first, with its segments overlapping as they like, and the mask is applied
     * ONCE over the result. Giving every segment its own grainy paint instead
     * lets the overlaps accumulate until the grain is filled in and the line
     * looks solid.
     */
    fun maskPaint(brush: BrushType, documentToCanvas: Matrix): Paint? {
        val tile = tileFor(brush) ?: return null
        return Paint().apply {
            shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                setLocalMatrix(documentToCanvas)
            }
            xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
    }

    private fun tileFor(brush: BrushType): Bitmap? = when (brush) {
        BrushType.PENCIL -> pencil
        BrushType.CHARCOAL -> charcoal
        else -> null
    }

    /**
     * Gives [paint] the grain of [brush], placed by [documentToCanvas], keeping
     * the colour of [colourArgb] (alpha is carried by the paint itself). Brushes
     * without a grain are left alone.
     */
    fun apply(paint: Paint, brush: BrushType, colourArgb: Int, documentToCanvas: Matrix) {
        val tile = tileFor(brush) ?: return
        val opaque = colourArgb or (0xFF shl 24)
        paint.shader = cachedShader(brush, opaque, tile, documentToCanvas)
    }

    // The live stroke asks for a grain shader for every segment of every frame,
    // and the answer only changes with the brush, the colour or the transform,
    // none of which move during a stroke. One remembered shader turns that
    // allocation per segment into a comparison. A Shader holds no per-paint
    // state, so sharing the instance between paints is safe.
    private var cachedBrush: BrushType? = null
    private var cachedColour = 0
    private val cachedMatrix = Matrix()
    private var cachedShaderInstance: Shader? = null

    @Synchronized
    private fun cachedShader(brush: BrushType, opaque: Int, tile: Bitmap, matrix: Matrix): Shader {
        val hit = cachedShaderInstance
        if (hit != null && cachedBrush == brush && cachedColour == opaque && cachedMatrix == matrix) return hit
        val solid = LinearGradient(0f, 0f, 1f, 1f, opaque, opaque, Shader.TileMode.CLAMP)
        val noise = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(matrix)
        }
        return ComposeShader(solid, noise, PorterDuff.Mode.DST_IN).also {
            cachedShaderInstance = it
            cachedBrush = brush
            cachedColour = opaque
            cachedMatrix.set(matrix)
        }
    }

    /**
     * A white bitmap whose alpha is the mask. [coarse] > 0 builds the variation
     * at 1/[coarse] resolution and scales it up (blotches); the per-pixel
     * [jitter] and the random pits ride on top of that.
     */
    private fun tile(
        size: Int,
        seed: Long,
        coarse: Int,
        floor: Float,
        jitter: Float,
        pitRate: Float,
        pitFloor: Float,
        /** How much of the per-pixel value comes from the smooth blotches rather than fresh noise. */
        blotch: Float = 0.5f,
    ): Bitmap {
        val rnd = Random(seed)
        val low = if (coarse > 0) {
            val n = size / coarse
            FloatArray(n * n) { rnd.nextFloat() }.let { grid ->
                // Smooth blotches: every sample is the average of itself and its
                // wrapped neighbours, so the tile still repeats without a seam.
                FloatArray(n * n) { i ->
                    val x = i % n
                    val y = i / n
                    var sum = 0f
                    for (dy in -1..1) for (dx in -1..1) {
                        sum += grid[((y + dy + n) % n) * n + (x + dx + n) % n]
                    }
                    sum / 9f
                }
            }
        } else {
            null
        }
        val n = if (coarse > 0) size / coarse else 0
        val pixels = IntArray(size * size) { i ->
            val x = i % size
            val y = i / size
            val base = if (low != null) low[(y / coarse) * n + (x / coarse)] else rnd.nextFloat()
            var a = floor + jitter * (blotch * base + (1f - blotch) * rnd.nextFloat())
            if (rnd.nextFloat() < pitRate) a = pitFloor + 0.35f * rnd.nextFloat()
            val alpha = (a.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            (alpha shl 24) or 0xFFFFFF
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}
