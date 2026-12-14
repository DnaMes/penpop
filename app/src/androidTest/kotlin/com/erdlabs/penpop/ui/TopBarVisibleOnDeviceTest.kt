// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.canvas.DrawingView
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The top bar must be painted, not merely present.
 *
 * It vanished from the drawing screen for days while every cheap check said it
 * was fine: it composed, it measured, it positioned at (0,0) with a real size,
 * its colours resolved, and `uiautomator dump` listed all twelve buttons at
 * correct, tappable bounds. Only the pixels were missing.
 *
 * The cause is that the canvas is an [AndroidView]. Compose hands real Android
 * Views to the host ViewGroup, which draws them after everything Compose drew
 * itself, whatever the sibling order says — so the canvas painted over the bar.
 * `Modifier.zIndex` on the bar is what puts it back.
 *
 * A semantics assertion would have passed throughout and caught nothing, so
 * this test reads pixels. It fails if the row of icons is blank again.
 */
@RunWith(AndroidJUnit4::class)
class TopBarVisibleOnDeviceTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun the_top_bar_is_painted_above_the_canvas() {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopBar(
                        modifier = Modifier.zIndex(1f),
                        onUndo = {},
                        onRedo = {},
                        onNew = {},
                        onClear = {},
                        onExport = {},
                        onOpenGallery = {},
                        onOpenSettings = {},
                    )
                    AndroidView(
                        factory = { DrawingView(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        compose.waitForIdle()

        val shot = compose.onRoot().captureToImage().asAndroidBitmap()
        assertThat(darkPixelsInTopBar(shot)).isGreaterThan(MIN_ICON_PIXELS)
    }

    @Test
    fun the_top_bar_inside_animated_visibility_is_painted_above_the_canvas() {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                Column(modifier = Modifier.fillMaxSize()) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = true,
                        modifier = Modifier.zIndex(1f),
                    ) {
                        TopBar(
                            modifier = Modifier.zIndex(1f),
                            onUndo = {},
                            onRedo = {},
                            onNew = {},
                            onClear = {},
                            onExport = {},
                            onOpenGallery = {},
                            onOpenSettings = {},
                        )
                    }
                    AndroidView(
                        factory = { DrawingView(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        compose.waitForIdle()

        val shot = compose.onRoot().captureToImage().asAndroidBitmap()
        assertThat(darkPixelsInTopBar(shot)).isGreaterThan(MIN_ICON_PIXELS)
    }

    /**
     * Counts icon-dark pixels across the band the bar occupies.
     *
     * The bar's own fill is near-white, so anything appreciably darker in that
     * band is an icon. Sampling every fourth pixel keeps the test quick; the
     * threshold sits far below a healthy count and far above the zero a
     * regression produces.
     */
    private fun darkPixelsInTopBar(shot: Bitmap): Int {
        val bottom = (shot.height * BAND_FRACTION).toInt().coerceAtMost(shot.height)
        var dark = 0
        for (x in 0 until shot.width step 4) {
            for (y in 0 until bottom step 2) {
                val p = shot.getPixel(x, y)
                val sum = (p shr 16 and 0xFF) + (p shr 8 and 0xFF) + (p and 0xFF)
                if (sum < DARK_SUM) dark++
            }
        }
        return dark
    }

    private companion object {
        /** The bar is 56 dp of a full-height root; a sixth covers it on any device. */
        const val BAND_FRACTION = 1.0 / 6.0

        /** Sum of R+G+B below which a pixel counts as icon rather than background. */
        const val DARK_SUM = 430

        /** A drawn bar yields hundreds; the regression yields exactly zero. */
        const val MIN_ICON_PIXELS = 50
    }
}
