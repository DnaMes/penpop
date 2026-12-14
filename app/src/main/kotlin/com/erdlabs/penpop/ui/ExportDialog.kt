// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.export.ExportFormat
import com.erdlabs.penpop.export.ExportOptions

/**
 * Dialog allowing users to configure and export the current canvas as a high-quality PNG
 * or scalable SVG vector file to the device gallery or share sheet.
 */
@Composable
fun ExportDialog(
    isExporting: Boolean,
    hasReferenceImage: Boolean = false,
    /**
     * The paper the drawing is on, so the export matches the screen. Defaults
     * to white, which is what every export was before the setting existed.
     */
    paperColour: Int = 0xFFFFFFFF.toInt(),
    onExportToGallery: (ExportOptions) -> Unit,
    onShare: (ExportOptions) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var format by remember { mutableStateOf(ExportFormat.PNG) }
    var includeWhiteBackground by remember { mutableStateOf(true) }
    var includeReferenceBackground by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        modifier = modifier.dialogSafeFrame(),
        title = {
            Text(
                text = stringResource(R.string.export_dialog_title),
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            // Short landscape (640x360): without a height-capped scroll the
            // paper-background row sits under the action buttons and is cut
            // off (#87). Cap the body so the column scrolls instead of growing.
            val scroll = rememberScrollState()
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = dialogBodyMaxHeight())
                    .verticalScroll(scroll)
                    .fadingBottomEdge(scroll),
            ) {
                Text(
                    text = stringResource(R.string.export_format_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Format Cards
                FormatSelectionItem(
                    format = ExportFormat.PNG,
                    selected = format == ExportFormat.PNG,
                    subtitle = stringResource(R.string.export_format_png_subtitle),
                    onClick = { format = ExportFormat.PNG },
                )

                FormatSelectionItem(
                    format = ExportFormat.SVG,
                    selected = format == ExportFormat.SVG,
                    subtitle = stringResource(R.string.export_format_svg_subtitle),
                    onClick = { format = ExportFormat.SVG },
                )

                // Background switch
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.export_paper_background),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                // Not "weißes Papier": the paper follows the
                                // setting, and a cream page exported under a
                                // label promising white is a small lie the
                                // child can see.
                                text = if (includeWhiteBackground) {
                                    stringResource(R.string.export_paper_opaque)
                                } else {
                                    stringResource(R.string.export_paper_transparent)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                        // Resolved out here: a semantics block is not composable.
                        val toggleWhiteBackgroundLabel = stringResource(R.string.export_toggle_white_background)
                        Switch(
                            checked = includeWhiteBackground,
                            onCheckedChange = { includeWhiteBackground = it },
                            modifier = Modifier.semantics {
                                contentDescription = toggleWhiteBackgroundLabel
                            }
                        )
                    }
                }

                if (hasReferenceImage) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.export_include_reference),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (includeReferenceBackground) {
                                        stringResource(R.string.export_reference_included)
                                    } else {
                                        stringResource(R.string.export_reference_excluded)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                            }
                            // Resolved out here: a semantics block is not composable.
                            val toggleReferenceLabel = stringResource(R.string.export_toggle_reference)
                            Switch(
                                checked = includeReferenceBackground,
                                onCheckedChange = { includeReferenceBackground = it },
                                modifier = Modifier.semantics {
                                    contentDescription = toggleReferenceLabel
                                }
                            )
                        }
                    }
                }

                if (isExporting) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text(
                            text = stringResource(R.string.export_in_progress),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onExportToGallery(
                        ExportOptions(
                            format = format,
                            includeWhiteBackground = includeWhiteBackground,
                            includeReferenceBackground = includeReferenceBackground,
                            paperColour = paperColour,
                        )
                    )
                },
                enabled = !isExporting,
            ) {
                Text(stringResource(R.string.export_save_to_gallery))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        onShare(
                            ExportOptions(
                                format = format,
                                includeWhiteBackground = includeWhiteBackground,
                                includeReferenceBackground = includeReferenceBackground,
                                paperColour = paperColour,
                            )
                        )
                    },
                    enabled = !isExporting,
                ) {
                    Text(stringResource(R.string.export_share))
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !isExporting,
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

@Composable
private fun FormatSelectionItem(
    format: ExportFormat,
    selected: Boolean,
    subtitle: String,
    onClick: () -> Unit,
) {
    // Resolved out here: it labels the card for a screen reader as well as
    // titling it, and a semantics block is not composable.
    val label = stringResource(format.label)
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
            .semantics { contentDescription = label },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
