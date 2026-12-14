// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.canvas.DrawingView
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.LayerRole

/**
 * The pro-mode layers panel (issue #37): which layer new strokes go to, what is
 * visible, and how the added layers are stacked.
 *
 * It edits the drawing through [DrawingView], which refuses while a stroke or a
 * fill is in flight and which repaints and autosaves after each change. The
 * drawing itself is not observable, so the panel redraws from a counter bumped
 * after every operation.
 *
 * Only the lines layer and the added layers can receive strokes; the colour,
 * word and reference layers are listed so they can be hidden, nothing more.
 * Colour fills always go to the colour layer, whatever is ticked here.
 */
@Composable
fun LayersDialog(view: DrawingView, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val changed: () -> Unit = { version++ }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
        title = { Text(stringResource(R.string.layers_title)) },
        text = {
            // `version` is read so the list is rebuilt after each operation.
            @Suppress("UNUSED_EXPRESSION") version
            val drawing = view.drawing
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.layers_hint),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                drawing.layers.asReversed().forEach { layer ->
                    LayerRow(view, drawing, layer, changed)
                }
                OutlinedButton(
                    onClick = {
                        val n = drawing.userLayers().size + 1
                        view.addUserLayer(context.getString(R.string.layer_default_name, n))
                        changed()
                    },
                    enabled = drawing.userLayers().size < Drawing.MAX_USER_LAYERS,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.layers_add, drawing.userLayers().size, Drawing.MAX_USER_LAYERS))
                }
            }
        },
    )
}

@Composable
private fun LayerRow(view: DrawingView, drawing: Drawing, layer: Layer, changed: () -> Unit) {
    val receives = layer.role == LayerRole.USER || layer.role == LayerRole.LINE
    val selected = if (layer.role == LayerRole.LINE) view.activeLayer == null else view.activeLayer === layer
    val label = when (layer.role) {
        LayerRole.BACKGROUND -> stringResource(R.string.layer_role_reference)
        LayerRole.PAINT -> stringResource(R.string.layer_role_colour)
        LayerRole.LINE -> stringResource(R.string.layer_role_lines)
        LayerRole.TEXT -> stringResource(R.string.layer_role_text)
        LayerRole.USER -> layer.name
    }
    val drawHere = stringResource(R.string.layer_draw_here, label)
    val visibleLabel = stringResource(R.string.layer_visible, label)
    val moveUpLabel = stringResource(R.string.layer_move_up, label)
    val moveDownLabel = stringResource(R.string.layer_move_down, label)
    val deleteLabel = stringResource(R.string.layer_delete, label)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (receives) {
                RadioButton(
                    selected = selected,
                    onClick = {
                        view.activeLayer = if (layer.role == LayerRole.USER) layer else null
                        changed()
                    },
                    modifier = Modifier.semantics { contentDescription = drawHere },
                )
            } else {
                // Keeps the labels aligned with the rows that can be ticked.
                Row(modifier = Modifier.width(48.dp)) {}
            }
            Text(label, modifier = Modifier.weight(1f), fontSize = 15.sp)
            Switch(
                checked = layer.visible,
                onCheckedChange = { view.setLayerVisible(layer, it); changed() },
                modifier = Modifier.semantics { contentDescription = visibleLabel },
            )
        }
        if (layer.role == LayerRole.USER) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = layer.opacity,
                    onValueChange = { view.setLayerOpacity(layer, it); changed() },
                    modifier = Modifier.weight(1f),
                )
                // The glyphs alone say nothing to a screen reader.
                TextButton(
                    onClick = { view.moveUserLayer(layer, up = true); changed() },
                    modifier = Modifier.semantics { contentDescription = moveUpLabel },
                ) { Text("▲") }
                TextButton(
                    onClick = { view.moveUserLayer(layer, up = false); changed() },
                    modifier = Modifier.semantics { contentDescription = moveDownLabel },
                ) { Text("▼") }
                TextButton(
                    onClick = { view.removeUserLayer(layer); changed() },
                    modifier = Modifier.semantics { contentDescription = deleteLabel },
                ) { Text("✕") }
            }
        }
    }
}
