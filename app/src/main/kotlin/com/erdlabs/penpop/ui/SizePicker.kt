// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.tools.BrushSize
import com.erdlabs.penpop.tools.Swatch
import kotlin.math.roundToInt

/**
 * On-canvas direct floating brush size slider.
 * Always available on-screen without entering menus.
 */
@Composable
fun SizePicker(
    selectedDp: Float,
    colour: Swatch,
    onPick: (Float) -> Unit,
    modifier: Modifier = Modifier,
    opacity: Float = 1.0f,
    visible: Boolean = true,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            ),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(min = 260.dp, max = 380.dp),
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Size preview dot
                SizePreviewDot(sizeDp = selectedDp, colour = colour, opacity = opacity)

                SizeSlider(selectedDp, onPick, Modifier.weight(1f))
                SizeBadge(selectedDp)
            }
        }
    }
}

/** The size slider itself, shared by the floating and the top-bar variants. */
@Composable
private fun SizeSlider(selectedDp: Float, onPick: (Float) -> Unit, modifier: Modifier) {
    // Resolved out here: a semantics block is not composable.
    val sliderDescription =
        stringResource(R.string.size_picker_description, selectedDp.roundToInt())
    Slider(
        value = selectedDp.coerceIn(BrushSize.MIN_DP, BrushSize.MAX_DP),
        onValueChange = onPick,
        valueRange = BrushSize.MIN_DP..BrushSize.MAX_DP,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = modifier.semantics { contentDescription = sliderDescription },
    )
}

/** The numerical readout next to the slider. */
@Composable
private fun SizeBadge(selectedDp: Float) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.brush_size_value, selectedDp.roundToInt()),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/**
 * The same control, sitting in the top bar instead of floating over the paper.
 *
 * The floating one covers the bottom-left corner of the canvas, so nothing can
 * be drawn there. In the top bar it covers nothing.
 */
@Composable
fun SizePickerInline(
    selectedDp: Float,
    colour: Swatch,
    onPick: (Float) -> Unit,
    modifier: Modifier = Modifier,
    opacity: Float = 1.0f,
    sliderWidth: Dp = 180.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SizePreviewDot(sizeDp = selectedDp, colour = colour, opacity = opacity)
        SizeSlider(selectedDp, onPick, Modifier.width(sliderWidth))
        SizeBadge(selectedDp)
    }
}

/**
 * Live preview of the current width, in the current colour and opacity.
 */
@Composable
fun SizePreviewDot(sizeDp: Float, colour: Swatch, opacity: Float = 1.0f) {
    val span = (BrushSize.MAX_DP - BrushSize.MIN_DP).coerceAtLeast(1f)
    val fraction = ((sizeDp - BrushSize.MIN_DP) / span).coerceIn(0f, 1f)
    val diameter = Dimens.SIZE_PREVIEW * (MIN_PREVIEW_SCALE + fraction * (1f - MIN_PREVIEW_SCALE))
    val description = stringResource(R.string.size_preview_description, sizeDp.roundToInt())
    Box(
        modifier = Modifier
            .size(Dimens.SIZE_PREVIEW)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(diameter)
                .clip(CircleShape)
                .background(Color(colour.argb).copy(alpha = opacity.coerceIn(0.01f, 1.0f)))
                .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
        )
    }
}

private const val MIN_PREVIEW_SCALE = 0.15f

