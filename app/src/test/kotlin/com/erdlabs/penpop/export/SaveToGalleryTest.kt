// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.document.Drawing
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Saving to the gallery (#49).
 *
 * `saveToGallery` had no test at all, which is how a PNG that was written
 * perfectly was reported as "failed to open output stream" and deleted again:
 * the writer's result is null for a PNG by design, and the caller read null as
 * "no stream". These go through a stand-in for the media provider.
 */
@RunWith(RobolectricTestRunner::class)
class SaveToGalleryTest {

    @get:Rule val temp = TemporaryFolder()

    /** Hands out one file per insert and records what became of it. */
    private class FakeMedia(private val dir: File, private val openable: Boolean = true) : ContentProvider() {
        val deleted = mutableListOf<Uri>()
        val files = mutableMapOf<Uri, File>()
        override fun onCreate() = true
        override fun insert(uri: Uri, values: ContentValues?): Uri {
            val name = values?.getAsString("_display_name") ?: "x"
            return Uri.parse("content://media/external_primary/images/media/${files.size + 1}").also {
                files[it] = File(dir, name)
            }
        }
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            if (!openable) return null
            return ParcelFileDescriptor.open(files.getValue(uri), ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE)
        }
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            deleted += uri; files[uri]?.delete(); return 1
        }
        override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?) = 1
        override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
        override fun getType(uri: Uri): String? = null
    }

    /** Attached, as the system does it; an unattached provider fails inside ContentProvider. */
    private fun register(media: FakeMedia) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        media.attachInfo(context, android.content.pm.ProviderInfo().apply { authority = "media"; exported = true })
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("media", media)
    }

    @Test
    fun `a png is written and kept`() {
        val media = FakeMedia(temp.root)
        register(media)

        val result = runBlocking {
            DrawingExporter.saveToGallery(
                ApplicationProvider.getApplicationContext(), Drawing.createKidMode(20, 16), ExportOptions(format = ExportFormat.PNG),
            )
        }

        assertThat(media.deleted).isEmpty()
        val file = media.files.getValue(result.uri!!)
        assertThat(file.readBytes().take(4)).containsExactly(0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte()).inOrder()
        assertThat(result.lineMode).isNull()
    }

    @Test
    fun `an svg is written and kept`() {
        val media = FakeMedia(temp.root)
        register(media)

        val result = runBlocking {
            DrawingExporter.saveToGallery(
                ApplicationProvider.getApplicationContext(), Drawing.createKidMode(20, 16), ExportOptions(format = ExportFormat.SVG),
            )
        }

        assertThat(media.deleted).isEmpty()
        assertThat(media.files.getValue(result.uri!!).readText()).contains("<svg")
    }

    @Test
    fun `a stream that cannot be opened is still an error and the entry is removed`() {
        val media = FakeMedia(temp.root, openable = false)
        register(media)

        val failure = runCatching {
            runBlocking {
                DrawingExporter.saveToGallery(
                    ApplicationProvider.getApplicationContext(), Drawing.createKidMode(20, 16), ExportOptions(format = ExportFormat.PNG),
                )
            }
        }.exceptionOrNull()

        assertThat(failure).isNotNull()
        assertThat(media.deleted).hasSize(1)
    }
}
