// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.persistence.PaperColour
import com.erdlabs.penpop.document.PaperPattern

/**
 * Settings, split by who they are for.
 *
 * Two sections, both open. "Für dich" is theme and paper colour; "Für
 * Erwachsene" holds the switches that change how the app behaves — zoom,
 * stylus handling, which tools appear, and the reset.
 *
 * The adult half was behind a four-digit PIN. It was removed: the gate hid the
 * zoom switch from the adults it was meant for, and a lock they had to walk
 * through every time cost more than a child occasionally flipping a switch
 * costs either of them. The trade is deliberate — nothing
 * here destroys a drawing except the reset, which still asks first.
 */
@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    /**
     * Rotates the window. Null hides the control: on a tablet running
     * Android 16 the platform ignores an orientation request, so a switch
     * that does nothing is worse than no switch (see OrientationPolicy).
     */
    onToggleOrientation: (() -> Unit)?,
    /** The rule of the drawing that is open now, which is what the tiles should mark; null: the saved default. */
    openPattern: PaperPattern? = null,
    onPatternChosen: (PaperPattern) -> Unit = {},
    onOpenAbout: () -> Unit,
    onLockModeOn: () -> Unit,
    onProModeChanged: (Boolean) -> Unit,
    onChooseMode: () -> Unit = {},
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    // Read once into state so a toggle redraws; writes go straight to prefs.
    var zoom by remember { mutableStateOf(prefs.zoomEnabled) }
    var lock by remember { mutableStateOf(prefs.lockMode) }
    var pro by remember { mutableStateOf(prefs.proMode) }
    var askModeOnStartup by remember { mutableStateOf(prefs.askModeOnStartup) }
    var hideMenus by remember { mutableStateOf(prefs.hideMenusWhileDrawing) }
    var paper by remember { mutableStateOf(prefs.paperColour) }
    var pattern by remember(openPattern) { mutableStateOf(openPattern ?: prefs.paperPattern) }
    var pressure by remember { mutableStateOf(prefs.pressureEnabled) }
    var palm by remember { mutableStateOf(prefs.palmRejection) }
    var stab by remember { mutableStateOf(prefs.stabilisation) }
    var hidden by remember { mutableStateOf(prefs.hiddenTools) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogSafeFrame(),
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
        title = { Text(stringResource(R.string.topbar_settings)) },
        text = {
            // The body scrolls, and on a short screen that is invisible.
            //
            // At 360x640 dp the dialog shows five rows and the adult heading
            // lands last, directly above the Fertig button - so the section
            // looks empty and the five switches under it, the canvas-zoom
            // toggle among them, appear not to exist. They are reachable by
            // dragging, but nothing says so. That is the second time this one
            // switch has been reported missing while being present.
            //
            // A fading edge is the smallest honest fix: content continuing past
            // the bottom is drawn fading out, which reads as "there is more"
            // without adding a control or a word anyone has to translate.
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .heightIn(max = dialogBodyMaxHeight())
                    .verticalScroll(scroll)
                    .fadingBottomEdge(scroll),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.settings_for_you), style = MaterialTheme.typography.titleSmall)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_theme))
                    DayNightSwitch(isDark = isDarkMode, onToggle = onToggleDarkMode)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_paper_colour))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperColour.entries.forEach { option ->
                            PaperSwatch(
                                selected = option == paper,
                                colour = Color(option.argb),
                                label = stringResource(option.label),
                                onClick = { paper = option; prefs.paperColour = option },
                            )
                        }
                    }
                }

                Text(stringResource(R.string.settings_paper_pattern))
                // Three to a row: six tiles side by side are wider than a narrow phone's dialog.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperPattern.entries.chunked(3).forEach { rowOptions ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowOptions.forEach { option ->
                                PatternTile(
                                    selected = option == pattern,
                                    pattern = option,
                                    paper = paper.argb,
                                    label = stringResource(option.label),
                                    onClick = { pattern = option; onPatternChosen(option) },
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(stringResource(R.string.settings_for_adults), style = MaterialTheme.typography.titleSmall)

                SettingRow(stringResource(R.string.settings_zoom), zoom) {
                    zoom = it; prefs.zoomEnabled = it
                }
                SettingRow(stringResource(R.string.settings_pro_mode), pro) {
                    pro = it; prefs.proMode = it
                    onProModeChanged(it)
                }
                SettingRow(stringResource(R.string.settings_ask_mode_on_startup), askModeOnStartup) {
                    askModeOnStartup = it; prefs.askModeOnStartup = it
                }
                TextButton(onClick = onChooseMode) {
                    Text(stringResource(R.string.settings_choose_mode))
                }
                SettingRow(stringResource(R.string.settings_lock_mode), lock) {
                    lock = it; prefs.lockMode = it
                    // Turning it off waits for the next resume: see LockMode.
                    if (it) onLockModeOn()
                }
                SettingRow(stringResource(R.string.settings_hide_menus_while_drawing), hideMenus) {
                    hideMenus = it; prefs.hideMenusWhileDrawing = it
                }
                SettingRow(stringResource(R.string.settings_pressure), pressure) {
                    pressure = it; prefs.pressureEnabled = it
                }
                SettingRow(stringResource(R.string.settings_palm_rejection), palm) {
                    palm = it; prefs.palmRejection = it
                }

                Text(stringResource(R.string.settings_stabilisation, (stab * 100).toInt()))
                Slider(
                    value = stab,
                    onValueChange = { stab = it },
                    onValueChangeFinished = { prefs.stabilisation = stab },
                )

                Text(stringResource(R.string.settings_show_tools))
                ToolRow(stringResource(R.string.settings_tool_shapes), AppPreferences.TOOL_SHAPES, hidden) {
                    hidden = it; prefs.hiddenTools = it
                }
                ToolRow(stringResource(R.string.topbar_reference), AppPreferences.TOOL_REFERENCE, hidden) {
                    hidden = it; prefs.hiddenTools = it
                }
                ToolRow(stringResource(R.string.topbar_export), AppPreferences.TOOL_EXPORT, hidden) {
                    hidden = it; prefs.hiddenTools = it
                }

                HorizontalDivider()
                if (onToggleOrientation != null) {
                    TextButton(onClick = onToggleOrientation) { Text(stringResource(R.string.settings_rotate)) }
                }
                TextButton(onClick = onOpenAbout) { Text(stringResource(R.string.settings_about, stringResource(R.string.app_name))) }
                TextButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.settings_reset)) }
            }
        },
    )

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.settings_reset_title)) },
            text = {
                // Resetting clears the whole preferences file, and the theme
                // lives in that same file — inherited from ThemePreferences so
                // an upgrade would not reset a theme somebody already chose.
                // Say so: a dialog that lists what it destroys and then also
                // flips the app back to light mode has lied to the reader.
                Text(
                    stringResource(R.string.settings_reset_body)
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onResetAll() }) {
                    Text(stringResource(R.string.settings_reset_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun SettingRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The label takes the room the switch leaves: a long one used to wrap
        // and squeeze the switch narrower than its own thumb.
        Text(label, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun ToolRow(
    label: String,
    key: String,
    hidden: Set<String>,
    onChange: (Set<String>) -> Unit,
) {
    SettingRow(label, key !in hidden) { visible ->
        onChange(if (visible) hidden - key else hidden + key)
    }
}

/**
 * A round paper-colour swatch.
 *
 * Named for what it is rather than `Box`: the brief's sketch called it `Box`,
 * which shadows [androidx.compose.foundation.layout.Box] and then has to call
 * that fully qualified from inside itself. It compiles, and it is a trap for
 * whoever reads it next.
 */
@Composable
private fun PaperSwatch(
    selected: Boolean,
    colour: Color,
    /** Names the colour: without it these are three unlabelled circles. */
    label: String,
    onClick: () -> Unit,
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colour)
            .clickable(onClick = onClick)
            // A ring, not a fill: the selection used to paint the whole inner
            // circle in the primary colour, so the selected swatch no longer
            // showed its paper colour (#87). Theme primary (brand tokens once
            // Theme.kt consumes them) outlines only; cream/white stay visible.
            .semantics {
                contentDescription = label
                this.selected = selected
            }
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            ),
    )
}


/** A square sample of one paper pattern on the chosen paper colour. */
@Composable
private fun PatternTile(
    selected: Boolean,
    pattern: PaperPattern,
    paper: Int,
    /** Names the pattern for anyone who cannot see the tile. */
    label: String,
    onClick: () -> Unit,
) {
    val sample = remember(pattern) {
        // A fixed sample page, with the rule drawn heavier than on a real page:
        // the tile is a few dozen pixels wide.
        val g = pattern.geometry(SAMPLE_PAGE, SAMPLE_PAGE)
        PaperPattern.Geometry(g.segments, g.dots, SAMPLE_STROKE, SAMPLE_STROKE * 1.25f)
    }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .size(44.dp)
            .clip(MaterialTheme.shapes.small)
            .background(Color(paper))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                MaterialTheme.shapes.small,
            ),
    ) {
        drawIntoCanvas { c ->
            val scale = size.minDimension / SAMPLE_PAGE
            c.nativeCanvas.save()
            c.nativeCanvas.scale(scale, scale)
            PaperPattern.draw(c.nativeCanvas, sample, paper, paint)
            c.nativeCanvas.restore()
        }
    }
}

private const val SAMPLE_PAGE = 300
private const val SAMPLE_STROKE = 3f
