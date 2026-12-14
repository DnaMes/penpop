// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas.reference

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.util.Log

object ReferenceImageHelper {

    private const val TAG = "ReferenceImageHelper"

    /**
     * Renders [source] into a newly allocated [Bitmap.Config.ARGB_8888] bitmap
     * of dimensions [targetWidth] x [targetHeight] according to the selected [fitMode].
     */
    fun renderToCanvasSize(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        fitMode: ReferenceFitMode = ReferenceFitMode.FIT_CENTER,
    ): Bitmap {
        require(targetWidth > 0 && targetHeight > 0) {
            "invalid target dimensions ${targetWidth}x$targetHeight"
        }

        val result = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val srcWidth = source.width.toFloat()
        val srcHeight = source.height.toFloat()

        when (fitMode) {
            ReferenceFitMode.FIT_CENTER -> {
                val scale = minOf(targetWidth / srcWidth, targetHeight / srcHeight)
                val dstWidth = srcWidth * scale
                val dstHeight = srcHeight * scale
                val dx = (targetWidth - dstWidth) / 2f
                val dy = (targetHeight - dstHeight) / 2f

                val matrix = Matrix().apply {
                    postScale(scale, scale)
                    postTranslate(dx, dy)
                }
                canvas.drawBitmap(source, matrix, paint)
            }
            ReferenceFitMode.FILL_CROP -> {
                val scale = maxOf(targetWidth / srcWidth, targetHeight / srcHeight)
                val dstWidth = srcWidth * scale
                val dstHeight = srcHeight * scale
                val dx = (targetWidth - dstWidth) / 2f
                val dy = (targetHeight - dstHeight) / 2f

                val matrix = Matrix().apply {
                    postScale(scale, scale)
                    postTranslate(dx, dy)
                }
                canvas.drawBitmap(source, matrix, paint)
            }
            ReferenceFitMode.SIDE_BY_SIDE -> {
                val isLandscape = targetWidth >= targetHeight
                val bounds = if (isLandscape) {
                    // Left half
                    RectF(0f, 0f, targetWidth / 2f, targetHeight.toFloat())
                } else {
                    // Top half
                    RectF(0f, 0f, targetWidth.toFloat(), targetHeight / 2f)
                }

                val scale = minOf(bounds.width() / srcWidth, bounds.height() / srcHeight)
                val dstWidth = srcWidth * scale
                val dstHeight = srcHeight * scale
                val dx = bounds.left + (bounds.width() - dstWidth) / 2f
                val dy = bounds.top + (bounds.height() - dstHeight) / 2f

                val matrix = Matrix().apply {
                    postScale(scale, scale)
                    postTranslate(dx, dy)
                }
                canvas.drawBitmap(source, matrix, paint)
            }
        }

        return result
    }

    /**
     * Returns [source] centred on a transparent canvas that is larger by
     * [fraction] of its size on every side, so that fitting the result to the
     * paper leaves air around the picture instead of touching the edges.
     */
    fun withMargin(source: Bitmap, fraction: Float): Bitmap {
        require(fraction >= 0f && fraction < 0.5f) { "invalid margin $fraction" }
        val padX = (source.width * fraction).toInt()
        val padY = (source.height * fraction).toInt()
        val result = Bitmap.createBitmap(
            source.width + 2 * padX,
            source.height + 2 * padY,
            Bitmap.Config.ARGB_8888,
        )
        Canvas(result).drawBitmap(source, padX.toFloat(), padY.toFloat(), null)
        return result
    }

    /**
     * Smallest power-of-two sample size that brings both sides to at most
     * [maxDimension].
     */
    fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        while ((width / sampleSize) > maxDimension || (height / sampleSize) > maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    /**
     * Loads and decodes an image from [uri], downsampling to at most
     * [maxDimension] to avoid OutOfMemory.
     *
     * [ImageDecoder] rather than [android.graphics.BitmapFactory]: it applies
     * the photo's EXIF rotation and reads HEIC/AVIF, which a camera roll is full
     * of and BitmapFactory returns null for. It also needs one pass over the
     * [Uri], where bounds-then-pixels opened the stream twice, which some
     * providers refuse. Returns null, after logging why, so the caller can tell
     * the child (issue #43).
     */
    fun loadBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2560,
    ): Bitmap? {
        return try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(
                    sampleSizeFor(info.size.width, info.size.height, maxDimension),
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load bitmap from uri: $uri", e)
            null
        }
    }
}
