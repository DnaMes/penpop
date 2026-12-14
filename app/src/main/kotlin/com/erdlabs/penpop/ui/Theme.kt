// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.erdlabs.penpop.R

/**
 * Material schemes from `erdlabs_colors.xml` (generated brand tokens).
 * No hand-written hex in chrome. Chip colours stay semantic.
 */
@Composable
private fun darkBrandScheme() = darkColorScheme(
    primary = colorResource(R.color.erdlabs_copper_light),
    onPrimary = colorResource(R.color.erdlabs_canvas_dark),
    primaryContainer = colorResource(R.color.erdlabs_copper_dark),
    onPrimaryContainer = colorResource(R.color.erdlabs_canvas),
    secondary = colorResource(R.color.erdlabs_leaf),
    onSecondary = colorResource(R.color.erdlabs_canvas_dark),
    background = colorResource(R.color.erdlabs_night_bg),
    onBackground = colorResource(R.color.erdlabs_night_ink),
    surface = colorResource(R.color.erdlabs_night_surface),
    onSurface = colorResource(R.color.erdlabs_night_ink),
    surfaceVariant = colorResource(R.color.erdlabs_night_surface_high),
    onSurfaceVariant = colorResource(R.color.erdlabs_night_ink_soft),
    // Top bar: raised step above background (same role as before).
    surfaceContainer = colorResource(R.color.erdlabs_night_surface_high),
    outline = colorResource(R.color.erdlabs_night_outline),
    outlineVariant = colorResource(R.color.erdlabs_slate),
)

@Composable
private fun lightBrandScheme() = lightColorScheme(
    primary = colorResource(R.color.erdlabs_copper_dark),
    onPrimary = colorResource(R.color.erdlabs_canvas),
    primaryContainer = colorResource(R.color.erdlabs_copper_light),
    onPrimaryContainer = colorResource(R.color.erdlabs_ink),
    secondary = colorResource(R.color.erdlabs_leaf_dark),
    onSecondary = colorResource(R.color.erdlabs_canvas),
    background = colorResource(R.color.erdlabs_daylight_bg),
    onBackground = colorResource(R.color.erdlabs_daylight_ink),
    surface = colorResource(R.color.erdlabs_daylight_surface),
    onSurface = colorResource(R.color.erdlabs_daylight_ink),
    surfaceVariant = colorResource(R.color.erdlabs_daylight_primary_soft),
    onSurfaceVariant = colorResource(R.color.erdlabs_daylight_ink_soft),
    surfaceContainer = colorResource(R.color.erdlabs_daylight_outline),
    outline = colorResource(R.color.erdlabs_daylight_outline),
    outlineVariant = colorResource(R.color.erdlabs_slate),
)

@Composable
fun PenPopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) darkBrandScheme() else lightBrandScheme()
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}

/**
 * What a control does, said in colour.
 *
 * The user cannot read yet, so the icon's shape carries only half the meaning.
 * Amber is "step back", red is "destroys work", green is "sends it somewhere".
 * Controls with no chip are the quiet ones, which is what makes the coloured
 * ones stand out.
 */
enum class ChipColour { AMBER, RED, GREEN, NONE }

/** Chip fills, light and dark, keyed by [ChipColour]. Semantic, not brand chrome. */
object ChipColours {
    fun background(chip: ChipColour, dark: Boolean): Color = when (chip) {
        ChipColour.AMBER -> if (dark) Color(0xFF4A3A16) else Color(0xFFFFF1CC)
        ChipColour.RED -> if (dark) Color(0xFF4A1F1F) else Color(0xFFFFE0E0)
        ChipColour.GREEN -> if (dark) Color(0xFF1B3A26) else Color(0xFFDCF3E4)
        ChipColour.NONE -> Color.Transparent
    }
}
