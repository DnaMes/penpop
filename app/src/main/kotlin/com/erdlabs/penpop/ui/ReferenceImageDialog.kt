// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.canvas.reference.ReferenceFitMode
import com.erdlabs.penpop.canvas.reference.ReferenceImageHelper
import com.erdlabs.penpop.canvas.reference.ReferenceTemplate
import com.erdlabs.penpop.canvas.reference.ReferenceTemplates

@Composable
fun ReferenceImageDialog(
    hasReference: Boolean,
    currentOpacity: Float,
    isReferenceVisible: Boolean,
    onImportBitmap: (Bitmap, ReferenceFitMode, Float) -> Unit,
    onUpdateOpacity: (Float) -> Unit,
    onToggleVisibility: (Boolean) -> Unit,
    onRemoveReference: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var opacity by remember { mutableFloatStateOf(currentOpacity) }
    var visible by remember { mutableStateOf(isReferenceVisible) }
    var selectedFitMode by remember { mutableStateOf(ReferenceFitMode.FIT_CENTER) }
    var showTemplateChooser by remember { mutableStateOf(!hasReference) }
    var loadFailed by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val bitmap = ReferenceImageHelper.loadBitmapFromUri(context, it)
            loadFailed = bitmap == null
            if (bitmap != null) {
                onImportBitmap(bitmap, selectedFitMode, opacity)
                showTemplateChooser = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_reference_image),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                        MaterialTheme.colorScheme.primary
                    ),
                )
                Text(
                    text = stringResource(R.string.reference_dialog_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.reference_dialog_intro),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )

                if (hasReference && !showTemplateChooser) {
                    // Active reference controls
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Visibility switch
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            if (visible) R.drawable.ic_visibility else R.drawable.ic_reference_image
                                        ),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = stringResource(R.string.reference_show_template),
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp,
                                    )
                                }
                                Switch(
                                    checked = visible,
                                    onCheckedChange = {
                                        visible = it
                                        onToggleVisibility(it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                                    )
                                )
                            }

                            // Opacity slider
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.reference_opacity_label),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = stringResource(R.string.brush_opacity_value, (opacity * 100).toInt()),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = opacity,
                                    onValueChange = {
                                        opacity = it
                                        onUpdateOpacity(it)
                                    },
                                    valueRange = 0.1f..1.0f,
                                    steps = 17,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.reference_opacity_light),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.reference_opacity_ideal),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(R.string.reference_opacity_strong),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Actions for active reference
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showTemplateChooser = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(stringResource(R.string.reference_choose_other), fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onRemoveReference()
                                onDismiss()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(stringResource(R.string.reference_remove), fontSize = 13.sp)
                        }
                    }
                } else {
                    // Import options: From Gallery or Preset Templates
                    Text(
                        text = stringResource(R.string.reference_step_pick_image),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )

                    // Placement fit mode selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.reference_placement_mode),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ReferenceFitMode.values().forEach { mode ->
                                FilterChip(
                                    selected = selectedFitMode == mode,
                                    onClick = { selectedFitMode = mode },
                                    label = { Text(stringResource(mode.label), fontSize = 12.sp) },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_reference_image),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.reference_load_own_image))
                    }

                    if (loadFailed) {
                        Text(
                            text = stringResource(R.string.reference_load_failed),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Text(
                        text = stringResource(R.string.reference_step_pick_template),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )

                    // Preset templates row
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(ReferenceTemplates.ALL) { template ->
                            TemplateCard(
                                template = template,
                                onSelect = {
                                    // Templates are for filling, so never crop one, and
                                    // keep it clear of the paper edge (issue #44).
                                    val rendered = ReferenceImageHelper.withMargin(
                                        template.render(800, 800),
                                        TEMPLATE_PAGE_MARGIN,
                                    )
                                    val mode = if (selectedFitMode == ReferenceFitMode.FILL_CROP) {
                                        ReferenceFitMode.FIT_CENTER
                                    } else {
                                        selectedFitMode
                                    }
                                    onImportBitmap(rendered, mode, opacity)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    if (hasReference) {
                        TextButton(
                            onClick = { showTemplateChooser = false },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(stringResource(R.string.reference_back_to_current))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(stringResource(R.string.settings_done))
            }
        },
    )
}

@Composable
private fun TemplateCard(
    template: ReferenceTemplate,
    onSelect: () -> Unit,
) {
    val previewBitmap = remember(template) {
        template.render(160, 160)
    }
    val title = stringResource(template.title)
    val templateDescription = stringResource(R.string.reference_template_content_description, title)

    Card(
        modifier = Modifier
            .width(110.dp)
            .clickable(onClick = onSelect)
            .semantics { contentDescription = templateDescription },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(0.5.dp, Color.LightGray, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = title,
                    modifier = Modifier.size(82.dp),
                )
            }
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Blank border added around a template so it never reaches the paper edge. */
private const val TEMPLATE_PAGE_MARGIN = 0.08f
