// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

/**
 * What the gallery needs to know about a drawing without loading its pixels.
 *
 * Deliberately free of Android types so it stays JVM-testable, and deliberately
 * tiny: the gallery lists every drawing on every open, and loading full layers
 * to do that would cost about 30 MB per tile.
 */
data class DrawingSummary(
    val id: String,
    val lastModified: Long,
)
