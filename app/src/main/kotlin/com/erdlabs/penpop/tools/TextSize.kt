// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.tools

/**
 * The four sizes a word can be. Four steps rather than a slider: a child picks
 * "small" or "huge", not 43 dp, and four visibly different sizes are easier to
 * tell apart than a continuous range.
 *
 * Values are density-independent pixels on screen; the drawing converts them to
 * document pixels through the current view transform, so the word lands at the
 * size it was seen at.
 */
enum class TextSize(val dp: Float) {
    SMALL(24f),
    MEDIUM(40f),
    LARGE(64f),
    HUGE(96f),
}
