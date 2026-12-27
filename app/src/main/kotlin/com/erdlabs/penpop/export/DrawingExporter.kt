// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import androidx.annotation.StringRes
import com.erdlabs.penpop.R
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.PaperPattern
import com.erdlabs.penpop.export.vector.VectorLineWriter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * [label] is a resource id rather than text, the same reasoning as
 * [com.erdlabs.penpop.tools.BrushType]: this is a plain enum built at
 * class-init, where there is no Context to resolve a string with, so the
 * resolving happens at the point of display instead.
 */
enum class ExportFormat(val extension: String, val mimeType: String, @StringRes val label: Int) {
    PNG(".png", "image/png", R.string.export_format_png),
    SVG(".svg", "image/svg+xml", R.string.export_format_svg),
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.PNG,
    val includeWhiteBackground: Boolean = true,
    val includeReferenceBackground: Boolean = false,
    /**
     * The paper to composite onto when [includeWhiteBackground] is set.
     *
     * Defaults to white, which is what it always was. A caller drawing on
     * cream or blue paper has to pass that colour, or the exported picture is
     * not the one on screen.
     */
    val paperColour: Int = 0xFFFFFFFF.toInt(),
)

data class ExportResult(
    val uri: Uri?,
    val file: File?,
    val displayName: String,
    val format: ExportFormat,
    /** How the LINE layer was written into an SVG; null for PNG or a drawing with no visible line layer. */
    val lineMode: LineMode? = null,
)

/** An SVG document and how its LINE layer was written. */
data class SvgExport(val svg: String, val lineMode: LineMode?)

object DrawingExporter {

    private const val TAG = "DrawingExporter"
    private const val PAPER = 0xFFFFFFFF.toInt()

    /**
     * Flattens the drawing layers to a single ARGB_8888 bitmap.
     * If [includeWhiteBackground] is true, composites over opaque paper in
     * [paperColour].
     *
     * [paperColour] defaults to white so existing callers are unaffected, but
     * a caller showing cream or blue paper on screen has to pass it: exporting
     * a cream drawing onto white ground returns a picture the child did not
     * draw.
     */
    fun createFlattenedBitmap(
        drawing: Drawing,
        includeWhiteBackground: Boolean = true,
        includeReferenceBackground: Boolean = false,
        paperColour: Int = PAPER,
    ): Bitmap {
        val w = drawing.width
        val h = drawing.height
        val out = if (includeWhiteBackground) paperPixels(drawing, paperColour) else IntArray(w * h)
        val row = IntArray(w * h)

        for (layer in drawing.layers) {
            if (!layer.visible) continue
            if (layer.role == LayerRole.BACKGROUND && !includeReferenceBackground) continue
            layer.bitmap.getPixels(row, 0, w, 0, 0, w, h)
            val layerAlpha = layer.opacity.coerceIn(0f, 1f)
            for (i in row.indices) {
                val src = row[i]
                val a = (((src ushr 24) and 0xFF) * layerAlpha).toInt()
                if (a == 0) continue
                if (includeWhiteBackground) {
                    out[i] = if (a == 255) src else blend(src, out[i], a)
                } else {
                    out[i] = if (out[i] == 0) {
                        applyAlpha(src, layerAlpha)
                    } else {
                        blendOverTransparent(src, out[i], layerAlpha)
                    }
                }
            }
        }

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(out, 0, w, 0, 0, w, h)
        return bitmap
    }

    /** The paper as pixels: its colour, with the printed rule (#48) on it when the drawing has one. */
    private fun paperPixels(drawing: Drawing, paperColour: Int): IntArray =
        drawing.pattern.pixels(drawing.width, drawing.height, paperColour)

    /**
     * Generates an SVG document representing the drawing.
     *
     * Every visible layer is embedded as a full-resolution PNG, **except** the
     * LINE layer of a drawing whose stroke log may be believed
     * ([LineExport.decide]): that one is written as vector paths. Any drawing whose log
     * may not be believed exports exactly as it always did.
     */
    fun generateSvg(
        drawing: Drawing,
        includeWhiteBackground: Boolean = true,
        includeReferenceBackground: Boolean = false,
        paperColour: Int = PAPER,
    ): String = generateSvgReport(drawing, includeWhiteBackground, includeReferenceBackground, paperColour).svg

    /** [generateSvg], and which way the LINE layer was written. */
    fun generateSvgReport(
        drawing: Drawing,
        includeWhiteBackground: Boolean = true,
        includeReferenceBackground: Boolean = false,
        paperColour: Int = PAPER,
        lineDecision: (Drawing) -> LineMode = LineExport::decide,
    ): SvgExport {
        val visible = drawing.layers.filter { layer ->
            layer.visible && !(layer.role == LayerRole.BACKGROUND && !includeReferenceBackground)
        }
        var lineMode: LineMode? =
            if (visible.any { it.role == LayerRole.LINE }) lineDecision(drawing) else null

        val layersXml = StringBuilder()
        for (layer in visible) {
            val layerAlpha = layer.opacity.coerceIn(0f, 1f)
            val fragment = if (layer.role == LayerRole.LINE && lineMode == LineMode.VECTOR) {
                val out = StringBuilder()
                try {
                    VectorLineWriter.write(drawing.strokeLog, drawing.width, drawing.height, out)
                    out
                } catch (e: IllegalArgumentException) {
                    // Something the writer will not guess at (a non-finite number in a
                    // damaged log): the picture is always right.
                    Log.w(TAG, "Vector lines refused, writing the layer as a picture: ${e.message}")
                    lineMode = LineMode.PICTURE_UNVERIFIED
                    null
                }
            } else {
                null
            }

            layersXml.append("""  <g id="${escapeXml(layer.name)}" opacity="$layerAlpha">""").append("\n")
            if (fragment != null) {
                layersXml.append(fragment)
            } else {
                val baos = ByteArrayOutputStream()
                layer.bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                layersXml.append(
                    """    <image width="${drawing.width}" height="${drawing.height}" """ +
                    """xlink:href="data:image/png;base64,$base64" />"""
                ).append("\n")
            }
            layersXml.append("  </g>\n")
        }

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append("\n")
        sb.append(
            """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" """ +
            """width="${drawing.width}" height="${drawing.height}" viewBox="0 0 ${drawing.width} ${drawing.height}">"""
        ).append("\n")
        sb.append("  <title>PenPop Drawing</title>\n")
        // The picture modes are byte for byte the file this exporter has always
        // written; only the vector mode says something new about itself.
        if (lineMode == LineMode.VECTOR) {
            sb.append("  <desc>Exported from PenPop. Lines are vector paths; fills, text and templates are embedded pictures.</desc>\n")
        } else {
            sb.append("  <desc>Exported from PenPop</desc>\n")
        }

        if (includeWhiteBackground) {
            // Six hex digits, RGB only: SVG fill takes no alpha here, and the
            // paper is opaque by definition.
            val fill = String.format("#%06x", paperColour and 0xFFFFFF)
            sb.append("""  <rect width="100%" height="100%" fill="$fill" />""").append("\n")
            PaperPattern.svg(drawing.pattern.geometry(drawing.width, drawing.height), paperColour, sb)
        }
        sb.append(layersXml)
        sb.append("</svg>\n")
        return SvgExport(sb.toString(), lineMode)
    }

    /**
     * Writes drawing in the specified format to an OutputStream.
     */
    fun writeToStream(
        drawing: Drawing,
        options: ExportOptions,
        outputStream: OutputStream,
    ): LineMode? {
        return when (options.format) {
            ExportFormat.PNG -> {
                val bitmap = createFlattenedBitmap(
                    drawing = drawing,
                    includeWhiteBackground = options.includeWhiteBackground,
                    includeReferenceBackground = options.includeReferenceBackground,
                    paperColour = options.paperColour,
                )
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)) {
                    error("PNG compression failed")
                }
                outputStream.flush()
                null
            }
            ExportFormat.SVG -> {
                val export = generateSvgReport(
                    drawing = drawing,
                    includeWhiteBackground = options.includeWhiteBackground,
                    includeReferenceBackground = options.includeReferenceBackground,
                    paperColour = options.paperColour,
                )
                outputStream.write(export.svg.toByteArray(Charsets.UTF_8))
                outputStream.flush()
                export.lineMode
            }
        }
    }

    /**
     * Saves the drawing to the system media gallery (Pictures/PenPop) using MediaStore.
     */
    suspend fun saveToGallery(
        context: Context,
        drawing: Drawing,
        options: ExportOptions = ExportOptions(),
        io: CoroutineDispatcher = Dispatchers.IO,
    ): ExportResult = withContext(io) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val displayName = "PenPop_$timestamp${options.format.extension}"

        // minSdk is 29, so the scoped MediaStore path is the only one; it needs no permission.
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, options.format.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PenPop")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: error("Failed to insert MediaStore entry for $displayName")

        try {
            // Open first, then write: writeToStream's result is null for a PNG by
            // design (no line mode), so testing the whole expression for null
            // read every finished PNG as "no stream" and deleted it (#49).
            val stream = resolver.openOutputStream(uri)
                ?: error("Failed to open output stream for $uri")
            val lineMode = stream.use { writeToStream(drawing, options, it) }

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            return@withContext ExportResult(
                uri = uri,
                file = null,
                displayName = displayName,
                format = options.format,
                lineMode = lineMode,
            )
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /**
     * Exports drawing to a cache file for sharing.
     *
     * Reuses a fixed file name per format and clears any previous exports first
     * so shared copies do not accumulate in app storage and match PRIVACY.md.
     */
    suspend fun exportToCache(
        context: Context,
        drawing: Drawing,
        options: ExportOptions = ExportOptions(),
        io: CoroutineDispatcher = Dispatchers.IO,
    ): File = withContext(io) {
        val dir = File(context.filesDir, EXPORTS_DIR)
        if (dir.exists() && !dir.isDirectory) {
            throw IOException("Exports path is not a directory: $dir")
        }
        dir.mkdirs()
        dir.listFiles()?.forEach { it.deleteRecursively() }
        val file = File(dir, "$SHARE_FILE_BASE${options.format.extension}")
        FileOutputStream(file).use { stream ->
            writeToStream(drawing, options, stream)
        }
        file
    }

    /**
     * Removes any temporary files left in the share export folder.
     * Called on "reset everything" so flattened copies do not outlive deleted drawings.
     */
    suspend fun clearExports(
        context: Context,
        io: CoroutineDispatcher = Dispatchers.IO,
    ) = withContext(io) {
        val dir = File(context.filesDir, EXPORTS_DIR)
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    private const val EXPORTS_DIR = "exports"
    private const val SHARE_FILE_BASE = "PenPop_export"

    private fun blend(src: Int, dst: Int, a: Int): Int {
        val inv = 255 - a
        fun ch(shift: Int) =
            ((((src ushr shift) and 0xFF) * a + ((dst ushr shift) and 0xFF) * inv) / 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun blendOverTransparent(src: Int, dst: Int, alphaMultiplier: Float): Int {
        val srcA = (((src ushr 24) and 0xFF) * alphaMultiplier).toInt()
        val dstA = (dst ushr 24) and 0xFF
        val outA = srcA + (dstA * (255 - srcA)) / 255
        if (outA == 0) return 0
        fun ch(shift: Int): Int {
            val s = (src ushr shift) and 0xFF
            val d = (dst ushr shift) and 0xFF
            return (s * srcA + d * dstA * (255 - srcA) / 255) / outA
        }
        return (outA shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun applyAlpha(color: Int, alphaMultiplier: Float): Int {
        val a = (((color ushr 24) and 0xFF) * alphaMultiplier).toInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
