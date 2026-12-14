// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.LogEdit
import com.erdlabs.penpop.document.history.CompoundEdit
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.canvas.StrokeRecolour
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeHitTest
import com.erdlabs.penpop.document.history.DirtyRegion
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a tap with the recolour tool did. */
sealed interface RecolourResult {
    /** [pixels] pixels on [role] took the new colour. */
    data class Recoloured(val pixels: Int, val role: LayerRole) : RecolourResult

    /** The tap fell outside the document. */
    data object OutOfBounds : RecolourResult

    /** Paper: there is no ink under the tap to recolour. */
    data object NothingThere : RecolourResult
}

/**
 * Swaps the colour under a tap for the colour currently selected.
 *
 * One tool covers both halves of the wish. Tapping an outline recolours every
 * stroke of that colour; tapping a filled area recolours the fill. Which of the
 * two happens is decided by what the tap landed on, not by a mode the child has
 * to choose first — LINE wins wherever it carries ink, because that is what is
 * visible there.
 *
 * The whole layer is recoloured, not the region under the tap. "Make the flower
 * red" means the flower, and a child asked to tap every petal in turn would
 * rightly consider that no answer. Undoing is one step.
 */
class RecolourTool : Tool {

    override val kind = ToolKind.RECOLOUR

    /** Alpha above which a LINE pixel counts as ink, matching the fill's fence. */
    private val inkAlphaThreshold = 8

    suspend fun applyAt(
        drawing: Drawing,
        docX: Int,
        docY: Int,
        replacementArgb: Int,
        history: History,
        tolerance: Int = Recolour.DEFAULT_TOLERANCE,
        /** Where to note a swap on the LINE layer; see [StrokeEntryKind.RECOLOUR]. */
        log: StrokeLog? = null,
    ): RecolourResult = withContext(Dispatchers.Default) {
        if (docX !in 0 until drawing.width || docY !in 0 until drawing.height) {
            return@withContext RecolourResult.OutOfBounds
        }

        val paintLayer = drawing.layerOf(LayerRole.PAINT)

        // The topmost visible layer with ink under the tap is what the child is
        // pointing at: a word over an outline, an outline over colour. Where
        // nothing has ink the tap falls to PAINT, as it always has.
        val layer = drawing.layers.asReversed().firstOrNull { l ->
            l.isEditable && l.visible &&
                ((l.bitmap.getPixel(docX, docY) ushr 24) and 0xFF) > inkAlphaThreshold
        } ?: paintLayer
        val onLine = layer.role == LayerRole.LINE
        val pixels = drawing.readPixels(layer)

        if (Recolour.sampleAt(pixels, drawing.width, drawing.height, docX, docY) == null) {
            return@withContext RecolourResult.NothingThere
        }

        // A line on a drawing whose log describes it: change THE stroke that was
        // tapped, not the connected patch of colour. Where two strokes cross the
        // patch cannot tell them apart and the log can. Anything that goes wrong
        // — no hit, a log that does not explain the pixels, an incomplete one —
        // falls through to the patch swap below, which needs no log and is
        // always right. Whether the log may be used is decided in one place,
        // StrokeRecolour, because that is where using a bad one would do damage;
        // asking here as well would be a second copy of the rule.
        if (onLine && log != null) {
            val picked = StrokeHitTest.pick(log, docX + 0.5f, docY + 0.5f)
            if (picked != null) {
                val n = StrokeRecolour.apply(drawing, picked, replacementArgb, history)
                if (n != null) {
                    return@withContext if (n > 0) {
                        RecolourResult.Recoloured(pixels = n, role = LayerRole.LINE)
                    } else {
                        RecolourResult.NothingThere
                    }
                }
            }
        }

        swapPatch(drawing, layer, pixels, docX, docY, replacementArgb, history, tolerance, log)
    }

    /** Recolours the connected patch under the tap on [layer], as one history step. */
    private fun swapPatch(
        drawing: Drawing,
        layer: Layer,
        pixels: IntArray,
        docX: Int,
        docY: Int,
        replacementArgb: Int,
        history: History,
        tolerance: Int,
        log: StrokeLog?,
    ): RecolourResult {
        val before = pixels.copyOf()
        // The connected patch under the tap, not every pixel of that colour on
        // the layer: the first version recoloured a black house because a black
        // flower was tapped.
        val changed = Recolour.replaceRegion(
            pixels = pixels,
            width = drawing.width,
            height = drawing.height,
            x = docX,
            y = docY,
            replacement = replacementArgb,
            tolerance = tolerance,
        )
        if (changed == 0) return RecolourResult.NothingThere

        drawing.writePixels(layer, pixels)

        val dirty = DirtyRegion.between(before, pixels, drawing.width, drawing.height)
        if (dirty != null) {
            val pixelEdit = HistoryEntries.create(
                layer = layer,
                x = dirty.left,
                y = dirty.top,
                width = dirty.width(),
                height = dirty.height(),
                before = DirtyRegion.crop(before, drawing.width, dirty),
                after = DirtyRegion.crop(pixels, drawing.width, dirty),
            )
            // A swap on the LINE layer changes what the log claims a line looks
            // like. It is a raster operation and is recorded as one: replaying
            // it floods from the tap over the pixels the replay has produced so
            // far. PAINT is not in the log, so a swap there needs no entry.
            if (log != null && layer.role == LayerRole.LINE) {
                val entry = StrokeEntry(
                    kind = StrokeEntryKind.RECOLOUR,
                    tool = "RECOLOUR",
                    colour = replacementArgb,
                    width = 0f,
                    opacity = 1f,
                    points = floatArrayOf(docX.toFloat(), docY.toFloat(), 1f),
                )
                log.add(entry)
                history.record(CompoundEdit(listOf(pixelEdit, LogEdit(log, entry))))
            } else {
                history.record(pixelEdit)
            }
        }
        return RecolourResult.Recoloured(pixels = changed, role = layer.role)
    }
}
