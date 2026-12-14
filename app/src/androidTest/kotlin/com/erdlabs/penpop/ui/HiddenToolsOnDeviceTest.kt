// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.R
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.tools.Palette
import com.erdlabs.penpop.tools.ToolKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Hiding a tool has to remove it, not merely remember the wish.
 *
 * `hiddenTools` was stored and read by nothing: a parent could switch "Formen"
 * off, watch the shapes stay exactly where they were, and reasonably conclude
 * the settings screen was decorative. Three settings shared that shape; this
 * pins the one covering the rail and the top bar.
 *
 * Deliberately asserts both directions. A test that only checks the hidden case
 * would pass against a rail that renders nothing at all.
 *
 * Labels are looked up rather than typed. They used to be German literals,
 * which held only because these devices resolve resources as de_DE — note that
 * `getprop persist.sys.locale` reports `en-US` on an emulator, so the system
 * property is not the thing that decides. On a device that genuinely resolved
 * English, every one of those literals would have missed and the failure would
 * have read as "the button is gone" rather than "the test is in the wrong
 * language".
 */
@RunWith(AndroidJUnit4::class)
class HiddenToolsOnDeviceTest {

    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun label(id: Int): String = context.getString(id)

    @Test
    fun the_shapes_section_disappears_when_it_is_hidden() {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                ToolRail(
                    tool = ToolKind.BRUSH,
                    colour = Palette.DEFAULT,
                    hiddenTools = setOf(AppPreferences.TOOL_SHAPES),
                    onTool = {},
                    onColour = {},
                    onOpenColours = {},
                )
            }
        }
        compose.waitForIdle()

        // The three shapes and the snapping magnet live behind one "Shapes" button.
        compose.onNodeWithContentDescription(label(R.string.settings_tool_shapes)).assertDoesNotExist()
        // The brush must survive: hiding shapes is not hiding the app.
        compose.onNodeWithContentDescription(label(R.string.brush_pen)).assertIsDisplayed()
    }

    @Test
    fun the_shapes_section_is_there_when_nothing_is_hidden() {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                ToolRail(
                    tool = ToolKind.BRUSH,
                    colour = Palette.DEFAULT,
                    hiddenTools = emptySet(),
                    onTool = {},
                    onColour = {},
                    onOpenColours = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription(label(R.string.settings_tool_shapes)).assertIsDisplayed()
    }

    @Test
    fun the_top_bar_drops_the_tools_it_is_told_to_hide() {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                TopBar(
                    hiddenTools = setOf(
                        AppPreferences.TOOL_EXPORT,
                        AppPreferences.TOOL_REFERENCE,
                    ),
                    onUndo = {},
                    onRedo = {},
                    onNew = {},
                    onClear = {},
                    onExport = {},
                    onOpenGallery = {},
                    onOpenSettings = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription(label(R.string.topbar_export)).assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.topbar_reference)).assertDoesNotExist()
        // Undo is not hideable and must stay: a child needs a way back.
        compose.onNodeWithContentDescription(label(R.string.topbar_undo)).assertIsDisplayed()
    }
}
