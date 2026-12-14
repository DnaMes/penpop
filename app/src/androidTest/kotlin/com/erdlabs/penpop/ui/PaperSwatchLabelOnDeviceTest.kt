// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.persistence.PaperColour
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The paper colours have names, not just colours.
 *
 * They were three unlabelled circles: to anything that cannot see the swatch —
 * a screen reader, and this test — the paper colour was unreachable, because
 * nothing about a coloured `Box` says which colour it is. Found while moving
 * the settings screen's text into resources, which is a different job; a
 * control with no accessible name is a defect on its own.
 *
 * Every colour is asserted rather than one, so the labels cannot all resolve to
 * the same string and still pass.
 */
@RunWith(AndroidJUnit4::class)
class PaperSwatchLabelOnDeviceTest {

    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun every_paper_colour_is_named() {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                SettingsScreen(
                    prefs = AppPreferences(context),
                    isDarkMode = false,
                    onToggleDarkMode = {},
                    onToggleOrientation = {},
                    onOpenAbout = {},
                    onLockModeOn = {},
                    onProModeChanged = {},
                    onResetAll = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()

        for (colour in PaperColour.entries) {
            compose.onNodeWithContentDescription(context.getString(colour.label))
                .assertIsDisplayed()
        }
    }

    @Test
    fun the_names_are_distinct() {
        // A single shared label would satisfy the test above while leaving the
        // control just as unusable.
        val names = PaperColour.entries.map { context.getString(it.label) }

        assert(names.toSet().size == names.size) { "duplicate paper labels: $names" }
    }

    @Test
    fun the_stored_constant_names_are_not_the_displayed_ones() {
        // The enum constant is written to preferences; the label is shown.
        // Keeping them separate is what stops a translation from rewriting
        // stored data — worth pinning, because collapsing the two is the
        // obvious-looking simplification.
        for (colour in PaperColour.entries) {
            val shown = context.getString(colour.label)
            assert(shown != colour.name) {
                "${colour.name} displays its own constant name; a translation would change stored data"
            }
        }
    }

    @Test
    fun the_chosen_paper_swatch_reports_selected_to_talkback() {
        // Selection is a ring on the paper colour, not a solid primary fill
        // (#87). TalkBack still needs selected=true on the chosen swatch.
        val prefs = AppPreferences(context)
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                SettingsScreen(
                    prefs = prefs,
                    isDarkMode = false,
                    onToggleDarkMode = {},
                    onToggleOrientation = {},
                    onOpenAbout = {},
                    onLockModeOn = {},
                    onProModeChanged = {},
                    onResetAll = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()

        val chosen = prefs.paperColour
        for (colour in PaperColour.entries) {
            val node = compose.onNodeWithContentDescription(context.getString(colour.label))
            if (colour == chosen) node.assertIsSelected() else node.assertIsNotSelected()
        }
    }

}
