// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

/** What produced a pointer sample. */
enum class PointerKind {
    FINGER,
    STYLUS,

    /** The stylus's eraser end, when the hardware reports it. */
    ERASER,
    OTHER,
}

/**
 * One normalized input sample, free of Android types so tools can be tested
 * without a device.
 */
data class PointerEvent(
    val x: Float,
    val y: Float,
    val pressure: Float,
    val tiltRadians: Float,
    val orientationRadians: Float,
    val kind: PointerKind,
    val pointerId: Int,
    val eventTimeMillis: Long,
)
