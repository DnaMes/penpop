// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.gallery

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.persistence.DrawingStore
import com.erdlabs.penpop.persistence.DrawingSummary

/**
 * The picture gallery.
 *
 * Shows and opens; **nothing can be deleted here**. A confirmation dialog is
 * not protection when the user is a child — it is one extra tap on the way to
 * losing a drawing. Deletion belongs in pro mode, where an adult is present.
 *
 * Tiles carry a `contentDescription`, which is also what makes them reachable
 * from `adb` for device testing.
 */
@Composable
fun GalleryScreen(
    store: DrawingStore,
    currentId: String,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
) {
    var drawings by remember { mutableStateOf<List<DrawingSummary>?>(null) }
    val thumbs = remember { mutableStateMapOf<String, Bitmap?>() }

    LaunchedEffect(Unit) {
        val listed = store.list()
        drawings = listed
        // Previews load one at a time rather than in one blocking pass, so the
        // grid appears immediately and fills in.
        for (summary in listed) {
            thumbs[summary.id] = store.loadThumbnail(summary.id)
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = TILE_MIN_DP.dp),
            // Inset for the system bars. Without this the first row starts at
            // y=20 and its centre falls INSIDE the status bar, which eats the
            // touch before the app ever sees it — the tile looks dead while
            // being perfectly functional a few pixels lower.
            contentPadding = WindowInsets.systemBars
                .add(WindowInsets(left = 12.dp, top = 12.dp, right = 12.dp, bottom = 12.dp))
                .asPaddingValues(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                NewDrawingTile(onClick = onNew)
            }
            items(drawings.orEmpty(), key = { it.id }) { summary ->
                DrawingTile(
                    summary = summary,
                    thumbnail = thumbs[summary.id],
                    isCurrent = summary.id == currentId,
                    onClick = { onOpen(summary.id) },
                )
            }
        }
    }
}

/** The large "start a new picture" tile, always first. */
@Composable
private fun NewDrawingTile(onClick: () -> Unit) {
    val newDrawingLabel = stringResource(R.string.gallery_new_drawing)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            // `clickable` already sets shouldMergeDescendantSemantics = true
            // (Clickable.kt, AbstractClickableNode), so the description merges
            // into the clickable node without asking. Semantics modifiers are
            // not part of pointer hit testing at all — NodeCoordinator keeps
            // PointerInputSource and SemanticsSource separate — so their order
            // here cannot affect whether the tap lands.
            .clickable(onClick = onClick)
            .semantics { contentDescription = newDrawingLabel },
        contentAlignment = Alignment.Center,
    ) {
        // A plus sign rather than a word: it reads the same to a child who
        // cannot read yet.
        Text("+", fontSize = 64.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun DrawingTile(
    summary: DrawingSummary,
    thumbnail: Bitmap?,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val tileDescription = if (isCurrent) {
        stringResource(R.string.gallery_drawing_open, summary.id)
    } else {
        stringResource(R.string.gallery_drawing, summary.id)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(
                width = if (isCurrent) 4.dp else 1.dp,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = tileDescription },
        contentAlignment = Alignment.Center,
    ) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        }
        // A drawing with no preview yet simply shows blank paper rather than a
        // spinner or an error; nothing here is worth alarming a child about.
    }
}

private const val TILE_MIN_DP = 140
