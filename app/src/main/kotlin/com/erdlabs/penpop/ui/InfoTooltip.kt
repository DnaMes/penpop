// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable

/** Which side of the control the help bubble opens on. */
enum class HelpSide { BELOW, START }

/**
 * Long-press help for one control: its name in bold, and one plain sentence
 * saying what it does.
 *
 * A bare name is not enough for an icon nobody recognises — "Back" does not say
 * that it undoes a stroke. The bubble stays until it is tapped away
 * (`isPersistent`), because a plain tooltip vanishes after about a second and
 * that is shorter than it takes to read a sentence.
 *
 * The wrapped control keeps its own `contentDescription`; this only adds the
 * long-press bubble, so screen readers and device tests still find it by name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoTooltip(
    title: String,
    description: String,
    side: HelpSide = HelpSide.BELOW,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            when (side) {
                HelpSide.BELOW -> TooltipAnchorPosition.Below
                HelpSide.START -> TooltipAnchorPosition.Start
            },
        ),
        tooltip = {
            RichTooltip(title = { Text(title) }) { Text(description) }
        },
        state = rememberTooltipState(isPersistent = true),
        content = content,
    )
}
