// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The numbers come from `docs/measurements/2026-09-25-palm-probe.md`, measured
 * on a test tablet with an adult hand. Where a test uses a literal, it is a
 * value that was actually observed, not one that was convenient.
 */
class PalmGuardTest {

    private val guard = PalmGuard()

    // Observed at touch-down: palm size 0.086-0.118 with touchMajor 2.2-3.0.
    private fun palm(id: Int = 0, now: Long = 1_000) =
        guard.judge(PointerKind.FINGER, id, size = 0.118f, touchMajor = 3.0f, nowMillis = now)

    // Observed for a deliberate fingertip: size 0.016-0.031, touchMajor 0.1-0.8.
    private fun fingertip(id: Int = 1, now: Long = 1_000) =
        guard.judge(PointerKind.FINGER, id, size = 0.031f, touchMajor = 0.8f, nowMillis = now)

    @Test
    fun `a resting hand is rejected`() {
        assertThat(palm()).isEqualTo(PalmGuard.Verdict.REJECT)
    }

    @Test
    fun `a fingertip still draws`() {
        // The rule the whole feature is subordinate to: a child without a pen
        // must be able to draw with a finger.
        assertThat(fingertip()).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `the passive pen still draws`() {
        // It reports as FINGER with size 0.004-0.031 and touchMajor 0.1-0.5.
        // Nothing can tell it from a fingertip, so it must not be rejected.
        val verdict = guard.judge(PointerKind.FINGER, 2, size = 0.031f, touchMajor = 0.5f, nowMillis = 1_000)
        assertThat(verdict).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `the stylus is never a palm`() {
        assertThat(guard.judge(PointerKind.STYLUS, 0, 0.9f, 9f, 1_000))
            .isEqualTo(PalmGuard.Verdict.ALLOW)
        assertThat(guard.judge(PointerKind.ERASER, 0, 0.9f, 9f, 1_000))
            .isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `a palm that enters small and grows is caught when it grows`() {
        // Contact 3 of the measurement: in at 0.004 / 0.1, out at 0.067 / 1.7.
        // A check made only at touch-down would have admitted it.
        val small = guard.judge(PointerKind.FINGER, 7, size = 0.004f, touchMajor = 0.1f, nowMillis = 1_000)
        assertThat(small).isEqualTo(PalmGuard.Verdict.ALLOW)

        val grown = guard.judge(PointerKind.FINGER, 7, size = 0.067f, touchMajor = 1.7f, nowMillis = 1_050)
        assertThat(grown).isEqualTo(PalmGuard.Verdict.REJECT)
    }

    @Test
    fun `a rejected pointer stays rejected even if it shrinks again`() {
        assertThat(palm(id = 3)).isEqualTo(PalmGuard.Verdict.REJECT)
        val shrunk = guard.judge(PointerKind.FINGER, 3, size = 0.004f, touchMajor = 0.1f, nowMillis = 1_100)
        assertThat(shrunk).isEqualTo(PalmGuard.Verdict.REJECT)
    }

    @Test
    fun `lifting a finger clears its verdict, so the next touch starts fresh`() {
        assertThat(palm(id = 4)).isEqualTo(PalmGuard.Verdict.REJECT)
        guard.onPointerUp(4)
        assertThat(fingertip(id = 4, now = 2_000)).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `a fingertip still draws while the pen hovers`() {
        // Reported from the tablet: holding the pen stopped the finger drawing
        // at all, because the pen hovers merely from being held. A fingertip
        // has to keep working, pen or no pen.
        guard.onStylusHover(inRange = true, nowMillis = 1_000)
        assertThat(fingertip(now = 1_010)).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `a hand resting while the pen hovers is rejected sooner`() {
        // The writing posture: pen in the hand, hand on the glass. Bigger than
        // a fingertip and the pen is in play, so it does not get the benefit of
        // the doubt that it would with no pen around.
        guard.onStylusHover(inRange = true, nowMillis = 1_000)
        val settling = guard.judge(PointerKind.FINGER, 5, size = 0.04f, touchMajor = 1.0f, nowMillis = 1_010)
        assertThat(settling).isEqualTo(PalmGuard.Verdict.REJECT)
    }

    @Test
    fun `the same borderline contact is allowed with no pen in play`() {
        val settling = guard.judge(PointerKind.FINGER, 6, size = 0.04f, touchMajor = 1.0f, nowMillis = 1_010)
        assertThat(settling).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `the pen leaving range hands the screen back at once`() {
        guard.onStylusHover(inRange = true, nowMillis = 1_000)
        guard.onStylusHover(inRange = false, nowMillis = 1_000)
        val borderline = guard.judge(PointerKind.FINGER, 7, size = 0.04f, touchMajor = 1.0f, nowMillis = 1_010)
        assertThat(borderline).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `a missing hover exit heals instead of blocking fingers forever`() {
        // A latched "is hovering" flag would hang on if the exit went missing —
        // the pen swept out of range in one frame, the window lost focus — and
        // a stuck flag means the finger never draws again. The timestamp
        // expires on its own.
        guard.onStylusHover(inRange = true, nowMillis = 1_000)
        val duringHold = guard.judge(PointerKind.FINGER, 8, size = 0.04f, touchMajor = 1.0f, nowMillis = 1_100)
        assertThat(duringHold).isEqualTo(PalmGuard.Verdict.REJECT)
        guard.onPointerUp(8)

        val afterHold = guard.judge(PointerKind.FINGER, 9, size = 0.04f, touchMajor = 1.0f, nowMillis = 1_600)
        assertThat(afterHold).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `a hand resting during a pen stroke is a palm`() {
        guard.judge(PointerKind.STYLUS, 0, 0f, 0f, nowMillis = 5_000)
        assertThat(palm(id = 8, now = 5_020)).isEqualTo(PalmGuard.Verdict.REJECT)
    }

    @Test
    fun `a fingertip still draws during a pen stroke`() {
        guard.judge(PointerKind.STYLUS, 0, 0f, 0f, nowMillis = 5_000)
        assertThat(fingertip(id = 9, now = 5_020)).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `size alone is not enough, and neither is touch major alone`() {
        // A device reporting touch major in pixels would have every fingertip
        // clear 1.2; requiring both keeps it drawing.
        val pixelScale = guard.judge(PointerKind.FINGER, 9, size = 0.02f, touchMajor = 60f, nowMillis = 1_000)
        assertThat(pixelScale).isEqualTo(PalmGuard.Verdict.ALLOW)

        // And a device that reports size but not touch major gets no false
        // rejection either.
        val noMajor = guard.judge(PointerKind.FINGER, 10, size = 0.4f, touchMajor = 0f, nowMillis = 1_000)
        assertThat(noMajor).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `a device that reports nothing gets no protection and no false rejection`() {
        val verdict = guard.judge(PointerKind.FINGER, 11, size = 0f, touchMajor = 0f, nowMillis = 1_000)
        assertThat(verdict).isEqualTo(PalmGuard.Verdict.ALLOW)
    }

    @Test
    fun `reset forgets the pen and every pointer`() {
        guard.onStylusHover(inRange = true, nowMillis = 1_000)
        guard.reset()
        assertThat(guard.stylusInRange(1_010)).isFalse()
        assertThat(fingertip(now = 1_010)).isEqualTo(PalmGuard.Verdict.ALLOW)
    }
}
