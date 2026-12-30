// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.screenshots

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.erdlabs.penpop.R
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.gallery.GalleryScreen
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.persistence.DrawingStore
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.Palette
import com.erdlabs.penpop.tools.ToolKind
import com.erdlabs.penpop.ui.AboutDialog
import com.erdlabs.penpop.ui.ColourPicker
import com.erdlabs.penpop.ui.ExportDialog
import com.erdlabs.penpop.ui.ExportNoticeBanner
import com.erdlabs.penpop.ui.ModeSelectionDialog
import com.erdlabs.penpop.ui.PenPalette
import com.erdlabs.penpop.ui.PenPopTheme
import com.erdlabs.penpop.ui.SettingsScreen
import com.erdlabs.penpop.ui.ToolRail
import com.erdlabs.penpop.ui.TopBar
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * One screenshot per real screen composable, in isolation: never DrawingView and
 * never the whole PaintScreen (#86). The four subclasses fix language and size;
 * the baselines land in `src/test/screenshots/<tag>/`. All run at xhdpi; the 1280x800 dp
 * baselines are stored at half size (`scale`), so a baseline is at most 1280x800 px.
 *
 * `./gradlew testDebugUnitTest` does not compare or write anything. Record with
 * `recordRoborazziDebug`, check with `verifyRoborazziDebug`.
 */
@OptIn(ExperimentalRoborazziApi::class)
abstract class ScreenshotScenarios(private val tag: String, private val scale: Double = 1.0) {

    @get:Rule val compose = createComposeRule()
    @get:Rule val temp = TemporaryFolder()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun shot(name: String) = captureScreenRoboImage(
        "src/test/screenshots/$tag/$name.png",
        RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = scale)),
    )

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { PenPopTheme(darkTheme = false) { content() } }
        compose.waitForIdle()
    }

    @Test
    fun modeSelection() {
        show { ModeSelectionDialog(initialProMode = false, initialAskAlways = true, onSelectMode = { _, _ -> }, onDismiss = {}) }
        shot("mode-selection")
    }

    private fun settings(pro: Boolean) {
        val prefs = AppPreferences(context).apply { proMode = pro }
        show {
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

    // The two modes differ only in the "Pro mode" switch, which sits in the middle of the list. Scrolling to the
    // button two rows below it brings the whole switch into view; the first and last screenfuls are the same in
    // either mode.
    @Test
    fun settingsTop() {
        settings(pro = false)
        shot("settings-top")
    }

    private fun settingsAdults(pro: Boolean, name: String) {
        settings(pro)
        compose.onNodeWithText(context.getString(R.string.settings_choose_mode)).performScrollTo()
        compose.waitForIdle()
        shot(name)
    }

    @Test
    fun settingsAdultsKids() = settingsAdults(pro = false, name = "settings-adults-kids")

    @Test
    fun settingsAdultsPro() = settingsAdults(pro = true, name = "settings-adults-pro")

    @Test
    fun settingsBottom() {
        settings(pro = false)
        compose.onNodeWithText(context.getString(R.string.settings_reset)).performScrollTo()
        compose.waitForIdle()
        shot("settings-bottom")
    }

    @Test
    fun exportDialog() {
        show {
            ExportDialog(
                isExporting = false,
                onExportToGallery = {},
                onShare = {},
                onDismiss = {},
            )
        }
        shot("export-dialog")
    }

    @Test
    fun gallery() {
        // Unconfined: the store's file work runs inline, so the composition is idle only once the thumbnails are in.
        val store = DrawingStore(temp.root, Dispatchers.Unconfined)
        val colours = listOf(0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFFDD835)
        colours.forEachIndexed { i, argb ->
            val drawing = Drawing.createKidMode(96, 96)
            val pixels = IntArray(96 * 96) { p ->
                val x = p % 96
                val y = p / 96
                if (x in (10 + i * 8)..(60 + i * 8) && y in 20..(50 + i * 10)) argb.toInt() else 0
            }
            drawing.writePixels(drawing.layerOf(LayerRole.PAINT), pixels)
            runBlocking { store.save(drawing, "drawing-$i") }
            File(temp.root, "drawing-$i/manifest.json").setLastModified(1_700_000_000_000L - i * 1000L)
        }
        show { GalleryScreen(store = store, currentId = "drawing-1", onOpen = {}, onNew = {}) }
        shot("gallery")
    }

    @Test
    fun colourPicker() {
        show { ColourPicker(selected = Palette.COLOURS.first(), onPick = {}, onDismiss = {}) }
        shot("colour-picker")
    }

    private fun topBarAndRail(pro: Boolean) {
        show {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    TopBar(
                        onUndo = {},
                        onRedo = {},
                        onNew = {},
                        onClear = {},
                        onExport = {},
                        onOpenGallery = {},
                        onOpenLayers = if (pro) ({}) else null,
                        onOpenSettings = {},
                    )
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f))
                        ToolRail(
                            tool = ToolKind.BRUSH,
                            colour = Palette.COLOURS.first(),
                            brushType = BrushType.PEN,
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
    fun topBarAndRailKids() {
        topBarAndRail(pro = false)
        shot("topbar-toolrail-kids")
    }

    @Test
    fun topBarAndRailPro() {
        topBarAndRail(pro = true)
        shot("topbar-toolrail-pro")
    }

    @Test
    fun penPalette() {
        show {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                PenPalette(
                    at = Offset(600f, 500f), onOpen = {}, onClose = {},
                    tool = ToolKind.BRUSH, colour = Palette.COLOURS.first(), brushType = BrushType.PEN,
                    brushSizeDp = 6f, brushOpacity = 1f,
                    snappingEnabled = true, pointSnappingEnabled = true, symmetryEnabled = false,
                    hiddenTools = emptySet(),
                    onUndo = {}, onRedo = {}, onSize = {}, onTool = {}, onBrushType = {}, onColour = {},
                    onToggleSnapping = {}, onTogglePointSnapping = {}, onToggleSymmetry = {},
                    onOpenColours = {}, onOpenBrushSettings = {}, onExit = {},
                )
            }
        }
        shot("pen-palette")
    }

    @Test
    fun aboutDialog() {
        show { AboutDialog(onDismiss = {}, version = "1.2.3") }
        shot("about-dialog")
    }

    private fun notice(resId: Int, name: String) {
        show {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                ExportNoticeBanner(context.getString(resId))
            }
        }
        shot(name)
    }

    @Test
    fun noticeDrawingUnreadable() = notice(R.string.drawing_unreadable_notice, "notice-drawing-unreadable")

    @Test
    fun noticeExportFailed() = notice(R.string.export_notice_export_failed, "notice-export-failed")

    @Test
    fun noticeShareFailed() = notice(R.string.export_notice_share_failed, "notice-share-failed")
}
