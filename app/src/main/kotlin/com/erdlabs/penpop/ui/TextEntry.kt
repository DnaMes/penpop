// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erdlabs.penpop.R
import com.erdlabs.penpop.tools.TextSize
import com.erdlabs.penpop.tools.TextTool
import kotlin.math.roundToInt

/**
 * A word being typed: where it starts in the canvas view (its left baseline),
 * what has been typed, and the chosen size. Lives in Compose until it is
 * committed, at which point [com.erdlabs.penpop.canvas.DrawingView.commitText]
 * draws it into the picture.
 */
data class TextEdit(
    val viewX: Float,
    val viewY: Float,
    val text: String = "",
    val size: TextSize = TextSize.MEDIUM,
)

/**
 * The typing field, placed over the canvas at the tapped point.
 *
 * Compose hosts the keyboard connection; a custom View would need its own
 * `InputConnection`. The field uses the same typeface, size and colour as
 * [TextTool], so what is seen while typing is what lands in the picture.
 *
 * Kept apart from [TextEntryBar] on purpose: when the keyboard would cover the
 * word the canvas and this field are translated upward together, and the bar
 * must stay put or its confirm button would leave the screen with them.
 */
@Composable
fun TextEntryField(
    edit: TextEdit,
    colourArgb: Int,
    onEdit: (TextEdit) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val sizePx = with(density) { edit.size.dp.dp.toPx() }
    val ascentPx = TextTool.ascentPx(sizePx)
    val focus = remember { FocusRequester() }
    val ink = Color(colourArgb)
    val outline = MaterialTheme.colorScheme.primary
    val fieldDescription = stringResource(R.string.text_field)

    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(modifier = modifier.fillMaxSize()) {
        BasicTextField(
            value = edit.text,
            onValueChange = { onEdit(edit.copy(text = it)) },
            // More than one line: a child writing "Für Mama" and wanting the
            // name underneath used to have to place a second text object by
            // hand and guess the spacing. Enter starts a line; the tick in the
            // bar is what finishes, which it already was.
            singleLine = false,
            textStyle = TextStyle(
                color = ink,
                fontSize = with(density) { sizePx.toSp() },
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Top,
                    trim = LineHeightStyle.Trim.None,
                ),
            ),
            cursorBrush = SolidColor(ink),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                // Not Done: Enter has to make a new line now. Confirming is the
                // tick, which sits in a bar that stays reachable even where the
                // keyboard covers the field.
                imeAction = ImeAction.None,
            ),
            keyboardActions = KeyboardActions(),
            modifier = Modifier
                .offset { IntOffset(edit.viewX.roundToInt(), (edit.viewY - ascentPx).roundToInt()) }
                .widthIn(min = with(density) { (sizePx / 2f).toDp() })
                .focusRequester(focus)
                .semantics { contentDescription = fieldDescription }
                // A thin frame around the field so it is obvious where typing
                // happens. drawBehind, not border+padding: padding would move
                // the text off the baseline it is anchored to.
                .drawBehind {
                    val m = 6.dp.toPx()
                    drawRoundRect(
                        color = outline.copy(alpha = 0.55f),
                        topLeft = Offset(-m, -m),
                        size = Size(size.width + 2 * m, size.height + 2 * m),
                        cornerRadius = CornerRadius(8.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                },
        )
    }
}

/** The four sizes, a cancel and a confirm. */
@Composable
fun TextEntryBar(
    edit: TextEdit,
    onEdit: (TextEdit) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.padding(top = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (size in TextSize.entries) {
                SizeChip(size = size, selected = size == edit.size) { onEdit(edit.copy(size = size)) }
            }
            BarButton(label = "✕", description = stringResource(R.string.text_cancel), onClick = onCancel)
            BarButton(
                label = "✓",
                description = stringResource(R.string.text_confirm),
                emphasised = true,
                onClick = onConfirm,
            )
        }
    }
}

@Composable
private fun SizeChip(size: TextSize, selected: Boolean, onClick: () -> Unit) {
    val description = stringResource(
        when (size) {
            TextSize.SMALL -> R.string.text_size_small
            TextSize.MEDIUM -> R.string.text_size_medium
            TextSize.LARGE -> R.string.text_size_large
            TextSize.HUGE -> R.string.text_size_huge
        },
    )
    Box(
        modifier = Modifier
            .size(Dimens.MIN_TOUCH)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "A",
            // The letter itself grows with the size it stands for.
            fontSize = (14 + TextSize.entries.indexOf(size) * 5).sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BarButton(label: String, description: String, emphasised: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(Dimens.MIN_TOUCH)
            .clip(CircleShape)
            .background(
                if (emphasised) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = if (emphasised) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
