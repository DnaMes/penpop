// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Keeps a dialog off the screen edge and clear of system bars.
 *
 * At 640x360 dp the Material dialog used to fill the short axis and clip its
 * own corners (settings, export, colour picker — #87). A fixed edge inset plus
 * a height cap (so the body scrolls instead of growing past the window) plus
 * the safe-drawing insets is enough: tablets keep their spare space, phones and
 * split-screen keep a readable frame.
 *
 * `@Composable` because [WindowInsets.safeDrawing] and the configuration are
 * composition-local.
 */
@Composable
fun Modifier.dialogSafeFrame(): Modifier {
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp - Dimens.DIALOG_EDGE * 2
    return this
        .padding(Dimens.DIALOG_EDGE)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .heightIn(max = maxHeight)
}

/**
 * Cap for an [AlertDialog] text body so it scrolls inside the frame instead of
 * growing past the window. Half the short screen axis leaves room for title and
 * buttons on 640x360 dp landscape (#87).
 */
@Composable
fun dialogBodyMaxHeight() =
    LocalConfiguration.current.screenHeightDp.dp * 0.5f

/**
 * Fades the bottom of a scrollable column while more content lies below it.
 *
 * Deliberately not a scrollbar: a six-year-old does not read one, and a parent
 * on a short screen needs the hint more than the precision. Drawn only while
 * there is somewhere left to scroll, so on a tall screen where everything fits
 * it costs nothing and shows nothing.
 */
fun Modifier.fadingBottomEdge(state: ScrollState): Modifier =
    this
        // Forces an offscreen layer, without which the DstIn blend has nothing to
        // punch through.
        .graphicsLayer { alpha = 0.99f }
        .drawWithContent {
            drawContent()
            if (state.value < state.maxValue) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startY = size.height - FADE_HEIGHT_PX,
                        endY = size.height,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/** Tall enough to read as a fade rather than as a rendering fault. */
private const val FADE_HEIGHT_PX = 48f
