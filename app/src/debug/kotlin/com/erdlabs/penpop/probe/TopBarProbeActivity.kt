// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.probe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.erdlabs.penpop.ui.PenPopTheme
import com.erdlabs.penpop.ui.TopBar

/**
 * Renders [TopBar] and nothing else.
 *
 * The bar disappeared from the drawing screen: it composes, it is positioned at
 * (0,0) with a real size, its colours resolve correctly, and not one of its
 * pixels reaches the screen — not even when the whole surface is forced to
 * solid red. Everything downstream of that was ruled out one modifier at a
 * time, which is the wrong direction to search in.
 *
 * This splits the question in half instead. If the bar draws here, the fault is
 * in how PaintScreen nests it. If it does not draw here either, the fault is in
 * TopBar itself and the rest of the app is innocent.
 *
 * The green and blue bands above and below are the control: they use the same
 * Column, so if the bands paint and the bar does not, the bar is the outlier.
 *
 *   adb shell am start -n com.erdlabs.penpop/.probe.TopBarProbeActivity
 */
class TopBarProbeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PenPopTheme(darkTheme = false) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Band(Color(0xFF00FF00))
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
                        Band(Color(0xFF0000FF))
                        // The one structural thing PaintScreen has that this
                        // probe did not: the DrawingView, hosted in an
                        // AndroidView, filling the rest of the Column.
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { ctx ->
                                com.erdlabs.penpop.canvas.DrawingView(ctx)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Band(colour: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .background(colour),
    )
}
