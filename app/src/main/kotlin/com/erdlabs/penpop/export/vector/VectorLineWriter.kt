// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.EraserTool
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The LINE layer as SVG elements, written from the stroke log.
 *
 * Freehand strokes become one compound `<path>` each (see [CapsuleOutline]);
 * shapes become real `<line>`, `<rect>` and `<ellipse>` elements, because their
 * width and opacity are constant and need no outline. An erase pass cannot be
 * an element — SVG has no destination-out — so it becomes a `<mask>`, attached
 * only to the strokes drawn BEFORE it that it can touch. Everything drawn after
 * an erase is untouched by it, exactly as in the raster.
 *
 * Throws [IllegalArgumentException] for anything it cannot write faithfully — a
 * non-finite number, a `RECOLOUR` entry — and the caller then exports the layer
 * as a picture instead. It never writes a guess.
 *
 * Pure Kotlin: no Android types, so it is tested on the JVM.
 */
object VectorLineWriter {

    /** Appends `<defs>` (the masks, if any) and then the elements, in log order. */
    fun write(log: StrokeLog, width: Int, height: Int, out: StringBuilder) {
        val entries = log.entries
        require(entries.none { it.kind == StrokeEntryKind.RECOLOUR }) {
            "a RECOLOUR entry has no vector form"
        }

        val boxes = entries.map { box(it) }
        val masks = LinkedHashMap<List<Int>, Int>()
        val body = StringBuilder()

        entries.forEachIndexed { i, entry ->
            if (entry.kind != StrokeEntryKind.STROKE && entry.kind != StrokeEntryKind.SHAPE) return@forEachIndexed
            val element = StringBuilder()
            when (entry.kind) {
                StrokeEntryKind.STROKE -> writeStroke(entry, element)
                else -> writeShape(entry, element)
            }
            if (element.isEmpty()) return@forEachIndexed

            val erases = ((i + 1) until entries.size).filter { j ->
                entries[j].kind == StrokeEntryKind.ERASE && boxes[i].meets(boxes[j])
            }
            if (erases.isNotEmpty()) {
                val id = masks.getOrPut(erases) { masks.size + 1 }
                element.insert(element.length - 2, " mask=\"url(#m$id)\"")
            }
            body.append("    ").append(element).append('\n')
        }

        if (masks.isNotEmpty()) {
            out.append("    <defs>\n")
            for ((erases, id) in masks) {
                out.append("      <mask id=\"m").append(id).append("\" maskUnits=\"userSpaceOnUse\" x=\"0\" y=\"0\" width=\"")
                    .append(width).append("\" height=\"").append(height).append("\">")
                out.append("<rect width=\"").append(width).append("\" height=\"").append(height).append("\" fill=\"#fff\"/>")
                for (j in erases) writeErase(entries[j], out)
                out.append("</mask>\n")
            }
            out.append("    </defs>\n")
        }
        out.append(body)
    }

    private fun writeStroke(e: StrokeEntry, out: StringBuilder) {
        val segments = StrokeSegments.of(e)
        if (segments.isEmpty()) return
        val brush = BrushType.valueOf(e.tool)
        val d = CapsuleOutline.pathData(segments, squareCaps = brush == BrushType.FOUNTAIN_PEN)
        // The grain cannot be exported; its mean tone can (see GrainTone).
        val opacity = StrokeOpacity.overlapCorrected(segments) * alpha(e.colour) * GrainTone.of(brush)
        out.append("<path d=\"").append(d).append("\" fill=\"").append(hex(e.colour))
            .append("\" fill-opacity=\"").append(SvgNumbers.fmt(opacity)).append("\"/>")
    }

    private fun writeShape(e: StrokeEntry, out: StringBuilder) {
        if (e.pointCount < 2) return
        val brush = BrushType.valueOf(e.brush)
        val p = e.points
        val x0 = p[0]; val y0 = p[1]; val x1 = p[3]; val y1 = p[4]
        val opacity = e.opacity.coerceIn(0.01f, 1f) * alpha(e.colour) * GrainTone.of(brush)
        val square = brush == BrushType.FOUNTAIN_PEN
        val style = StringBuilder(" fill=\"none\" stroke=\"").append(hex(e.colour))
            .append("\" stroke-opacity=\"").append(SvgNumbers.fmt(opacity))
            .append("\" stroke-width=\"").append(SvgNumbers.fmt(e.width))
            .append("\" stroke-linecap=\"").append(if (square) "square" else "round")
            .append("\" stroke-linejoin=\"").append(if (square) "bevel" else "round")
            .append("\"/>")

        val w = abs(x1 - x0)
        val h = abs(y1 - y0)
        // A rect or ellipse with a zero side is not rendered at all in SVG, where
        // the raster draws it as a line; write what was drawn.
        val flat = w == 0f || h == 0f
        when (e.tool) {
            "LINE" -> line(out, x0, y0, x1, y1)
            "RECTANGLE" ->
                if (flat) line(out, x0, y0, x1, y1) else {
                    out.append("<rect x=\"").append(SvgNumbers.fmt(min(x0, x1)))
                        .append("\" y=\"").append(SvgNumbers.fmt(min(y0, y1)))
                        .append("\" width=\"").append(SvgNumbers.fmt(w))
                        .append("\" height=\"").append(SvgNumbers.fmt(h)).append('"')
                    if (brush == BrushType.PENCIL) {
                        // CornerPathEffect(width / 2) rounds the corners by a real radius.
                        val r = min(e.width * 0.5f, min(w, h) / 2f)
                        out.append(" rx=\"").append(SvgNumbers.fmt(r)).append("\" ry=\"").append(SvgNumbers.fmt(r)).append('"')
                    }
                }
            "CIRCLE" ->
                if (flat) line(out, x0, y0, x1, y1) else {
                    out.append("<ellipse cx=\"").append(SvgNumbers.fmt((x0 + x1) / 2f))
                        .append("\" cy=\"").append(SvgNumbers.fmt((y0 + y1) / 2f))
                        .append("\" rx=\"").append(SvgNumbers.fmt(w / 2f))
                        .append("\" ry=\"").append(SvgNumbers.fmt(h / 2f)).append('"')
                }
            "TRIANGLE" ->
                if (flat) line(out, x0, y0, x1, y1) else {
                    // The same three points ShapeGeometry builds: apex in the middle
                    // of the start edge, base along the end edge.
                    out.append("<polygon points=\"").append(SvgNumbers.fmt((x0 + x1) / 2f)).append(',').append(SvgNumbers.fmt(y0))
                        .append(' ').append(SvgNumbers.fmt(x1)).append(',').append(SvgNumbers.fmt(y1))
                        .append(' ').append(SvgNumbers.fmt(x0)).append(',').append(SvgNumbers.fmt(y1)).append('"')
                }
            else -> throw IllegalArgumentException("unknown shape ${e.tool}")
        }
        out.append(style)
    }

    private fun line(out: StringBuilder, x0: Float, y0: Float, x1: Float, y1: Float) {
        out.append("<line x1=\"").append(SvgNumbers.fmt(x0)).append("\" y1=\"").append(SvgNumbers.fmt(y0))
            .append("\" x2=\"").append(SvgNumbers.fmt(x1)).append("\" y2=\"").append(SvgNumbers.fmt(y1)).append('"')
    }

    private fun writeErase(e: StrokeEntry, out: StringBuilder) {
        val p = e.points
        out.append("<path d=\"M ").append(SvgNumbers.fmt(p[0])).append(' ').append(SvgNumbers.fmt(p[1]))
        if (e.pointCount == 1) out.append(" L ").append(SvgNumbers.fmt(p[0])).append(' ').append(SvgNumbers.fmt(p[1]))
        for (i in 1 until e.pointCount) {
            out.append(" L ").append(SvgNumbers.fmt(p[i * 3])).append(' ').append(SvgNumbers.fmt(p[i * 3 + 1]))
        }
        // The eraser widens its rubber by FRINGE on each side to take the
        // antialiased edge with it; the mask has to erase the same amount.
        out.append("\" fill=\"none\" stroke=\"#000\" stroke-width=\"")
            .append(SvgNumbers.fmt(e.width + 2f * EraserTool.FRINGE))
            .append("\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>")
    }

    private fun alpha(colour: Int): Float = (colour ushr 24) / 255f

    private fun hex(colour: Int): String = String.format(Locale.ROOT, "#%06x", colour and 0xFFFFFF)

    /** Axis-aligned bounds of what an entry can touch, padded by its own reach. */
    private class Box(val l: Float, val t: Float, val r: Float, val b: Float) {
        fun meets(o: Box) = l <= o.r && o.l <= r && t <= o.b && o.t <= b
    }

    private fun box(e: StrokeEntry): Box {
        val p = e.points
        var l = Float.POSITIVE_INFINITY; var t = l; var r = Float.NEGATIVE_INFINITY; var b = r
        for (i in 0 until e.pointCount) {
            l = min(l, p[i * 3]); r = max(r, p[i * 3])
            t = min(t, p[i * 3 + 1]); b = max(b, p[i * 3 + 1])
        }
        // Widest a segment can reach from its centreline: the dynamic width tops out
        // at 1.6x the base, and a square cap reaches diagonally.
        val reach = when (e.kind) {
            StrokeEntryKind.ERASE -> e.width / 2f + EraserTool.FRINGE
            StrokeEntryKind.STROKE -> e.width * 1.6f * 0.75f + 1f
            else -> e.width / 2f + 1f
        }
        require(l.isFinite() || e.pointCount == 0) { "non-finite point in entry" }
        return Box(l - reach, t - reach, r + reach, b + reach)
    }
}
