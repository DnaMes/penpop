// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import androidx.test.platform.app.InstrumentationRegistry
import com.erdlabs.penpop.document.Drawing
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** The real MediaStore, not a stand-in (#49): a saved PNG must exist and be a PNG. */
class SaveToGalleryOnDeviceTest {

    @Test
    fun aPngSavedToTheGalleryCanBeReadBack() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val result = runBlocking {
            DrawingExporter.saveToGallery(context, Drawing.createKidMode(64, 48), ExportOptions(format = ExportFormat.PNG))
        }
        assertNotNull("no uri", result.uri)
        val uri = result.uri!!
        try {
            val head = context.contentResolver.openInputStream(uri)!!.use { s -> ByteArray(4).also { s.read(it) } }
            assertArrayEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), head)
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }
}
