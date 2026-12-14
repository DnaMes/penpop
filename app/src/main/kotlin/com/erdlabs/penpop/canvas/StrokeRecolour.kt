// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.CompoundEdit
import com.erdlabs.penpop.document.history.DirtyRegion
import com.erdlabs.penpop.document.history.EntryColourEdit
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.HistoryEntry

/**
 * Changing the colour of one stroke, which the colour swap could not do.
 *
 * ### The layer is not rebuilt from the log
 *
 * The obvious way is to replay the whole log into a fresh layer and overwrite
 * LINE with it. That would re-rasterise every stroke on the page — a few
 * antialiased pixels different on strokes nobody touched — and it would be
 * catastrophic for any drawing whose log did not really describe the pixels.
 *
 * So the log is replayed **twice**, once as it is and once with the stroke in its
 * new colour, and only the pixels where the two differ are changed in the real
 * layer. Everything else stays byte-for-byte what it was. The undo entry is the
 * rectangle those pixels lie in, which is small.
 *
 * ### The check that makes it safe
 *
 * The first replay is also compared with what is actually on the layer. If they
 * disagree beyond a rounding whisper, the log is not describing this drawing —
 * whatever the reason — and the change is refused rather than applied. The
 * caller falls back to the patch swap, which needs no log and is always right.
 * A log that has been wrong once is never allowed to be wrong loudly.
 */
object StrokeRecolour {

    /**
     * How much of the inked area may differ between the replay and the layer
     * before the log is not trusted. Replays at another zoom than the drawing
     * was made at differ by under 1 % (measured, see the stroke-geometry spec);
     * this leaves room for that and for a stroke at a stranger zoom, and no more.
     */
    const val TRUST_LIMIT = LogTrust.TRUST_LIMIT

    /**
     * Recolours [entry] to [colour]. Returns how many pixels changed, or null
     * when the log cannot be trusted for this drawing and nothing was done.
     */
    fun apply(drawing: Drawing, entry: StrokeEntry, colour: Int, history: History): Int? {
        val log = drawing.strokeLog
        if (!log.complete) return null

        val line = drawing.layerOf(LayerRole.LINE)
        val w = drawing.width
        val h = drawing.height
        val current = drawing.readPixels(line)

        val asIs = StrokeRecording.replayToPixels(log, w, h)
        if (!LogTrust.explains(asIs, current)) return null

        val recoloured = entry.withColour(colour)
        val swapped = StrokeLog(log.entries.map { if (it === entry) recoloured else it })
        val toBe = StrokeRecording.replayToPixels(swapped, w, h)

        val next = current.copyOf()
        var changed = 0
        for (i in current.indices) {
            if (asIs[i] != toBe[i]) {
                next[i] = toBe[i]
                if (next[i] != current[i]) changed++
            }
        }
        if (changed == 0) return 0

        drawing.writePixels(line, next)
        val dirty = DirtyRegion.between(current, next, w, h) ?: return 0
        log.replace(entry, recoloured)

        history.record(
            CompoundEdit(
                listOf(
                    HistoryEntry(
                        layer = line,
                        x = dirty.left,
                        y = dirty.top,
                        width = dirty.width(),
                        height = dirty.height(),
                        before = DirtyRegion.crop(current, w, dirty),
                        after = DirtyRegion.crop(next, w, dirty),
                    ),
                    EntryColourEdit(log, entry, recoloured),
                ),
            ),
        )
        return changed
    }

}
