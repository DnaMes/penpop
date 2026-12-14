// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.Palette
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The brush dialog (#3, #4). Landscape at 960x600 dp is the window of a 1920x1200
 * tablet at 240 dpi, where the unscrollable body used to clip the smoothing row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w960dp-h600dp-land-hdpi")
class BrushSettingsDialogTest {

    @get:Rule val compose = createComposeRule()

    private fun show(stabilization: Float) {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                BrushSettingsDialog(
                    currentType = BrushType.PEN,
                    currentSizeDp = 6f,
                    currentOpacity = 1f,
                    currentStabilization = stabilization,
                    colour = Palette.DEFAULT,
                    onApply = { _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `smoothing off shows a single percent sign`() {
        show(0f)
        compose.onNodeWithText("Off (0%)").assertExists()
    }

    @Test
    fun `smoothing at maximum shows a single percent sign`() {
        show(1f)
        compose.onNodeWithText("Maximum (100%)").assertExists()
    }

    @Test
    fun `the whole body is reachable in short landscape`() {
        show(0.5f)
        // Without a scrolling body the smoothing row lies past the dialog's bottom edge.
        compose.onNode(hasScrollAction()).assertExists()
        compose.onNodeWithText("Smoothing (tremor reduction)").performScrollTo().assertIsDisplayed()
    }
}
