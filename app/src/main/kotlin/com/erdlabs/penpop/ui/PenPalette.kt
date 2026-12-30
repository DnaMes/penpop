// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.Swatch
import com.erdlabs.penpop.tools.ToolKind
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Everything the full-screen mode shows besides the paper: a faint tab at the
 * right edge, and the palette, which opens at [at] (null is closed).
 *
 * The tab exists so nobody can get stuck: the mode this replaces had its only
 * exit at the top centre, where Android tablets put their own window handle
 * (issue #13). Nothing here may move to the top edge.
 *
 * Leaving takes a held button, so a child does not do it by accident.
 */
@Composable
fun PenPalette(
    at: Offset?,
    onOpen: (Offset) -> Unit,
    onClose: () -> Unit,
    tool: ToolKind,
    colour: Swatch,
    brushType: BrushType,
    brushSizeDp: Float,
    brushOpacity: Float,
    snappingEnabled: Boolean,
    pointSnappingEnabled: Boolean,
    symmetryEnabled: Boolean,
    hiddenTools: Set<String>,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSize: (Float) -> Unit,
    onTool: (ToolKind) -> Unit,
    onBrushType: (BrushType) -> Unit,
    onColour: (Swatch) -> Unit,
    onToggleSnapping: (Boolean) -> Unit,
    onTogglePointSnapping: (Boolean) -> Unit,
    onToggleSymmetry: (Boolean) -> Unit,
    onOpenColours: () -> Unit,
    onOpenBrushSettings: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        if (at == null) {
            PaletteTab(Modifier.align(Alignment.CenterEnd)) {
                onOpen(Offset(Float.MAX_VALUE, Float.MAX_VALUE))
            }
            return@Box
        }
        val closeLabel = stringResource(R.string.palette_close)
        Box(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                .semantics { contentDescription = closeLabel },
        )
        Surface(
            shape = RoundedCornerShape(Dimens.CORNER),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier
                // Centred on the pen, and kept inside the window.
                .layout { measurable, constraints ->
                    val card = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val edge = Dimens.GAP.roundToPx()
                        fun place(pen: Float, card: Int, window: Int) =
                            (pen - card / 2f).coerceAtMost((window - card - edge).toFloat())
                                .coerceAtLeast(minOf(edge, (window - card) / 2).toFloat()).roundToInt()
                        card.place(
                            place(at.x, card.width, constraints.maxWidth),
                            place(at.y, card.height, constraints.maxHeight),
                        )
                    }
                }
                // The card swallows taps between its buttons; they must not close it.
                .pointerInput(Unit) { detectTapGestures {} },
        ) {
            Column(
                Modifier
                    .horizontalScroll(rememberScrollState()) // a split-screen window can be narrower
                    .verticalScroll(rememberScrollState())
                    .width(CARD_WIDTH)
                    .padding(Dimens.GAP),
                verticalArrangement = Arrangement.spacedBy(Dimens.GAP),
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    RailButton(stringResource(R.string.topbar_undo), stringResource(R.string.tip_undo), R.drawable.ic_undo, false, onUndo)
                    RailButton(stringResource(R.string.topbar_redo), stringResource(R.string.tip_redo), R.drawable.ic_redo, false, onRedo)
                    SizePickerInline(brushSizeDp, colour, onSize, opacity = brushOpacity, sliderWidth = 104.dp)
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    BrushButton(
                        tool = tool,
                        brushType = brushType,
                        icon = iconFor(brushType),
                        onTool = onTool,
                        onBrushType = onBrushType,
                        onOpenBrushSettings = onOpenBrushSettings,
                        symmetryEnabled = symmetryEnabled,
                        onToggleSymmetry = onToggleSymmetry,
                    )
                    RailButton(stringResource(R.string.tool_eraser), stringResource(R.string.tip_eraser), R.drawable.ic_eraser, tool == ToolKind.ERASER) {
                        onTool(ToolKind.ERASER)
                    }
                    RailButton(stringResource(R.string.tool_fill), stringResource(R.string.tip_fill), R.drawable.ic_bucket, tool == ToolKind.BUCKET) {
                        onTool(ToolKind.BUCKET)
                    }
                    ColourToolsButton(tool = tool, onTool = onTool)
                    RailButton(stringResource(R.string.tool_text), stringResource(R.string.tip_text), R.drawable.ic_text, tool == ToolKind.TEXT) {
                        onTool(ToolKind.TEXT)
                    }
                    if (AppPreferences.TOOL_SHAPES !in hiddenTools) {
                        ShapesButton(
                            tool = tool,
                            snappingEnabled = snappingEnabled,
                            pointSnappingEnabled = pointSnappingEnabled,
                            onTool = onTool,
                            onToggleSnapping = onToggleSnapping,
                            onTogglePointSnapping = onTogglePointSnapping,
                        )
                    }
                }
                ColourStrip(
                    swatches = QUICK_SWATCHES,
                    selected = colour,
                    columns = 6,
                    onPick = onColour,
                    swatchSize = Dimens.RAIL_BUTTON,
                    gap = (CARD_WIDTH - Dimens.GAP * 2 - Dimens.RAIL_BUTTON * 6) / 5,
                )
                MoreColoursButton(selected = colour, onClick = onOpenColours)
                HoldToExit(onExit)
            }
        }
    }
}

@Composable
private fun PaletteTab(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(R.string.palette_open)
    Box(
        modifier
            .size(width = 24.dp, height = 56.dp)
            .clip(RoundedCornerShape(topStart = Dimens.CORNER, bottomStart = Dimens.CORNER))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_palette),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            alpha = 0.7f,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
        )
    }
}

/** Fills while it is held and leaves when it is full. A screen reader's click leaves at once. */
@Composable
private fun HoldToExit(onExit: () -> Unit) {
    val exit by rememberUpdatedState(onExit)
    var held by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (held) 1f else 0f,
        animationSpec = tween(if (held) HOLD_TO_EXIT_MS.toInt() else 150),
        label = "hold to exit",
    )
    val label = stringResource(R.string.palette_exit)
    Box(
        Modifier
            .fillMaxWidth()
            .height(Dimens.MIN_TOUCH)
            .clip(RoundedCornerShape(Dimens.CORNER))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        held = true
                        val released = withTimeoutOrNull(HOLD_TO_EXIT_MS) { tryAwaitRelease() }
                        held = false
                        if (released == null) exit()
                    },
                )
            }
            .semantics { onClick { exit(); true } },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(progress)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private val CARD_WIDTH = 328.dp

private const val HOLD_TO_EXIT_MS = 1_000L
