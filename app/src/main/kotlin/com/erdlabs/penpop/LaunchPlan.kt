// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

/** One mark of the launch sequence: fade in, hold, fade out. */
data class MarkTiming(val fadeInMs: Long, val holdMs: Long, val fadeOutMs: Long) {
    val totalMs: Long get() = fadeInMs + holdMs + fadeOutMs
}

/**
 * What the launch sequence shows on this start.
 *
 * The erdlabs mark plays once per installation (label rule: never on every
 * launch); the PenPop logo plays on every start. With the system's animations
 * turned off nothing plays at all, and the intro is not used up, so it still
 * plays once animations are back on.
 */
data class LaunchPlan(val erdlabs: Boolean, val penpop: Boolean) {

    /** Nothing to show: go straight to the drawing screen. */
    val skipAll: Boolean get() = !erdlabs && !penpop

    companion object {
        /** 3.0 s, the erdlabs label phase: fade in 0.8, hold 1.4, fade out 0.8. */
        val ERDLABS = MarkTiming(fadeInMs = 800, holdMs = 1_400, fadeOutMs = 800)

        /** About 1.4 s: fade in 0.4, hold 0.6, fade out 0.4. */
        val PENPOP = MarkTiming(fadeInMs = 400, holdMs = 600, fadeOutMs = 400)

        fun of(introShown: Boolean, animationsOn: Boolean): LaunchPlan =
            if (!animationsOn) LaunchPlan(erdlabs = false, penpop = false)
            else LaunchPlan(erdlabs = !introShown, penpop = true)
    }
}
