// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.export.DrawingExporter
import com.erdlabs.penpop.export.ExportFormat
import com.erdlabs.penpop.export.ExportOptions
import com.erdlabs.penpop.persistence.DrawingStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException

/**
 * A share that cannot produce its file has to say so. It used to log and
 * return, so the dialog closed and nothing at all happened (#79).
 */
@RunWith(RobolectricTestRunner::class)
class ShareDrawingTest {

    @get:Rule val temp = TemporaryFolder()

    @Test
    fun aFailedExportReachesTheCallerInsteadOfEndingQuietly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // A plain file where the export folder belongs: the export cannot open
        // its output, the way a full or read-only disk cannot.
        val exports = File(context.filesDir, "exports").apply {
            deleteRecursively()
            parentFile?.mkdirs()
            writeText("not a folder")
        }

        var thrown: Throwable? = null
        try {
            runBlocking { shareDrawing(context, DrawingStore(temp.root), Drawing.createKidMode(20, 16)) }
        } catch (e: IOException) {
            thrown = e
        } finally {
            exports.delete()
        }

        assertThat(thrown).isNotNull()
    }

    @Test
    fun repeatedExportsOverwriteInsteadOfAccumulatingFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exports = File(context.filesDir, "exports")
        exports.deleteRecursively()
        val drawing = Drawing.createKidMode(20, 16)

        try {
            runBlocking {
                val first = DrawingExporter.exportToCache(context, drawing, ExportOptions(format = ExportFormat.PNG))
                val second = DrawingExporter.exportToCache(context, drawing, ExportOptions(format = ExportFormat.SVG))
                val third = DrawingExporter.exportToCache(context, drawing, ExportOptions(format = ExportFormat.PNG))

                assertThat(first.name).isEqualTo("PenPop_export.png")
                assertThat(second.name).isEqualTo("PenPop_export.svg")
                assertThat(third.name).isEqualTo("PenPop_export.png")
                assertThat(exports.listFiles()?.map { it.name }).containsExactly("PenPop_export.png")
            }
        } finally {
            exports.deleteRecursively()
        }
    }

    @Test
    fun clearExportsRemovesSharedFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exports = File(context.filesDir, "exports")
        exports.deleteRecursively()
        val drawing = Drawing.createKidMode(20, 16)

        try {
            runBlocking {
                DrawingExporter.exportToCache(context, drawing, ExportOptions(format = ExportFormat.PNG))
                assertThat(exports.listFiles()).isNotEmpty()

                DrawingExporter.clearExports(context)
                assertThat(exports.listFiles()?.toList().orEmpty()).isEmpty()
            }
        } finally {
            exports.deleteRecursively()
        }
    }
}
