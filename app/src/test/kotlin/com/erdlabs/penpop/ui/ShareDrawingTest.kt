// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.document.Drawing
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
}
