// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.R
import com.erdlabs.penpop.tools.Palette
import com.erdlabs.penpop.tools.ToolKind
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every tool has to be on screen without scrolling.
 *
 * The rail was one column of up to eight 48 dp buttons, which needs 615 dp. A
 * emulator gives it about 330 dp once the status bar and the top bar are
 * gone, so the lower half sat below the fold behind a scroll. An adult finds it
 * by dragging; a six-year-old does not know there is anything to drag, so a
 * tool they cannot see is a tool they do not have.
 *
 * The arithmetic that picks the layout is unit-tested in `RailMetricsTest`.
 * This is the part that arithmetic cannot settle: what Compose actually put on
 * the screen at a given height.
 */
@RunWith(AndroidJUnit4::class)
class RailFitsOnDeviceTest {

    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    // Scrolls the window around the rail, not the rail's own column (#89).
    private val windowScroll = ScrollState(0)

    private fun label(id: Int): String = context.getString(id)

    /** Content descriptions of every control the rail must show. */
    private val everyTool = listOf(
        R.string.tool_eraser,
        R.string.tool_fill,
        R.string.tool_colour_tools,
        R.string.tool_text,
    )

    private fun railInAHeightOf(heightDp: Int) {
        compose.setContent {
            PenPopTheme(darkTheme = false) {
                // The scroll lets the rail keep the height under test even when the
                // window is shorter (a 387 dp landscape window cannot show 760 dp);
                // a test then scrolls the window to what it asserts on (#89).
                Box(Modifier.fillMaxSize().verticalScroll(windowScroll)) {
                    Box(Modifier.height(heightDp.dp)) {
                        ToolRail(
                            tool = ToolKind.BRUSH,
                            colour = Palette.DEFAULT,
                            onTool = {},
                            onColour = {},
                            onOpenColours = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun every_tool_is_on_screen_in_the_height_an_emulator_gives_the_rail() {
        // 330 dp: 411 dp of screen, less the status bar and the 52 dp top bar.
        railInAHeightOf(330)
        everyTool.forEach { id ->
            compose.onNodeWithContentDescription(label(id), substring = true)
                .assertIsDisplayed()
        }
    }

    @Test
    fun the_colour_picker_is_reachable_at_that_height_too() {
        // The control that had to give up its full-height row for the rail to
        // fit. Shrinking it to swatch size is only acceptable if it is still
        // there and still displayed.
        railInAHeightOf(330)
        compose.onNodeWithContentDescription(
            label(R.string.rail_more_colours).substringBefore("%"),
            substring = true,
        ).assertIsDisplayed()
    }

    @Test
    fun every_tool_is_on_screen_on_a_tablet_sized_rail_as_well() {
        // The tablet keeps the one-column layout; this is the no-regression
        // half, so a fix for the small screen cannot quietly break the big one.
        railInAHeightOf(760)
        everyTool.forEach { id ->
            compose.onNodeWithContentDescription(label(id), substring = true)
                .assertIsDisplayed()
        }
    }

    private fun swatch(name: Int): String = context.getString(R.string.rail_colour, context.getString(name))

    @Test
    fun a_tablet_sized_rail_shows_twelve_quick_colours() {
        // 760 dp: an 800 dp tablet less the 40 dp top bar.
        // #51: the roomy layout takes the longest quick palette it can fit.
        railInAHeightOf(760)
        compose.onNodeWithContentDescription(swatch(R.string.colour_black)).assertIsDisplayed()
        // The 12th swatch sits below the fold of a window shorter than the rail.
        compose.runOnIdle { runBlocking { windowScroll.scrollTo(windowScroll.maxValue) } }
        compose.onNodeWithContentDescription(swatch(R.string.colour_skin_medium)).assertIsDisplayed()
    }

    @Test
    fun a_small_rail_keeps_the_six_it_always_had() {
        railInAHeightOf(330)
        compose.onNodeWithContentDescription(swatch(R.string.colour_blue)).assertIsDisplayed()
        compose.onNodeWithContentDescription(swatch(R.string.colour_orange)).assertDoesNotExist()
    }
}
