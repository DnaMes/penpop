// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.R
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies the startup mode selection dialog ("Wer malt heute?"):
 * - Title and choices are displayed.
 * - Selecting "Kind" chooses Kid mode.
 * - Selecting "Profi" chooses Pro mode.
 */
@RunWith(AndroidJUnit4::class)
class ModeSelectionOnDeviceTest {

    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun label(id: Int): String = context.getString(id)

    @Test
    fun dialog_displays_title_and_selects_kid_mode() {
        var selectedPro: Boolean? = null
        var selectedAskAlways: Boolean? = null

        compose.setContent {
            PenPopTheme(darkTheme = false) {
                ModeSelectionDialog(
                    initialProMode = false,
                    initialAskAlways = true,
                    onSelectMode = { pro, ask ->
                        selectedPro = pro
                        selectedAskAlways = ask
                    },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(label(R.string.mode_dialog_title)).assertIsDisplayed()

        // Click Kid Mode card
        // The whole description: the Pro card's subtitle mentions Kids too.
        val kidDesc = "${label(R.string.mode_kid_title)}: ${label(R.string.mode_kid_subtitle)}"
        compose.onNodeWithContentDescription(kidDesc).assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertThat(selectedPro).isFalse()
        assertThat(selectedAskAlways).isTrue()
    }

    @Test
    fun dialog_selects_pro_mode_when_clicked() {
        var selectedPro: Boolean? = null
        var selectedAskAlways: Boolean? = null

        compose.setContent {
            PenPopTheme(darkTheme = false) {
                ModeSelectionDialog(
                    initialProMode = false,
                    initialAskAlways = true,
                    onSelectMode = { pro, ask ->
                        selectedPro = pro
                        selectedAskAlways = ask
                    },
                )
            }
        }
        compose.waitForIdle()

        // Click Pro Mode card
        val proDesc = "${label(R.string.mode_pro_title)}: ${label(R.string.mode_pro_subtitle)}"
        compose.onNodeWithContentDescription(proDesc).assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertThat(selectedPro).isTrue()
        assertThat(selectedAskAlways).isTrue()
    }
}
