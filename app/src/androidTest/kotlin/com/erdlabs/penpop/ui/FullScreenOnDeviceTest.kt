// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Full screen in the live Activity: the bars go, the palette opens from the tab
 * and from Back, a tap on the exit does not leave, holding it does.
 */
@RunWith(AndroidJUnit4::class)
class FullScreenOnDeviceTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun label(id: Int): String = context.getString(id)

    /**
     * The start screen asks "Who is drawing today?" and its window covers the top
     * bar and the tab. Whether it is open depends on the preferences the
     * tests before this one left behind, so close it by choosing the kids
     * workspace; the CI log of the failing runs shows a second window of
     * exactly that size.
     */
    private fun dismissWorkspacePicker() {
        val kids = compose.onAllNodesWithText(label(R.string.mode_kid_title))
        if (kids.fetchSemanticsNodes().isNotEmpty()) {
            kids[0].performClick()
            compose.waitForIdle()
        }
    }

    /**
     * Waits until the node is on screen, then asserts it. On the slow CI emulator
     * a control can exist in the tree before it is displayed, while a fast local
     * emulator never shows that.
     */
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.awaitDisplayed() {
        try {
            compose.waitUntil(timeoutMillis = 5_000) { runCatching { assertIsDisplayed() }.isSuccess }
        } catch (_: androidx.compose.ui.test.ComposeTimeoutException) {
            // Fall through: the assertion below fails with the real message.
        }
        assertIsDisplayed()
    }

    @Test
    fun full_screen_hides_the_bars_and_only_a_held_button_leaves_it() {
        // This test fails now and then on the slow CI emulator and never on a
        // fast local emulator. When it does, the log has to say what was on screen, so the
        // semantics tree is attached to the failure.
        try {
            runFullScreen()
        } catch (e: Throwable) {
            // More than one root (the activity and a dialog) makes onRoot() fail, so
            // every root is printed on its own.
            val tree = runCatching {
                val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
                (0 until roots.fetchSemanticsNodes().size).joinToString("\n") { i ->
                    "root #$i:\n" + roots[i].printToString(maxDepth = 12)
                }
            }.getOrElse { "(tree unavailable: ${it.message})" }
            throw AssertionError("${e.message}\n--- semantics tree at the failure ---\n$tree", e)
        }
    }

    private fun runFullScreen() {
        compose.waitForIdle()
        dismissWorkspacePicker()

        val enter = compose.onNodeWithContentDescription(label(R.string.topbar_full_screen))
        enter.assertIsDisplayed()
        enter.performClick()
        compose.waitForIdle()
        enter.assertDoesNotExist()

        val tab = compose.onNodeWithContentDescription(label(R.string.palette_open))
        val exit = compose.onNodeWithText(label(R.string.palette_exit))
        // The top edge belongs to the system: Android tablets draw their window
        // handle there and take the touches (issue #13).
        tab.awaitDisplayed()
        val root = compose.onAllNodes(isRoot())[0].fetchSemanticsNode().boundsInRoot
        assertTrue(tab.fetchSemanticsNode().boundsInRoot.top > root.height / 4)

        tab.performClick()
        exit.awaitDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        exit.assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        exit.awaitDisplayed()

        exit.performTouchInput { down(center); advanceEventTime(200); up() }
        compose.waitForIdle()
        exit.assertIsDisplayed()

        exit.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        enter.awaitDisplayed()
    }
}
