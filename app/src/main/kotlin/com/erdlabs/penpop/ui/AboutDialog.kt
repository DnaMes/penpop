// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.BuildConfig
import com.erdlabs.penpop.R


/**
 * Who made this and under what licence.
 *
 * GPL-3.0-or-later obliges us to tell the user which licence the program is
 * under; an app with no About screen at all does not do that anywhere. The
 * version comes from the build rather than a literal, so it cannot drift.
 *
 * Three things here are deliberately *not* translated, and are passed as
 * arguments so a translator sees a placeholder rather than a word to change:
 * the two brand names, and the SPDX licence identifier, which is a formal
 * identifier that has to appear exactly.
 */
@Composable
fun AboutDialog(onDismiss: () -> Unit, version: String = BuildConfig.VERSION_NAME) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogSafeFrame(),
        title = {
            Text(
                stringResource(R.string.app_name),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(
                    painter = painterResource(R.drawable.erdlabs_mark),
                    contentDescription = stringResource(R.string.brand_name),
                    modifier = Modifier.height(72.dp),
                )
                Text(stringResource(R.string.about_tagline))
                Text(stringResource(R.string.about_maker, stringResource(R.string.brand_name)))
                Text(
                    stringResource(R.string.about_version, version),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.about_licence, LICENCE),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

/**
 * The SPDX identifier, matching the `LICENSE` file at the repository root and
 * the SPDX header on every source file. Not a string resource: it is an
 * identifier rather than prose, and it must read identically in every
 * language.
 */
private const val LICENCE = "GPL-3.0-or-later"
