// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.erdlabs.penpop.R
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.export.DrawingExporter
import com.erdlabs.penpop.export.ExportFormat
import com.erdlabs.penpop.export.ExportOptions
import com.erdlabs.penpop.persistence.DrawingStore

/**
 * Exports a drawing and hands it to the system share sheet.
 *
 * Supports exporting and sharing as PNG or SVG with selectable options.
 *
 * The file goes through a [FileProvider]. A raw `file://` URI throws
 * `FileUriExposedException` on API 24+, and the provider's path list is limited
 * to the export folder so sharing one picture cannot expose every saved
 * drawing.
 */
suspend fun shareDrawing(
    context: Context,
    store: DrawingStore,
    drawing: Drawing,
    options: ExportOptions = ExportOptions(),
) {
    // A failure propagates: the caller shows it. Swallowing it here closed the
    // dialog and left the child with no sign that anything went wrong.
    val file = DrawingExporter.exportToCache(context, drawing, options)

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )

    val send = Intent(Intent.ACTION_SEND).apply {
        type = options.format.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    val title = context.getString(
        if (options.format == ExportFormat.SVG) R.string.share_svg else R.string.share_picture
    )
    val chooser = Intent.createChooser(send, title).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}
