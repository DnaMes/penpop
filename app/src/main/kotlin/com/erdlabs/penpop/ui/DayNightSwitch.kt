// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.erdlabs.penpop.R

/**
 * Light and dark as a switch you slide, not an icon that swaps.
 *
 * The previous control was a monochrome moon tinted the same grey as every
 * other icon, which is part of why the bar read as undifferentiated. A physical
 * switch is a thing a six-year-old already understands from every lamp in the
 * house, and the colour change says which way is which without a word.
 */
@Composable
fun DayNightSwitch(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track by animateColorAsState(
        targetValue = if (isDark) NIGHT_TRACK else DAY_TRACK,
        animationSpec = tween(ANIMATION_MS),
        label = "day-night track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (isDark) TRACK_WIDTH - THUMB - PAD * 2 else 0.dp,
        animationSpec = tween(ANIMATION_MS),
        label = "day-night thumb",
    )

    // Names what a tap will do, not what is currently on — the control is
    // pure graphics, so this is the only thing a screen reader can announce.
    // Resolved out here: a semantics block is not composable.
    val description = stringResource(
        if (isDark) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
    )
    Box(
        modifier = modifier
            .size(width = TRACK_WIDTH, height = TRACK_HEIGHT)
            .clip(CircleShape)
            .background(track)
            .clickable(onClick = onToggle)
            .semantics { contentDescription = description }
            .padding(PAD),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(THUMB)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (isDark) R.drawable.ic_dark_mode else R.drawable.ic_light_mode
                ),
                contentDescription = null,
                tint = if (isDark) NIGHT_ICON else DAY_ICON,
                modifier = Modifier.size(THUMB - 8.dp),
            )
        }
    }
}

private val TRACK_WIDTH = 56.dp
private val TRACK_HEIGHT = 32.dp
private val THUMB = 26.dp
private val PAD = 3.dp
private const val ANIMATION_MS = 200

private val DAY_TRACK = Color(0xFFFFD54F)
private val NIGHT_TRACK = Color(0xFF3949AB)
private val DAY_ICON = Color(0xFFFFA000)
private val NIGHT_ICON = Color(0xFF3949AB)
