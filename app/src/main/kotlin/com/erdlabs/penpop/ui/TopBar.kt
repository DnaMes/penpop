// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.persistence.AppPreferences

/**
 * The bar across the top: the app's name, and everything that is not drawing.
 *
 * Undo, redo, new, clear, the one control that puts a picture somewhere,
 * the reference template, the gallery, the theme, and settings.
 */
@Composable
fun TopBar(
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onNew: () -> Unit,
    onClear: () -> Unit,
    onExport: () -> Unit,
    onOpenReference: () -> Unit = {},
    hasReference: Boolean = false,
    onOpenGallery: () -> Unit,
    /** Shown only in pro mode (issue #37); null hides the button. */
    onOpenLayers: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    zoomPercent: Int = 100,
    zoomed: Boolean = false,
    onResetZoom: () -> Unit = {},
    /** Tool keys the parent chose to hide; see AppPreferences.hiddenTools. */
    hiddenTools: Set<String> = emptySet(),
    isDarkMode: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    /** Optional extra control after the theme switch, e.g. the brush size slider. */
    extraControls: (@Composable () -> Unit)? = null,
    isCanvasLocked: Boolean = false,
    onToggleCanvasLock: () -> Unit = {},
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            // The row once carried twelve 44 dp buttons and came to 680 dp
            // against the 683 dp a landscape tablet at 420 dpi offers — 3.4 dp
            // of margin, held only by a horizontal scroll that hid the last two
            // controls behind a gesture nobody discovers. Nine controls at
            // 56 dp come to 552 dp, which fits a landscape tablet.
            //
            // The app is no longer pinned to landscape (issue #67), so a
            // portrait tablet and a split-screen window have to fit as well,
            // and there the controls are wider than the window. The scroll is
            // back, but scoped: the *control group* scrolls, while the wordmark
            // and the two controls at the far end (lock, settings) stay where
            // they are. A scroll over the whole bar would take the settings
            // button off the screen with it.
            //
            // The wordmark is still what gives way first: it is decoration, the
            // buttons are the app. Below [TITLE_MIN_WIDTH] of usable width it is
            // dropped.
            BoxWithConstraints {
                val showTitle = maxWidth >= TITLE_MIN_WIDTH

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.TOP_BAR)
                        .padding(horizontal = Dimens.GAP),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.GAP / 2),
                ) {
                if (showTitle) {
                    Text(
                        stringResource(R.string.app_name),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    TopDivider()
                }

                // Everything between the wordmark and the two far-end controls.
                // It scrolls when the window is too narrow for it; the scroll
                // itself is part of the semantics tree, so a screen reader can
                // reach the controls that are off the edge.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.GAP / 2),
                ) {

                if (zoomed) {
                    // Read outside the semantics lambda: that block is not
                    // composable, so stringResource cannot be called inside it.
                    val resetZoomLabel = stringResource(R.string.topbar_reset_zoom)
                    InfoTooltip(title = resetZoomLabel, description = stringResource(R.string.tip_reset_zoom)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.CORNER))
                            .clickable(onClick = onResetZoom)
                            .semantics { contentDescription = resetZoomLabel }
                            .padding(horizontal = Dimens.GAP / 2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_fit_screen),
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.TOP_ICON),
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                        Text(
                            stringResource(R.string.topbar_zoom_percent, zoomPercent),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    }
                    TopDivider()
                }

                TopButton(stringResource(R.string.topbar_undo), stringResource(R.string.tip_undo), R.drawable.ic_undo, ChipColour.AMBER, onUndo)
                TopButton(stringResource(R.string.topbar_redo), stringResource(R.string.tip_redo), R.drawable.ic_redo, ChipColour.AMBER, onRedo)

                TopDivider()

                TopButton(stringResource(R.string.topbar_new), stringResource(R.string.tip_new), R.drawable.ic_new, ChipColour.NONE, onNew)
                TopButton(stringResource(R.string.topbar_clear), stringResource(R.string.tip_clear), R.drawable.ic_clear, ChipColour.RED, onClear)

                TopDivider()

                // One control for save, export and share. A six-year-old has one
                // intention here — put my picture somewhere — and the drawing is
                // autosaved anyway, so "save" was a word with nothing behind it.
                if (AppPreferences.TOOL_EXPORT !in hiddenTools) {
                    TopButton(stringResource(R.string.topbar_export), stringResource(R.string.tip_export), R.drawable.ic_share_out, ChipColour.GREEN, onExport)
                }
                if (AppPreferences.TOOL_REFERENCE !in hiddenTools) {
                    TopButton(stringResource(R.string.topbar_reference), stringResource(R.string.tip_reference), R.drawable.ic_template, ChipColour.NONE, onOpenReference)
                }
                TopButton(stringResource(R.string.topbar_gallery), stringResource(R.string.tip_gallery), R.drawable.ic_gallery, ChipColour.NONE, onOpenGallery)
                if (onOpenLayers != null) {
                    TopButton(stringResource(R.string.topbar_layers), stringResource(R.string.tip_layers), R.drawable.ic_layers, ChipColour.NONE, onOpenLayers)
                }

                InfoTooltip(
                    title = stringResource(
                        if (isDarkMode) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
                    ),
                    description = stringResource(R.string.tip_theme),
                ) {
                    DayNightSwitch(isDark = isDarkMode, onToggle = onToggleDarkMode)
                }

                if (extraControls != null) {
                    TopDivider()
                    extraControls()
                }
                }

                TopButton(
                    label = stringResource(if (isCanvasLocked) R.string.topbar_unlock_paper else R.string.topbar_lock_paper),
                    description = stringResource(if (isCanvasLocked) R.string.tip_unlock_paper else R.string.tip_lock_paper),
                    icon = if (isCanvasLocked) R.drawable.ic_lock else R.drawable.ic_lock_open,
                    chip = if (isCanvasLocked) ChipColour.AMBER else ChipColour.NONE,
                    onClick = onToggleCanvasLock,
                )

                TopButton(stringResource(R.string.topbar_settings), stringResource(R.string.tip_settings), R.drawable.ic_more, ChipColour.NONE, onOpenSettings)
                }
            }
        }
    }
}

/**
 * Below this usable width the wordmark is dropped so every control fits.
 *
 * 683 dp is what a 1920x1080 tablet at 420 dpi actually offers in landscape.
 * The nine controls need 552 dp, so the threshold has headroom now — it is kept
 * as the guard for a genuinely narrow screen, where the wordmark is still the
 * first thing worth losing.
 */
private val TITLE_MIN_WIDTH = 700.dp

/**
 * One top-bar control: an icon, an optional colour chip, and a long-press label.
 *
 * Two mechanisms because there are two users. The label serves the adult, and
 * the child once he reads; the chip is what carries the meaning until then,
 * since he can neither discover a long press nor read its result.
 */
@Composable
private fun TopButton(
    label: String,
    description: String,
    @DrawableRes icon: Int,
    chip: ChipColour,
    onClick: () -> Unit,
) {
    val dark = !MaterialTheme.colorScheme.surface.isLight()
    InfoTooltip(title = label, description = description) {
        Box(
            modifier = Modifier
                .size(Dimens.TOP_BUTTON)
                .clip(RoundedCornerShape(Dimens.CORNER))
                .background(ChipColours.background(chip, dark))
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(Dimens.TOP_ICON),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
    }
}

/** True when this colour is light enough to need dark content on top. */
private fun Color.isLight(): Boolean = luminance() > 0.5f

@Composable
private fun TopDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = Dimens.GAP / 2)
            .size(width = 1.dp, height = 24.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

/**
 * Discreet pull tab shown at top center when the canvas is locked.
 * Tapping it or dragging down reveals the menus.
 */
@Composable
fun LockPullTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lockLabel = stringResource(R.string.topbar_unlock_paper)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(bottomStart = Dimens.CORNER, bottomEnd = Dimens.CORNER),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        shadowElevation = 4.dp,
        modifier = modifier
            .size(width = 64.dp, height = 36.dp)
            .semantics { contentDescription = lockLabel },
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                modifier = Modifier.size(Dimens.TOP_ICON),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
