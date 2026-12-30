// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.R
import com.erdlabs.penpop.canvas.DrawingView
import com.erdlabs.penpop.tools.ToolKind
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Android may end the app in the background and rebuild it from the saved
 * instance state. `recreate()` takes the same path. The child must find the tool
 * and colour they left, and must not be asked again who is drawing.
 */
@RunWith(AndroidJUnit4::class)
class ReturnToDrawingOnDeviceTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun tool_and_colour_survive_a_rebuild_and_the_start_question_stays_away() {
        compose.waitForIdle()
        val kids = compose.onAllNodesWithText(context.getString(R.string.mode_kid_title))
        if (kids.fetchSemanticsNodes().isNotEmpty()) kids[0].performClick()
        compose.waitForIdle()
        val red = context.getString(R.string.rail_colour, context.getString(R.string.colour_red))
        compose.onNodeWithContentDescription(red).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.tool_eraser)).performClick()
        compose.waitForIdle()

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()

        val view = findDrawingView(compose.activity.window.decorView)!!
        assertThat(view.tool).isEqualTo(ToolKind.ERASER)
        assertThat(view.brushColor).isEqualTo(0xFFE53935.toInt())
        assertThat(kids.fetchSemanticsNodes()).isEmpty()
    }

    private fun findDrawingView(root: View): DrawingView? {
        if (root is DrawingView) return root
        if (root !is ViewGroup) return null
        return (0 until root.childCount).firstNotNullOfOrNull { findDrawingView(root.getChildAt(it)) }
    }
}
