// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.tools.BrushSize
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.Swatch

/**
 * Dialog allowing users to select preset brush types (Pencil, Charcoal, Fountain Pen, Pen)
 * and fine-tune size and opacity settings with live preview.
 */
@Composable
fun BrushSettingsDialog(
    currentType: BrushType,
    currentSizeDp: Float,
    currentOpacity: Float,
    currentStabilization: Float = 0.5f,
    colour: Swatch,
    onApply: (BrushType, Float, Float, Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedType by remember { mutableStateOf(currentType) }
    var selectedSize by remember { mutableFloatStateOf(currentSizeDp) }
    var selectedOpacity by remember { mutableFloatStateOf(currentOpacity) }
    var selectedStabilization by remember { mutableFloatStateOf(currentStabilization) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.dialogSafeFrame(),
        title = {
            Text(
                text = stringResource(R.string.brush_dialog_title),
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            // Short landscape (960x600 dp and below): without a height-capped
            // scroll the smoothing row is clipped by the dialog's bottom edge.
            val scroll = rememberScrollState()
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = dialogBodyMaxHeight())
                    .verticalScroll(scroll)
                    .fadingBottomEdge(scroll),
            ) {
                // Brush preset selector cards
                Text(
                    text = stringResource(R.string.brush_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BrushTypeItem(
                        type = BrushType.PEN,
                        selected = selectedType == BrushType.PEN,
                        iconRes = R.drawable.ic_brush,
                        onClick = {
                            selectedType = BrushType.PEN
                            selectedOpacity = BrushType.PEN.defaultOpacity
                            selectedSize = BrushType.PEN.defaultSizeDp
                        },
                    )
                    BrushTypeItem(
                        type = BrushType.PAINTBRUSH,
                        selected = selectedType == BrushType.PAINTBRUSH,
                        iconRes = R.drawable.ic_brush_paintbrush,
                        onClick = {
                            selectedType = BrushType.PAINTBRUSH
                            selectedOpacity = BrushType.PAINTBRUSH.defaultOpacity
                            selectedSize = BrushType.PAINTBRUSH.defaultSizeDp
                        },
                    )
                    BrushTypeItem(
                        type = BrushType.PENCIL,
                        selected = selectedType == BrushType.PENCIL,
                        iconRes = R.drawable.ic_brush_pencil,
                        onClick = {
                            selectedType = BrushType.PENCIL
                            selectedOpacity = BrushType.PENCIL.defaultOpacity
                            selectedSize = BrushType.PENCIL.defaultSizeDp
                        },
                    )
                    BrushTypeItem(
                        type = BrushType.CHARCOAL,
                        selected = selectedType == BrushType.CHARCOAL,
                        iconRes = R.drawable.ic_brush_charcoal,
                        onClick = {
                            selectedType = BrushType.CHARCOAL
                            selectedOpacity = BrushType.CHARCOAL.defaultOpacity
                            selectedSize = BrushType.CHARCOAL.defaultSizeDp
                        },
                    )
                    BrushTypeItem(
                        type = BrushType.FOUNTAIN_PEN,
                        selected = selectedType == BrushType.FOUNTAIN_PEN,
                        iconRes = R.drawable.ic_brush_fountain_pen,
                        onClick = {
                            selectedType = BrushType.FOUNTAIN_PEN
                            selectedOpacity = BrushType.FOUNTAIN_PEN.defaultOpacity
                            selectedSize = BrushType.FOUNTAIN_PEN.defaultSizeDp
                        },
                    )
                }

                // Size slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.brush_size_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.brush_size_value, selectedSize.toInt()),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    // Resolved out here: a semantics block is not composable.
                    val sizeDescription = stringResource(R.string.brush_size_description, selectedSize.toInt())
                    Slider(
                        value = selectedSize.coerceIn(BrushSize.MIN_DP, BrushSize.MAX_DP),
                        onValueChange = { selectedSize = it },
                        valueRange = BrushSize.MIN_DP..BrushSize.MAX_DP,
                        modifier = Modifier.semantics {
                            contentDescription = sizeDescription
                        },
                    )
                }

                // Opacity slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.brush_opacity_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.brush_opacity_value, (selectedOpacity * 100).toInt()),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    // Resolved out here: a semantics block is not composable.
                    val opacityDescription = stringResource(
                        R.string.brush_opacity_description,
                        (selectedOpacity * 100).toInt(),
                    )
                    Slider(
                        value = selectedOpacity.coerceIn(0.05f, 1f),
                        onValueChange = { selectedOpacity = it },
                        valueRange = 0.05f..1f,
                        modifier = Modifier.semantics {
                            contentDescription = opacityDescription
                        },
                    )
                }

                // Stroke stabilization & tremor reduction slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.brush_stabilization_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val stabilizationPercent = (selectedStabilization * 100).toInt()
                        val stabilizationLabel = when {
                            selectedStabilization <= 0.05f -> stringResource(R.string.brush_stabilization_off, 0)
                            selectedStabilization < 0.35f ->
                                stringResource(R.string.brush_stabilization_light, stabilizationPercent)
                            selectedStabilization < 0.65f ->
                                stringResource(R.string.brush_stabilization_medium, stabilizationPercent)
                            selectedStabilization < 0.90f ->
                                stringResource(R.string.brush_stabilization_strong, stabilizationPercent)
                            else -> stringResource(R.string.brush_stabilization_max, 100)
                        }
                        Text(
                            text = stabilizationLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    // Resolved out here: a semantics block is not composable.
                    val stabilizationDescription = stringResource(
                        R.string.brush_stabilization_description,
                        (selectedStabilization * 100).toInt(),
                    )
                    Slider(
                        value = selectedStabilization.coerceIn(0f, 1f),
                        onValueChange = { selectedStabilization = it },
                        valueRange = 0f..1f,
                        modifier = Modifier.semantics {
                            contentDescription = stabilizationDescription
                        },
                    )
                }

                // Live Preview box
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        SizePreviewDot(
                            sizeDp = selectedSize,
                            colour = colour,
                            opacity = selectedOpacity,
                        )
                        Column {
                            Text(
                                text = stringResource(selectedType.title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(
                                    R.string.brush_preview_summary,
                                    selectedSize.toInt(),
                                    (selectedOpacity * 100).toInt(),
                                    (selectedStabilization * 100).toInt(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(selectedType, selectedSize, selectedOpacity, selectedStabilization)
                }
            ) {
                Text(stringResource(R.string.picker_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BrushTypeItem(
    type: BrushType,
    selected: Boolean,
    iconRes: Int,
    onClick: () -> Unit,
) {
    // Resolved out here: it labels the row for a screen reader as well as
    // titling it, and a semantics block is not composable.
    val title = stringResource(type.title)
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = title },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(type.description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
