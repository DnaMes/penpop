// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.annotation.StringRes
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.tools.BrushSize
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.Palette
import com.erdlabs.penpop.tools.Swatch
import com.erdlabs.penpop.tools.ToolKind

/**
 * The tool rail, down the right-hand edge.
 *
 * Dedicated side rail containing:
 * 1. Primary tools: Brush, Eraser, Fill bucket
 * 2. Vector shape tools: Line, Rectangle, Circle, and Magnetic snapping toggle
 * 3. Brush style & opacity settings
 * 4. Thinned-out quick colour palette (6 saturated primaries + palette dialog button)
 */
@Composable
fun ToolRail(
    tool: ToolKind,
    colour: Swatch,
    brushType: BrushType = BrushType.PEN,
    snappingEnabled: Boolean = true,
    pointSnappingEnabled: Boolean = true,
    symmetryEnabled: Boolean = false,
    /** Tool keys the parent chose to hide; see AppPreferences.hiddenTools. */
    hiddenTools: Set<String> = emptySet(),
    onTool: (ToolKind) -> Unit,
    onToggleSnapping: (Boolean) -> Unit = {},
    onTogglePointSnapping: (Boolean) -> Unit = {},
    onToggleSymmetry: (Boolean) -> Unit = {},
    onColour: (Swatch) -> Unit,
    onOpenColours: () -> Unit,
    onOpenBrushSettings: () -> Unit = {},
    onBrushType: (BrushType) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxHeight()) {
        // How many tools the rail is actually showing: the settings screen can
        // hide the shapes button, and the magnet goes with it.
        val toolCount = 5 + if (AppPreferences.TOOL_SHAPES in hiddenTools) 0 else 1

        // One column is the deliberate choice on the tablet — two were measured
        // as far too wide, see Dimens.RAIL_WIDTH — but one column of eight
        // buttons needs 615 dp and a 411 dp screen has to scroll to reach the
        // last of them. A child does not know there is anything below the fold,
        // so a tool they cannot see is a tool they do not have. Where one column
        // does not fit, use two and give the colours a third column.
        //
        // The rail also has to fit the window it is in. The app is no longer
        // pinned to landscape (the restricted-resizability opt-out is gone, see
        // issue #67), so the same rail meets a portrait tablet and a split-screen
        // window: tall and wide, or short and narrow. A window that is short
        // wants fewer rows and therefore a wider rail; a window that is narrow
        // wants the paper to keep its width. RailMetrics.planFor weighs the
        // two and picks, so the rail never takes the canvas away.
        //
        // The window width comes from the configuration, not from this box:
        // the box is the rail's own slot, which is exactly what is being
        // decided.
        val plan = RailMetrics.planFor(
            windowWidthDp = LocalConfiguration.current.screenWidthDp.toFloat(),
            railHeightDp = maxHeight.value,
            toolCount = toolCount,
            buttonDp = Dimens.RAIL_BUTTON.value,
            swatchDp = Dimens.RAIL_SWATCH.value,
            gapDp = Dimens.GAP.value,
            oneColumnWidthDp = Dimens.RAIL_WIDTH.value,
            minCanvasDp = MIN_CANVAS_DP.value,
            paletteTiers = QUICK_TIERS,
            // One gap of slack. The arithmetic here is not the last word on
            // what a Compose layout occupies — measured on an emulator,
            // a layout computed at 345 dp against 359 dp of reported height
            // still scrolled by about 30 px, because the height the rail
            // actually gets is the content area, below the status bar as
            // well as the top bar. Sizing to the last pixel is how that
            // returns; a gap of margin costs nothing.
            marginDp = Dimens.GAP.value,
        )

        val toolColumns = plan.toolColumns
        val colourColumns = plan.colourColumns
        val railWidth = if (toolColumns > 1) {
            RailMetrics.requiredWidthDp(toolColumns, Dimens.RAIL_BUTTON.value, Dimens.GAP.value).dp
        } else {
            Dimens.RAIL_WIDTH
        }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.End + WindowInsetsSides.Bottom))
            .width(railWidth)
            // Kept as a safety net, not as the layout: on a screen shorter than
            // two columns need, scrolling is still better than an unreachable
            // control. The assertion that it does not engage at 411 dp is in
            // RailMetricsTest.
            .verticalScroll(rememberScrollState())
            .padding(vertical = Dimens.GAP / 2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.GAP / 2),
    ) {
        val brushIcon = iconFor(brushType)

        // One narrow column. Ten 48 dp buttons were taller than the screen and
        // had to be scrolled, which nobody wants mid-drawing; the three shapes
        // and the snapping magnet now live behind one "Shapes" button, and
        // long-press help says what each control is.
        RailSection {
            RailGrid(
                columns = toolColumns,
                cells = buildList<@Composable () -> Unit> {
                    add {
                        BrushButton(
                            tool = tool,
                            brushType = brushType,
                            icon = brushIcon,
                            onTool = onTool,
                            onBrushType = onBrushType,
                            onOpenBrushSettings = onOpenBrushSettings,
                            symmetryEnabled = symmetryEnabled,
                            onToggleSymmetry = onToggleSymmetry,
                        )
                    }
                    add {
                        RailButton(stringResource(R.string.tool_eraser), stringResource(R.string.tip_eraser), R.drawable.ic_eraser, tool == ToolKind.ERASER) {
                            onTool(ToolKind.ERASER)
                        }
                    }
                    add {
                        RailButton(stringResource(R.string.tool_fill), stringResource(R.string.tip_fill), R.drawable.ic_bucket, tool == ToolKind.BUCKET) {
                            onTool(ToolKind.BUCKET)
                        }
                    }
                    add { ColourToolsButton(tool = tool, onTool = onTool) }
                    add {
                        RailButton(stringResource(R.string.tool_text), stringResource(R.string.tip_text), R.drawable.ic_text, tool == ToolKind.TEXT) {
                            onTool(ToolKind.TEXT)
                        }
                    }
                    // Hideable: a child who only wants to draw does not need a
                    // shapes button competing with the brush.
                    if (AppPreferences.TOOL_SHAPES !in hiddenTools) {
                        add {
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
                },
            )
        }

        // Ausgedünnte Farbpalette: 6 Hauptfarben + Mehr Farben Button
        RailSection {
            ColourStrip(
                swatches = QUICK_SWATCHES.take(plan.swatchCount),
                selected = colour,
                columns = colourColumns,
                onPick = onColour,
                trailing = if (plan.moreColoursAsSwatch) {
                    { MoreColoursSwatch(selected = colour, onClick = onOpenColours) }
                } else {
                    null
                },
            )
            if (!plan.moreColoursAsSwatch) {
                MoreColoursButton(selected = colour, onClick = onOpenColours)
            }
        }
    }
    }
}


/**
 * One visually grouped block of the rail.
 *
 * The previous rail was a single flat grey column with hairline dividers, which
 * read as unfinished. Grouping related controls onto their own surface gives
 * the eye somewhere to land, which matters when the user is six and navigating
 * by shape rather than by reading.
 */
@Composable
private fun RailSection(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CORNER))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 4.dp, vertical = Dimens.GAP / 2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.GAP / 2),
    ) {
        content()
    }
}

/** A small caption above a group, so an adult can tell what the group is. */
@Composable
private fun RailLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The quick colours, most essential first (#51). The first six are what every
 * layout shows; the rail shows the longest prefix of [QUICK_TIERS] that fits, so
 * a roomy tablet gets twelve and a small phone keeps six.
 */
internal val QUICK_SWATCHES = listOf(
    Swatch(R.string.colour_black, 0xFF000000.toInt()),
    Swatch(R.string.colour_white, 0xFFFFFFFF.toInt()),
    Swatch(R.string.colour_red, 0xFFE53935.toInt()),
    Swatch(R.string.colour_yellow, 0xFFFDD835.toInt()),
    Swatch(R.string.colour_green, 0xFF43A047.toInt()),
    Swatch(R.string.colour_blue, 0xFF1E88E5.toInt()),
    Swatch(R.string.colour_orange, 0xFFFB8C00.toInt()),
    Swatch(R.string.colour_pink, 0xFFE91E63.toInt()),
    Swatch(R.string.colour_purple, 0xFF8E24AA.toInt()),
    Swatch(R.string.colour_brown, 0xFF6D4C41.toInt()),
    Swatch(R.string.colour_light_blue, 0xFF81D4FA.toInt()),
    Swatch(R.string.colour_skin_medium, 0xFFC68642.toInt()),
)

private const val QUICK_BASE = 6

/** Longest first; every tier is an even number so the two columns end level. */
private val QUICK_TIERS = listOf(12, 10, 8, QUICK_BASE)

/**
 * Pick a colour from the picture, or swap one colour in it for the chosen one
 * (#50). One button, like the shapes: the two used to be two buttons, and both
 * are about colours that are already on the page. It shows the icon of the mode
 * in use, so a child navigates by shape.
 */
@Composable
internal fun ColourToolsButton(tool: ToolKind, onTool: (ToolKind) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val active = tool == ToolKind.EYEDROPPER || tool == ToolKind.RECOLOUR
    Box {
        RailButton(
            label = stringResource(R.string.tool_colour_tools),
            description = stringResource(R.string.tip_colour_tools),
            icon = if (tool == ToolKind.RECOLOUR) R.drawable.ic_recolour else R.drawable.ic_eyedropper,
            selected = active,
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ShapeMenuItem(R.string.tool_eyedropper, R.string.tip_eyedropper, R.drawable.ic_eyedropper) {
                onTool(ToolKind.EYEDROPPER); open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            ShapeMenuItem(R.string.tool_recolour, R.string.tip_recolour, R.drawable.ic_recolour) {
                onTool(ToolKind.RECOLOUR); open = false
            }
        }
    }
}

/**
 * Slim colour strip with 6 curated primary swatches (2 columns x 3 rows).
 */
@Composable
internal fun ColourStrip(
    swatches: List<Swatch>,
    selected: Swatch,
    columns: Int,
    onPick: (Swatch) -> Unit,
    /** Shown as one more cell of the grid; see RailMetrics.Plan.moreColoursAsSwatch. */
    trailing: (@Composable () -> Unit)? = null,
    swatchSize: Dp = Dimens.RAIL_SWATCH,
    gap: Dp = Dimens.GAP / 2,
) {
    val cells = buildList<@Composable () -> Unit> {
        swatches.forEach { swatch ->
            add {
                RailSwatch(
                    swatch = swatch,
                    isSelected = swatch.argb == selected.argb,
                    size = swatchSize,
                    onClick = { onPick(swatch) },
                )
            }
        }
        trailing?.let { add(it) }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { cell -> cell() }
            }
        }
    }
}

@Composable
private fun RailSwatch(swatch: Swatch, isSelected: Boolean, size: Dp, onClick: () -> Unit) {
    // Resolved out here: a semantics block is not composable.
    val description = stringResource(R.string.rail_colour, swatch.name(LocalContext.current.resources))
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(swatch.argb))
            .border(
                width = if (isSelected) Dimens.SELECTION_RING else 1.5.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
    )
}

/** Opens the full colour picker dialog with an indicator of current colour. */
@Composable
internal fun MoreColoursButton(selected: Swatch, onClick: () -> Unit) {
    val description = stringResource(R.string.rail_more_colours, selected.name(LocalContext.current.resources))
    RailHelp(description, stringResource(R.string.tip_more_colours)) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.RAIL_BUTTON)
            .clip(RoundedCornerShape(Dimens.CORNER))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(
                width = 2.dp,
                color = Color(selected.argb),
                shape = RoundedCornerShape(Dimens.CORNER),
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_palette),
            contentDescription = null,
            modifier = Modifier.size(Dimens.TOOL_ICON),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
        )
    }
    }
}

/**
 * The same control at swatch size, sitting inside the palette grid.
 *
 * Used only where the rail cannot afford a full-height button — see
 * [RailMetrics.Plan]. It is a colour-picking control among colour-picking controls,
 * and the gap gutter around it makes the effective target larger than the
 * circle, which is the same reasoning [Dimens.RAIL_SWATCH] already rests on.
 */
@Composable
private fun MoreColoursSwatch(selected: Swatch, onClick: () -> Unit) {
    val description = stringResource(R.string.rail_more_colours, selected.name(LocalContext.current.resources))
    RailHelp(description, stringResource(R.string.tip_more_colours)) {
        Box(
            modifier = Modifier
                .size(Dimens.RAIL_SWATCH)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(width = 2.dp, color = Color(selected.argb), shape = CircleShape)
                .clickable(onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_palette),
                contentDescription = null,
                modifier = Modifier.size(Dimens.RAIL_SWATCH * 0.6f),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
            )
        }
    }
}

/**
 * One rail button that stands for the three shape tools and the snapping magnet.
 *
 * Folded together to keep the rail short enough to fit the screen: four buttons
 * became one. The button shows the shape currently in use (a line until one is
 * chosen) and is highlighted while any shape tool is active. The menu names each
 * choice and says what it does, so nothing has to be guessed from an icon.
 */
@Composable
internal fun ShapesButton(
    tool: ToolKind,
    snappingEnabled: Boolean,
    pointSnappingEnabled: Boolean,
    onTool: (ToolKind) -> Unit,
    onToggleSnapping: (Boolean) -> Unit,
    onTogglePointSnapping: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val isShape = tool == ToolKind.LINE || tool == ToolKind.RECTANGLE || tool == ToolKind.CIRCLE ||
        tool == ToolKind.TRIANGLE
    val icon = when (tool) {
        ToolKind.RECTANGLE -> R.drawable.ic_shape_rectangle
        ToolKind.CIRCLE -> R.drawable.ic_shape_circle
        ToolKind.TRIANGLE -> R.drawable.ic_shape_triangle
        else -> R.drawable.ic_shape_line
    }
    Box {
        RailButton(
            label = stringResource(R.string.settings_tool_shapes),
            description = stringResource(R.string.tip_shapes),
            icon = icon,
            selected = isShape,
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ShapeMenuItem(R.string.tool_line, R.string.tip_line, R.drawable.ic_shape_line) {
                onTool(ToolKind.LINE); open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            ShapeMenuItem(R.string.tool_rectangle, R.string.tip_rectangle, R.drawable.ic_shape_rectangle) {
                onTool(ToolKind.RECTANGLE); open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            ShapeMenuItem(R.string.tool_circle, R.string.tip_circle, R.drawable.ic_shape_circle) {
                onTool(ToolKind.CIRCLE); open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            ShapeMenuItem(R.string.tool_triangle, R.string.tip_triangle, R.drawable.ic_shape_triangle) {
                onTool(ToolKind.TRIANGLE); open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            // The magnet lives here rather than in the rail because here is
            // where it does anything. It only ever affected the three shapes
            // above — angles for a line, equal sides for a rectangle or circle
            // — and standing lit in the rail while a child drew freehand, it
            // looked like an important setting that changed nothing.
            ShapeMenuItem(
                title = if (snappingEnabled) R.string.rail_snapping_on else R.string.rail_snapping_off,
                tip = R.string.tip_snapping,
                icon = R.drawable.ic_snap,
                trailing = { SnappingCheck(snappingEnabled) },
            ) {
                onToggleSnapping(!snappingEnabled)
                open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            // Joining a new shape to what is already there: a separate switch from
            // the magnet above, because one is about angles and the other about
            // where the page already has a point to continue from.
            ShapeMenuItem(
                title = if (pointSnappingEnabled) R.string.rail_point_snap_on else R.string.rail_point_snap_off,
                tip = R.string.tip_point_snap,
                icon = R.drawable.ic_point_snap,
                trailing = { SnappingCheck(pointSnappingEnabled) },
            ) {
                onTogglePointSnapping(!pointSnappingEnabled)
                open = false
            }
        }
    }
}

/** Shows whether the magnet is on, inside its menu row. */
@Composable
private fun SnappingCheck(active: Boolean) {
    Box(
        modifier = Modifier
            .size(Dimens.RAIL_SWATCH)
            .clip(CircleShape)
            .background(
                if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ),
    )
}

/**
 * The brush, and the four brushes behind it.
 *
 * Modelled on [ShapesButton], and for the same reason: the button carries the
 * icon of the brush in use, so a child navigates by shape rather than by
 * reading. Before this there were two buttons — the brush, and a sliders icon
 * that happened to be where pencil and charcoal lived. Nobody guesses that.
 *
 * Tapping while another tool is active selects the brush rather than opening
 * the menu: reaching for the brush should not cost two gestures. The menu opens
 * when the brush is already what is selected.
 */
@Composable
internal fun BrushButton(
    tool: ToolKind,
    brushType: BrushType,
    @DrawableRes icon: Int,
    onTool: (ToolKind) -> Unit,
    onBrushType: (BrushType) -> Unit,
    onOpenBrushSettings: () -> Unit,
    symmetryEnabled: Boolean,
    onToggleSymmetry: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val isBrush = tool == ToolKind.BRUSH
    Box {
        RailButton(
            label = stringResource(brushType.title),
            description = stringResource(brushType.description),
            icon = icon,
            selected = isBrush,
            onClick = { if (isBrush) open = true else onTool(ToolKind.BRUSH) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            BrushType.entries.forEachIndexed { index, type ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                ShapeMenuItem(type.title, type.description, iconFor(type)) {
                    onBrushType(type)
                    open = false
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            // Mirroring changes what a brush stroke does, so it lives with the
            // brushes, the way the magnet lives with the shapes it affects.
            ShapeMenuItem(
                title = if (symmetryEnabled) R.string.rail_symmetry_on else R.string.rail_symmetry_off,
                tip = R.string.tip_symmetry,
                icon = R.drawable.ic_symmetry,
                trailing = { SnappingCheck(symmetryEnabled) },
            ) {
                onToggleSymmetry(!symmetryEnabled)
                open = false
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            // Opacity, size and smoothing keep their dialog; only the choice of
            // brush moved out of it.
            ShapeMenuItem(R.string.brush_more, R.string.tip_brush_more, R.drawable.ic_tune) {
                onOpenBrushSettings()
                open = false
            }
        }
    }
}

/** The rail icon for a brush type, shared by the button and its menu. */
@DrawableRes
internal fun iconFor(type: BrushType): Int = when (type) {
    BrushType.PEN -> R.drawable.ic_brush
    BrushType.PAINTBRUSH -> R.drawable.ic_brush_paintbrush
    BrushType.PENCIL -> R.drawable.ic_brush_pencil
    BrushType.CHARCOAL -> R.drawable.ic_brush_charcoal
    BrushType.FOUNTAIN_PEN -> R.drawable.ic_brush_fountain_pen
}

@Composable
private fun ShapeMenuItem(
    @StringRes title: Int,
    @StringRes tip: Int,
    @DrawableRes icon: Int,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(stringResource(title), fontWeight = FontWeight.Medium)
                Text(
                    stringResource(tip),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = 240.dp),
                )
            }
        },
        leadingIcon = {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(Dimens.TOOL_ICON),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
            )
        },
        trailingIcon = trailing,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    )
}

/**
 * One rail control.
 *
 * The `contentDescription` is the control's real identity — TalkBack speaks it
 * and every device test finds the button by it.
 */
@Composable
internal fun RailButton(
    label: String,
    description: String,
    @DrawableRes icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    RailHelp(label, description) {
    Box(
        modifier = Modifier
            .size(Dimens.RAIL_BUTTON)
            .clip(RoundedCornerShape(Dimens.CORNER))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .border(
                width = if (selected) Dimens.SELECTION_RING else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(Dimens.CORNER),
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(Dimens.TOOL_ICON),
            colorFilter = ColorFilter.tint(
                if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            ),
        )
    }
    }
}

/** Lays [cells] out [columns] per row; an odd last cell keeps its column. */
@Composable
private fun RailGrid(columns: Int, cells: List<@Composable () -> Unit>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Dimens.GAP / 2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.GAP / 2)) {
                row.forEach { cell -> cell() }
            }
        }
    }
}

/**
 * Long-press help for a rail control. The rail sits at the right edge, so the
 * bubble opens towards the canvas instead of falling off the screen.
 */
@Composable
private fun RailHelp(title: String, description: String, content: @Composable () -> Unit) {
    InfoTooltip(
        title = title,
        description = description,
        side = HelpSide.START,
        content = content,
    )
}

/** Columns in the rail's tool grid. */
private const val TOOL_COLUMNS = 1

/**
 * Width the paper keeps whatever the rail does.
 *
 * The rail sits next to the canvas and takes the room from it, so a window
 * that is too narrow for both is a window where the paper has to win. Below
 * this width the rail stays one column wide and scrolls instead.
 */
private val MIN_CANVAS_DP = 240.dp
