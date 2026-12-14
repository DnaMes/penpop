// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.erdlabs.penpop.R
import com.erdlabs.penpop.export.ExportResult
import com.erdlabs.penpop.export.LineMode

/**
 * What to tell the person after a save. An SVG names how its lines were written,
 * and when they became a picture, why — in the terms a parent would use, because
 * "the file is not what the format's label suggested" is not something to leave
 * them to find out in their graphics program.
 */
fun exportSavedNotice(context: Context, result: ExportResult): String = when (result.lineMode) {
    null -> context.getString(R.string.export_notice_saved, result.displayName)
    LineMode.VECTOR -> context.getString(R.string.export_notice_saved_vector, result.displayName)
    LineMode.PICTURE_LEGACY -> pictureNotice(context, result, R.string.export_line_reason_legacy)
    LineMode.PICTURE_RECOLOURED -> pictureNotice(context, result, R.string.export_line_reason_recoloured)
    LineMode.PICTURE_UNVERIFIED -> pictureNotice(context, result, R.string.export_line_reason_unverified)
}

private fun pictureNotice(context: Context, result: ExportResult, reason: Int): String =
    context.getString(R.string.export_notice_saved_picture_lines, result.displayName, context.getString(reason))

/** The pill at the bottom of the screen that shows [notice] for a few seconds. */
@Composable
fun ExportNoticeBanner(notice: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Side inset matches dialogs (#87): a long notice used to span the
            // full width with no margin on a 640 dp landscape window.
            .padding(horizontal = Dimens.DIALOG_EDGE)
            .padding(bottom = 32.dp)
            .zIndex(5f),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 6.dp,
        ) {
            Text(
                text = notice,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
