// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Outcome of a bucket fill. */
sealed interface FillResult {
    /** The fill was applied. */
    data class Filled(val pixelsChanged: Int) : FillResult

    /**
     * The fill covered more than the configured fraction of the canvas, which
     * almost always means it leaked. Nothing has been written yet; call [apply]
     * to commit it after the user confirms.
     */
    data class NeedsConfirmation(
        val pixelsChanged: Int,
        val fraction: Float,
        val apply: () -> Unit,
    ) : FillResult

    /** The tap fell outside the document. */
    data object OutOfBounds : FillResult

    /** Nothing would change — the seed is fenced off or already this colour. */
    data object NothingToFill : FillResult
}

/**
 * The five-stage bucket fill from the design spec.
 *
 * 1. Fill the PAINT layer, fenced by the LINE layer's alpha.
 * 2. Compare colours with alpha-aware tolerance.
 * 3. Close small gaps by dilating the fence — but only after an unbridged fill
 *    has demonstrably escaped, because bridging seals narrow passages.
 * 4. Dilate the finished region so colour slides under the antialiased fringe.
 * 5. (Caller's job) convert screen to document coordinates via CanvasTransform.
 *
 * Each stage exists because of a specific documented defect in Fossify Paint, the app PenPop replaces.
 *
 * Stage 3 is deliberately conditional. Dilating the fence closes openings in
 * hand-drawn outlines, and it also narrows every passage *inside* the drawing
 * by `gapSize` on each side, sealing anything under `2 * gapSize + 1` pixels
 * wide. Applied unconditionally it left thin petals, narrow necks and tight
 * corners unfilled — a fill that covered 98-99% of what the user pointed at.
 * The honest fill comes first; bridging is the fallback for an outline that
 * turns out to have a hole.
 */
class BucketFill(private val config: FillConfig) {

    /** Alpha above which a LINE pixel counts as part of the fence. */
    private val fenceAlphaThreshold = 8

    suspend fun fill(
        drawing: Drawing,
        docX: Int,
        docY: Int,
        colorArgb: Int,
    ): FillResult = withContext(Dispatchers.Default) {
        if (docX !in 0 until drawing.width || docY !in 0 until drawing.height) {
            return@withContext FillResult.OutOfBounds
        }

        val width = drawing.width
        val height = drawing.height
        val paintLayer = drawing.layerOf(LayerRole.PAINT)
        val lineLayer = drawing.layerOf(LayerRole.LINE)
        val bgLayer = drawing.backgroundLayer()

        val paintPixels = drawing.readPixels(paintLayer)
        val linePixels = drawing.readPixels(lineLayer)
        val bgPixels = if (bgLayer != null && bgLayer.visible) drawing.readPixels(bgLayer) else null

        // Stage 1: the fence is the LINE layer's alpha exactly as drawn, plus any visible
        // ink outlines from a background colouring template. Not dilated — see the class comment:
        // dilating here is what sealed narrow passages and left the area behind them unfilled.
        val rawFence = BooleanArray(width * height) { i ->
            val onLine = ((linePixels[i] ushr 24) and 0xFF) > fenceAlphaThreshold
            if (onLine) return@BooleanArray true
            if (bgPixels != null) {
                val p = bgPixels[i]
                val a = (p ushr 24) and 0xFF
                if (a > 128) {
                    val r = (p ushr 16) and 0xFF
                    val g = (p ushr 8) and 0xFF
                    val b = p and 0xFF
                    // Rec. 601 luma: ink lines in colouring templates are dark (luma < 128)
                    (r * 299 + g * 587 + b * 114) / 1000 < 128
                } else false
            } else false
        }

        val seedIndex = docY * width + docX
        if (rawFence[seedIndex]) return@withContext FillResult.NothingToFill

        // Stage 2: flood the real outline with alpha-aware tolerance.
        var region = ScanlineFill.fill(
            pixels = paintPixels,
            width = width,
            height = height,
            startX = docX,
            startY = docY,
            tolerance = config.tolerance,
            blocked = rawFence,
        )

        // Stage 3: bridge gaps, but only for an outline that has shown itself to
        // be open. A fill escaping through a hole floods the page, which is the
        // same signal the runaway guard watches for — so reuse that threshold as
        // the trigger rather than inventing a second number.
        if (config.gapSize > 0 && fractionOf(region, width * height) > config.runawayThreshold) {
            val bridgedFence = Morphology.dilate(rawFence, width, height, config.gapSize)

            // When bridging swallows the seed there is nothing better on offer
            // than the escaping fill, which the guard below holds back for
            // confirmation instead of applying silently.
            if (!bridgedFence[seedIndex]) {
                var bridged = ScanlineFill.fill(
                    pixels = paintPixels,
                    width = width,
                    height = height,
                    startX = docX,
                    startY = docY,
                    tolerance = config.tolerance,
                    blocked = bridgedFence,
                )

                // Undo the inward erosion the dilated fence caused: it grew the
                // line inward as well as outward, eating `gapSize` pixels of the
                // very region we want. Dilating the RESULT back by the same
                // radius restores exactly that loss.
                bridged = Morphology.dilate(bridged, width, height, config.gapSize)

                // Confine the restored region to the real (undilated) outline,
                // so the restore cannot bleed through a genuine wall. It must
                // happen HERE, before stage 4 — after it, this would strip out
                // exactly the pixels stage 4 exists to add.
                for (i in bridged.indices) {
                    if (bridged[i] && rawFence[i]) bridged[i] = false
                }
                region = bridged
            }
        }

        // Stage 4: grow the region under the antialiased line fringe. The grown
        // region intentionally ignores the fence — that is the whole point, the
        // colour must slide beneath the line. It stays invisible because LINE
        // is composited on top.
        if (config.dilation > 0) {
            region = Morphology.dilate(region, width, height, config.dilation)
        }

        val changedIndices = ArrayList<Int>()
        for (i in region.indices) {
            if (region[i] && paintPixels[i] != colorArgb) changedIndices.add(i)
        }
        if (changedIndices.isEmpty()) return@withContext FillResult.NothingToFill

        val fraction = changedIndices.size.toFloat() / (width * height)

        val commit = {
            for (i in changedIndices) paintPixels[i] = colorArgb
            drawing.writePixels(paintLayer, paintPixels)
        }

        if (fraction > config.runawayThreshold) {
            FillResult.NeedsConfirmation(
                pixelsChanged = changedIndices.size,
                fraction = fraction,
                apply = commit,
            )
        } else {
            commit()
            FillResult.Filled(pixelsChanged = changedIndices.size)
        }
    }

    private fun fractionOf(mask: BooleanArray, area: Int): Float {
        if (area <= 0) return 0f
        var set = 0
        for (value in mask) if (value) set++
        return set.toFloat() / area
    }
}
