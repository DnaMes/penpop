// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.tools.ColourMath
import com.erdlabs.penpop.tools.ColourNamer
import com.erdlabs.penpop.tools.HsvColour
import com.erdlabs.penpop.tools.Palette
import com.erdlabs.penpop.tools.Swatch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class PickerMode(@StringRes val title: Int) {
    WHEEL(R.string.picker_mode_wheel),
    SQUARE(R.string.picker_mode_square),
    PALETTE(R.string.picker_mode_palette),
}

/**
 * Advanced Color Picker with interactive Color Wheel, Saturation/Value Square,
 * comprehensive categorized Palette Swatches, and precise Hex-Code / RGB input.
 */
@Composable
fun ColourPicker(
    selected: Swatch,
    onPick: (Swatch) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initial = remember(selected.argb) { ColourMath.fromArgb(selected.argb) }
    var hue by remember(selected.argb) { mutableFloatStateOf(initial.hue) }
    var saturation by remember(selected.argb) { mutableFloatStateOf(initial.saturation) }
    var value by remember(selected.argb) { mutableFloatStateOf(initial.value) }
    var selectedMode by remember { mutableStateOf(PickerMode.WHEEL) }

    val currentArgb = ColourMath.toArgb(HsvColour(hue, saturation, value))

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .dialogSafeFrame(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.picker_title),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                )
                Text(
                    text = ColourNamer.name(currentArgb, LocalContext.current.resources),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
        text = {
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = dialogBodyMaxHeight())
                    .verticalScroll(scroll)
                    .fadingBottomEdge(scroll),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Mode Selector Tabs
                TabRow(
                    selectedTabIndex = selectedMode.ordinal,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                    divider = {},
                ) {
                    PickerMode.values().forEach { mode ->
                        Tab(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            text = {
                                Text(
                                    text = stringResource(mode.title),
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedMode == mode) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                        )
                    }
                }

                // Interactive Main View based on active mode
                AnimatedContent(
                    targetState = selectedMode,
                    label = "PickerModeAnimation",
                ) { mode ->
                    when (mode) {
                        PickerMode.WHEEL -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ColorWheel(
                                    hue = hue,
                                    saturation = saturation,
                                    value = value,
                                    onHueSatChange = { h, s ->
                                        hue = h
                                        saturation = s
                                    },
                                )
                                ValueBrightnessSlider(
                                    value = value,
                                    hue = hue,
                                    saturation = saturation,
                                    onValueChange = { value = it },
                                )
                            }
                        }
                        PickerMode.SQUARE -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SaturationValueSquare(
                                    hue = hue,
                                    saturation = saturation,
                                    value = value,
                                    onChange = { s, v ->
                                        saturation = s
                                        value = v
                                    },
                                )
                                HueBar(
                                    hue = hue,
                                    onChange = { hue = it },
                                )
                            }
                        }
                        PickerMode.PALETTE -> {
                            PaletteSwatchesView(
                                selectedArgb = currentArgb,
                                onSelectSwatch = { swatch ->
                                    val hsv = ColourMath.fromArgb(swatch.argb)
                                    hue = hsv.hue
                                    saturation = hsv.saturation
                                    value = hsv.value
                                },
                            )
                        }
                    }
                }

                // Color Comparison & Hex/RGB Section
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Comparison dots with labels
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ComparisonBadge(
                                    label = stringResource(R.string.picker_before),
                                    argb = selected.argb,
                                    onClick = {
                                        val hsv = ColourMath.fromArgb(selected.argb)
                                        hue = hsv.hue
                                        saturation = hsv.saturation
                                        value = hsv.value
                                    },
                                )
                                Text("→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                ComparisonBadge(
                                    label = stringResource(R.string.picker_after),
                                    argb = currentArgb,
                                )
                            }

                            // Hex input field
                            HexInputField(
                                argb = currentArgb,
                                onArgb = { picked ->
                                    val hsv = ColourMath.fromArgb(picked)
                                    hue = hsv.hue
                                    saturation = hsv.saturation
                                    value = hsv.value
                                },
                            )
                        }

                        // RGB Numeric Breakdown
                        RgbChannelBreakdown(argb = currentArgb)
                    }
                }
            }
        },
        confirmButton = {
            val resources = LocalContext.current.resources
            TextButton(
                onClick = {
                    onPick(
                        Swatch(
                            nameRes = R.string.picker_mixed_colour,
                            argb = currentArgb,
                            computedName = ColourNamer.name(currentArgb, resources),
                        )
                    )
                },
            ) {
                Text(stringResource(R.string.picker_apply), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/**
 * Interactive 360° Chromatic Color Wheel.
 * - Angle represents Hue (0°..360°)
 * - Radial distance from center represents Saturation (0..1)
 */
@Composable
private fun ColorWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueSatChange: (hue: Float, saturation: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rainbowColors = remember {
        listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
            Color.Red,
        )
    }

    val wheelDescription = stringResource(R.string.picker_wheel)
    Box(
        modifier = modifier
            .size(WHEEL_SIZE)
            .clip(CircleShape)
            .semantics { contentDescription = wheelDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(WHEEL_SIZE)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        calculateHueSatFromWheel(offset, size.width.toFloat(), onHueSatChange)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        calculateHueSatFromWheel(change.position, size.width.toFloat(), onHueSatChange)
                    }
                },
        ) {
            val radius = size.minDimension / 2f
            val centerOffset = Offset(size.width / 2f, size.height / 2f)

            // Sweep Gradient for Hue spectrum
            val sweepBrush = Brush.sweepGradient(rainbowColors, center = centerOffset)
            drawCircle(brush = sweepBrush, radius = radius, center = centerOffset)

            // Radial Gradient for Saturation (pure white at center fading to transparent at edge)
            val saturationBrush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = centerOffset,
                radius = radius,
            )
            drawCircle(brush = saturationBrush, radius = radius, center = centerOffset)

            // Value shade overlay
            if (value < 1f) {
                drawCircle(
                    color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 1f)),
                    radius = radius,
                    center = centerOffset,
                )
            }

            // Wheel Outer border
            drawCircle(
                color = Color.Gray.copy(alpha = 0.3f),
                radius = radius,
                center = centerOffset,
                style = Stroke(width = 2.dp.toPx()),
            )

            // Draw Selector Crosshair Cursor
            val angleRad = Math.toRadians(hue.toDouble())
            val r = (saturation.coerceIn(0f, 1f)) * radius
            val cursorX = centerOffset.x + (r * cos(angleRad)).toFloat()
            val cursorY = centerOffset.y + (r * sin(angleRad)).toFloat()

            drawCircle(Color.White, radius = 12f, center = Offset(cursorX, cursorY), style = Stroke(width = 3.5f))
            drawCircle(Color.Black, radius = 15f, center = Offset(cursorX, cursorY), style = Stroke(width = 1.5f))
            drawCircle(
                color = Color(ColourMath.toArgb(HsvColour(hue, saturation, value))),
                radius = 7f,
                center = Offset(cursorX, cursorY),
            )
        }
    }
}

private fun calculateHueSatFromWheel(
    offset: Offset,
    dimension: Float,
    onHueSatChange: (Float, Float) -> Unit,
) {
    val radius = dimension / 2f
    val dx = offset.x - radius
    val dy = offset.y - radius
    val dist = hypot(dx, dy)
    val sat = (dist / radius).coerceIn(0f, 1f)
    var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (angleDeg < 0f) angleDeg += 360f
    onHueSatChange(angleDeg.coerceIn(0f, 360f), sat)
}

/**
 * Brightness (Value) Slider with live color ramp.
 */
@Composable
private fun ValueBrightnessSlider(
    value: Float,
    hue: Float,
    saturation: Float,
    onValueChange: (Float) -> Unit,
) {
    val pureColor = Color(ColourMath.toArgb(HsvColour(hue, saturation, 1f)))
    Column(
        modifier = Modifier.fillMaxWidth(0.9f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.picker_brightness),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.picker_brightness_value, (value * 100).roundToInt()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Black, pureColor),
                    )
                )
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(7.dp)),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }
}

/**
 * Palette Swatches Grid organized in curated color groups.
 */
@Composable
private fun PaletteSwatchesView(
    selectedArgb: Int,
    onSelectSwatch: (Swatch) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PaletteGroup(R.string.picker_group_standard, Palette.COLOURS.take(12), selectedArgb, onSelectSwatch)
        PaletteGroup(R.string.picker_group_pastel, Palette.COLOURS.drop(12).take(6), selectedArgb, onSelectSwatch)
        PaletteGroup(R.string.picker_group_shades, Palette.COLOURS.drop(18), selectedArgb, onSelectSwatch)
    }
}

@Composable
private fun PaletteGroup(
    @StringRes title: Int,
    swatches: List<Swatch>,
    selectedArgb: Int,
    onSelectSwatch: (Swatch) -> Unit,
) {
    val resources = LocalContext.current.resources
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            swatches.forEach { swatch ->
                val isSelected = swatch.argb == selectedArgb
                // Resolved out here: a semantics block is not composable.
                val swatchDescription = stringResource(R.string.picker_swatch, swatch.name(resources))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(swatch.argb))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0x33000000),
                            shape = CircleShape,
                        )
                        .clickable { onSelectSwatch(swatch) }
                        .semantics { contentDescription = swatchDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (swatch.value < 0.5f) Color.White else Color.Black),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Saturation/Value Plane for classic rectangular color adjustment.
 */
@Composable
private fun SaturationValueSquare(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
) {
    val squareDescription = stringResource(R.string.picker_square)
    Canvas(
        modifier = Modifier
            .size(SQUARE)
            .clip(RoundedCornerShape(8.dp))
            .semantics { contentDescription = squareDescription }
            .pointerInput(Unit) {
                detectTapGestures { offset -> reportSquare(offset, size.width, size.height, onChange) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    reportSquare(change.position, size.width, size.height, onChange)
                }
            },
    ) {
        val pure = Color(ColourMath.toArgb(HsvColour(hue, 1f, 1f)))
        drawRect(Brush.horizontalGradient(listOf(Color.White, pure)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        drawCursor(
            x = saturation.coerceIn(0f, 1f) * size.width,
            y = (1f - value.coerceIn(0f, 1f)) * size.height,
        )
    }
}

private fun reportSquare(
    offset: Offset,
    width: Int,
    height: Int,
    onChange: (Float, Float) -> Unit,
) {
    if (width <= 0 || height <= 0) return
    val s = (offset.x / width).coerceIn(0f, 1f)
    val v = 1f - (offset.y / height).coerceIn(0f, 1f)
    onChange(s, v)
}

@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    val stops = remember {
        List(HUE_STOPS + 1) { i ->
            Color(ColourMath.toArgb(HsvColour(i * 360f / HUE_STOPS, 1f, 1f)))
        }
    }
    val hueBarDescription = stringResource(R.string.picker_hue)
    Canvas(
        modifier = Modifier
            .width(HUE_WIDTH)
            .height(SQUARE)
            .clip(RoundedCornerShape(8.dp))
            .semantics { contentDescription = hueBarDescription }
            .pointerInput(Unit) {
                detectTapGestures { o -> onChange(hueAt(o.y, size.height)) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ -> onChange(hueAt(change.position.y, size.height)) }
            },
    ) {
        drawRect(Brush.verticalGradient(stops))
        val y = (hue.coerceIn(0f, 360f) / 360f) * size.height
        drawLine(
            color = Color.White,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 4f,
        )
    }
}

private fun hueAt(y: Float, height: Int): Float =
    if (height <= 0) 0f else ((y / height).coerceIn(0f, 1f)) * 360f

private fun DrawScope.drawCursor(x: Float, y: Float) {
    drawCircle(Color.White, radius = 14f, center = Offset(x, y), style = Stroke(width = 4f))
    drawCircle(Color.Black, radius = 18f, center = Offset(x, y), style = Stroke(width = 2f))
}

/**
 * Hex-Code Input Field with uppercase formatting and instant numeric conversion.
 */
@Composable
private fun HexInputField(
    argb: Int,
    onArgb: (Int) -> Unit,
) {
    var text by remember(argb) { mutableStateOf(hex(argb)) }
    val focusManager = LocalFocusManager.current
    val hexInputDescription = stringResource(R.string.picker_hex_input)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(130.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "#",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 15.sp,
            )
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
                        .take(6)
                        .uppercase()
                    text = cleaned
                    if (cleaned.length == 6) {
                        try {
                            val parsed = (0xFF shl 24) or cleaned.toLong(16).toInt()
                            onArgb(parsed)
                        } catch (_: Exception) {}
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = hexInputDescription },
            )
        }
    }
}

@Composable
private fun ComparisonBadge(
    label: String,
    argb: Int,
    onClick: (() -> Unit)? = null,
) {
    // Resolved out here: a semantics block is not composable.
    val badgeDescription = "$label ${ColourNamer.name(argb, LocalContext.current.resources)}"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(argb))
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .semantics { contentDescription = badgeDescription },
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RgbChannelBreakdown(argb: Int) {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        RgbPill(label = "R", value = r, color = Color(0xFFE53935))
        RgbPill(label = "G", value = g, color = Color(0xFF43A047))
        RgbPill(label = "B", value = b, color = Color(0xFF1E88E5))
    }
}

@Composable
private fun RgbPill(label: String, value: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            color = color,
            fontSize = 12.sp,
        )
        Text(
            text = value.toString().padStart(3, ' '),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun hex(argb: Int): String = String.format("%06X", argb and 0xFFFFFF)

private val WHEEL_SIZE = 210.dp
private val SQUARE = 200.dp
private val HUE_WIDTH = 38.dp
private const val HUE_STOPS = 12
