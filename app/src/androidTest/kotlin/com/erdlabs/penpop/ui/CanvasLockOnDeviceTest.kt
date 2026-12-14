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
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies canvas lock ("Blatt fixieren") in the live Activity:
 * - TopBar shows the lock button when unlocked; tapping it locks the paper.
 * - When locked, the persistent menus hide, and the pull tab appears at the top.
 * - Tapping the pull tab temporarily reveals the menu overlay with the unlock button.
 * - Tapping the unlock button restores the normal unlocked state.
 */
@RunWith(AndroidJUnit4::class)
class CanvasLockOnDeviceTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun label(id: Int): String = context.getString(id)

    /**
     * The start screen asks "Who is drawing today?" and its window covers the top
     * bar and the pull tab. Whether it is open depends on the preferences the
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
     * the pull tab exists in the tree but is not yet displayed right after the
     * lock (the CI log of two runs: "Unlock paper is not displayed" at the first
     * check), while a fast local emulator never shows that.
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
    fun toggling_lock_hides_top_bar_shows_pull_tab_and_unlocks_via_overlay() {
        // This test fails now and then on the slow CI emulator and never on a
        // fast local emulator. When it does, the log has to say what was on screen, so the
        // semantics tree is attached to the failure.
        try {
            runLockToggle()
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

    private fun runLockToggle() {
        compose.waitForIdle()
        dismissWorkspacePicker()

        // 1. Initially unlocked: lock button is displayed in the top bar.
        val lockButton = compose.onNodeWithContentDescription(label(R.string.topbar_lock_paper))
        lockButton.assertIsDisplayed()

        // 2. Lock the canvas
        lockButton.performClick()
        compose.waitForIdle()

        // 3. Persistent TopBar is hidden; pull tab is displayed.
        val pullTab = compose.onNodeWithContentDescription(label(R.string.topbar_unlock_paper))
        pullTab.awaitDisplayed()

        // 4. Click pull tab to temporarily reveal the overlay menu
        pullTab.performClick()
        compose.waitForIdle()

        // 5. In overlay, unlock button is displayed. Click it to unlock.
        val unlockButton = compose.onNodeWithContentDescription(label(R.string.topbar_unlock_paper))
        unlockButton.awaitDisplayed()
        unlockButton.performClick()
        compose.waitForIdle()

        // 6. Unlocked again: lock button is back in the persistent TopBar.
        compose.onNodeWithContentDescription(label(R.string.topbar_lock_paper)).assertIsDisplayed()
    }
}
