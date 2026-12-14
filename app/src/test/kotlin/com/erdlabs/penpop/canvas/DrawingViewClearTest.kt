// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.document.LayerRole
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class DrawingViewClearTest {

    @Test
    fun `clearCanvas clears paint and line while keeping background template and is undoable`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val view = DrawingView(context)
        view.layout(0, 0, 100, 100)
        ShadowLooper.idleMainLooper()

        // 1. Add background reference template
        val bgBitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        bgBitmap.eraseColor(0xFF334155.toInt())
        view.importReferenceImage(bgBitmap, opacity = 0.5f)

        // 2. Put some pixels on PAINT and LINE
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val paintLayer = view.drawing.layerOf(LayerRole.PAINT)
        val lineLayer = view.drawing.layerOf(LayerRole.LINE)
        paintLayer.bitmap.setPixel(10, 10, red)
        lineLayer.bitmap.setPixel(20, 20, blue)

        assertThat(view.hasReferenceImage()).isTrue()
        assertThat(paintLayer.bitmap.getPixel(10, 10)).isEqualTo(red)
        assertThat(lineLayer.bitmap.getPixel(20, 20)).isEqualTo(blue)

        // 3. Clear canvas
        val cleared = view.clearCanvas()
        assertThat(cleared).isTrue()
        ShadowLooper.idleMainLooper()

        // Background template must still exist!
        assertThat(view.hasReferenceImage()).isTrue()
        // Paint and line must be cleared (transparent 0)
        assertThat(paintLayer.bitmap.getPixel(10, 10)).isEqualTo(0)
        assertThat(lineLayer.bitmap.getPixel(20, 20)).isEqualTo(0)

        // 4. Undo the clear
        view.undo()
        ShadowLooper.idleMainLooper()

        // Drawing must be restored!
        assertThat(paintLayer.bitmap.getPixel(10, 10)).isEqualTo(red)
        assertThat(lineLayer.bitmap.getPixel(20, 20)).isEqualTo(blue)
        assertThat(view.hasReferenceImage()).isTrue()
    }
}
