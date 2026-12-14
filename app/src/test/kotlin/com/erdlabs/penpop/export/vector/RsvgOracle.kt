// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assume.assumeTrue

data class Metrics(val iou: Double, val meanAlphaDelta: Double, val maxRgbDelta: Int)

object RsvgOracle {
    fun available(): Boolean = runCatching {
        ProcessBuilder("rsvg-convert", "--version").redirectErrorStream(true).start().waitFor() == 0
    }.getOrDefault(false)

    fun requireAvailable() = assumeTrue(
        "rsvg-convert missing: end-to-end vector oracle SKIPPED",
        available(),
    )

    fun render(svg: String, w: Int, h: Int): IntArray {
        val svgFile = File.createTempFile("penpop-oracle-", ".svg")
        val pngFile = File.createTempFile("penpop-oracle-", ".png")
        try {
            svgFile.writeText(svg)
            val process = ProcessBuilder(
                "rsvg-convert", "-w", w.toString(), "-h", h.toString(),
                "-o", pngFile.absolutePath, svgFile.absolutePath,
            ).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            check(process.waitFor() == 0) { "rsvg-convert failed: $output" }
            val image = ImageIO.read(pngFile) ?: error("rsvg-convert produced no PNG")
            check(image.width == w && image.height == h) { "unexpected PNG size ${image.width}x${image.height}" }
            return IntArray(w * h) { index -> image.getRGB(index % w, index / w) }
        } finally {
            svgFile.delete()
            pngFile.delete()
        }
    }
}

fun compare(a: IntArray, b: IntArray): Metrics {
    require(a.size == b.size) { "pixel arrays must have the same size" }
    var union = 0
    var intersection = 0
    var alphaDelta = 0L
    var maxRgbDelta = 0
    for (i in a.indices) {
        val aa = a[i] ushr 24
        val ab = b[i] ushr 24
        if (aa > 0 || ab > 0) {
            union++
            if (aa > 0 && ab > 0) intersection++
            alphaDelta += kotlin.math.abs(aa - ab)
        }
        if (aa >= 200 && ab >= 200) {
            maxRgbDelta = maxOf(maxRgbDelta, kotlin.math.abs(((a[i] ushr 16) and 255) - ((b[i] ushr 16) and 255)))
            maxRgbDelta = maxOf(maxRgbDelta, kotlin.math.abs(((a[i] ushr 8) and 255) - ((b[i] ushr 8) and 255)))
            maxRgbDelta = maxOf(maxRgbDelta, kotlin.math.abs((a[i] and 255) - (b[i] and 255)))
        }
    }
    return Metrics(
        iou = if (union == 0) 1.0 else intersection.toDouble() / union,
        meanAlphaDelta = if (union == 0) 0.0 else alphaDelta.toDouble() / union,
        maxRgbDelta = maxRgbDelta,
    )
}
