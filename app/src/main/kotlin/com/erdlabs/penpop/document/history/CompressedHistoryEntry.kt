// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document.history

import com.erdlabs.penpop.document.Layer
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * An [UndoableEdit] that compresses dirty-region pixel buffers using Deflate.
 *
 * A whole-canvas fill on a high-resolution display (e.g. 2560x1600) touches ~4 million
 * pixels. In raw uncompressed form, storing `before` and `after` costs ~32 MB per entry,
 * breaching the 64 MB history cap after two operations and evicting earlier drawing strokes.
 * Because flood fills produce uniform or highly repetitive pixel regions, Deflate compresses
 * the buffers by 100x to 1000x (e.g. 32 MB -> < 50 KB), allowing multiple large fills
 * to be recorded without evicting prior drawing history.
 */
class CompressedHistoryEntry(
    val layer: Layer,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    before: IntArray,
    after: IntArray,
) : UndoableEdit {

    init {
        require(width > 0 && height > 0) { "invalid region ${width}x$height" }
        require(before.size == width * height) { "before size mismatch" }
        require(after.size == width * height) { "after size mismatch" }
    }

    private val compressedBefore: ByteArray = compress(before)
    private val compressedAfter: ByteArray = compress(after)

    override val byteSize: Int
        get() = compressedBefore.size + compressedAfter.size + 128

    override fun applyBefore() {
        val pixels = decompress(compressedBefore, width * height)
        layer.bitmap.setPixels(pixels, 0, width, x, y, width, height)
    }

    override fun applyAfter() {
        val pixels = decompress(compressedAfter, width * height)
        layer.bitmap.setPixels(pixels, 0, width, x, y, width, height)
    }

    private companion object {
        fun compress(pixels: IntArray): ByteArray {
            val byteBuffer = ByteBuffer.allocate(pixels.size * 4).order(ByteOrder.nativeOrder())
            byteBuffer.asIntBuffer().put(pixels)
            val deflater = Deflater(Deflater.BEST_SPEED)
            deflater.setInput(byteBuffer.array())
            deflater.finish()
            val output = ByteArrayOutputStream(pixels.size.coerceAtMost(65536))
            val buffer = ByteArray(8192)
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                output.write(buffer, 0, count)
            }
            deflater.end()
            return output.toByteArray()
        }

        fun decompress(compressed: ByteArray, pixelCount: Int): IntArray {
            val inflater = Inflater()
            inflater.setInput(compressed)
            val bytes = ByteArray(pixelCount * 4)
            var offset = 0
            while (offset < bytes.size && !inflater.finished()) {
                val count = inflater.inflate(bytes, offset, bytes.size - offset)
                if (count == 0 && inflater.needsInput()) break
                offset += count
            }
            inflater.end()
            val byteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
            val out = IntArray(pixelCount)
            byteBuffer.asIntBuffer().get(out)
            return out
        }
    }
}
