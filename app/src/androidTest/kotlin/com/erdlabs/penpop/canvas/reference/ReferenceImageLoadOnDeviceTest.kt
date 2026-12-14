// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas.reference

import android.graphics.Bitmap
import android.net.Uri
import android.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * Issue #43: a photo that cannot be opened must come back as null (so the
 * dialog can say so), and a sideways phone photo must come back upright and
 * within the size budget. Needs the real decoder, so it runs on a device.
 */
class ReferenceImageLoadOnDeviceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun jpeg(name: String, width: Int, height: Int, orientation: Int): Uri {
        val file = File(context.cacheDir, name)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        ExifInterface(file.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        return Uri.fromFile(file)
    }

    @Test
    fun a_sideways_photo_is_rotated_upright_and_downsampled() {
        // Stored 4000x1000 with "rotate 90": it is really a 1000x4000 portrait photo.
        val uri = jpeg("sideways.jpg", 4000, 1000, ExifInterface.ORIENTATION_ROTATE_90)
        val bitmap = ReferenceImageHelper.loadBitmapFromUri(context, uri)
        assertThat(bitmap).isNotNull()
        assertThat(bitmap!!.height).isGreaterThan(bitmap.width)
        assertThat(maxOf(bitmap.width, bitmap.height)).isAtMost(2560)
    }

    @Test
    fun a_file_that_is_not_an_image_loads_as_null() {
        val file = File(context.cacheDir, "not-an-image.jpg").apply { writeText("hello") }
        assertThat(ReferenceImageHelper.loadBitmapFromUri(context, Uri.fromFile(file))).isNull()
    }
}
