// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.input

/**
 * Decides whether a touch is a resting hand rather than something the child
 * meant.
 *
 * Measured before it was written: `docs/measurements/2026-09-25-palm-probe.md`.
 * The short version, on the Lenovo TB336FU —
 *
 * - With the pen out of range, a resting hand arrives as an ordinary `FINGER`
 *   pointer and the app draws with it. This is the reported defect.
 * - The digitiser only suppresses the palm while the pen is *in contact*, which
 *   is why the August probe concluded there was nothing to build.
 * - `FLAG_CANCELED` never arrives, so the OS retraction the app honours protects
 *   nothing here.
 * - The obvious fix — ignore fingers for a while after the pen — cannot work:
 *   in one scenario there is no pen sample at all, and in the other the palm
 *   lands *before* the pen.
 *
 * What is left, and what this class implements, is contact geometry plus the
 * pen's hover state.
 */
class PalmGuard(private val config: Config = Config()) {

    /**
     * @param sizeThreshold normalized contact size, `MotionEvent.getSize`, above
     *   which a touch is too big to be a fingertip. Measured: a palm enters at
     *   0.086-0.118 and grows past 0.27, a fingertip stays at or below 0.031.
     * @param touchMajorThreshold the same judgement from `AXIS_TOUCH_MAJOR`.
     *   Measured: palm 2.2-3.0 at touch-down and up to 6.9, fingertip at or
     *   below 0.8, passive pen at or below 0.5.
     * @param stylusRangeHoldMs how long after the last stylus sample — contact
     *   or hover — a finger is still treated as a palm. The pen leaving range
     *   has to hand the screen back to fingers promptly, or a child who puts the
     *   pen down cannot draw.
     */
    data class Config(
        val sizeThreshold: Float = 0.05f,
        val touchMajorThreshold: Float = 1.2f,
        val stylusRangeHoldMs: Long = 500,
        /**
         * The largest contact still credibly a fingertip. Measured: a fingertip
         * reached 0.031 and a passive pen 0.031, against a palm's 0.086 at
         * touch-down. These are what the thresholds tighten to while the pen is
         * in range — they do not block a fingertip, they only stop giving a
         * borderline contact the benefit of the doubt.
         */
        val fingertipSize: Float = 0.035f,
        val fingertipTouchMajor: Float = 0.9f,
    )

    /** What should happen to a pointer's samples from now on. */
    enum class Verdict {
        /** The child meant this. */
        ALLOW,

        /** A resting hand. Drop the samples, and undo anything already drawn. */
        REJECT,
    }

    private var lastStylusSampleAt = Long.MIN_VALUE
    private var hoverEndedAt = Long.MIN_VALUE
    private val rejected = mutableSetOf<Int>()

    /** A stylus sample arrived — in contact or hovering. */
    fun onStylusSeen(nowMillis: Long) {
        lastStylusSampleAt = nowMillis
    }

    /**
     * The pen entered or left hover range, where the device reports it.
     *
     * Recorded as a timestamp, never as a latched "is hovering" flag. A flag
     * that is set on enter and cleared on exit hangs on forever if the exit
     * goes missing — the pen swept out of range in one frame, the window lost
     * focus — and a stuck flag here means the finger never draws again. A
     * timestamp heals itself after [Config.stylusRangeHoldMs].
     */
    fun onStylusHover(inRange: Boolean, nowMillis: Long) {
        if (inRange) {
            lastStylusSampleAt = nowMillis
        } else {
            hoverEndedAt = nowMillis
        }
    }

    /** True while the pen was seen recently enough to still be in play. */
    fun stylusInRange(nowMillis: Long): Boolean {
        // The sentinel is compared, never subtracted: `now - Long.MIN_VALUE`
        // overflows to a negative number, which is smaller than any hold and
        // would report the pen in range before it had ever been seen. That
        // rejected every fingertip, which is the one thing this must not do.
        if (lastStylusSampleAt == Long.MIN_VALUE) return false
        // `>=`, not `>`: an exit carrying the same millisecond as the last
        // hover sample is still an exit, and on a device that batches them it
        // is the common case.
        if (hoverEndedAt >= lastStylusSampleAt) return false
        return nowMillis - lastStylusSampleAt < config.stylusRangeHoldMs
    }

    /** Forget everything about a pointer that has lifted. */
    fun onPointerUp(pointerId: Int) {
        rejected.remove(pointerId)
    }

    /** Forget every pointer, for a cancelled gesture or a new document. */
    fun reset() {
        rejected.clear()
        lastStylusSampleAt = Long.MIN_VALUE
        hoverEndedAt = Long.MIN_VALUE
    }

    /**
     * The verdict for one sample.
     *
     * **Judged on every sample, not only on touch-down.** A palm was measured
     * entering at a size of 0.004 and growing past the threshold as the hand
     * settled; a decision taken once, at the moment of contact, would have
     * admitted it. Once a pointer has been judged a palm it stays one until it
     * lifts, so a hand that shifts and briefly shrinks does not start drawing.
     */
    fun judge(
        kind: PointerKind,
        pointerId: Int,
        size: Float,
        touchMajor: Float,
        nowMillis: Long,
    ): Verdict {
        // The pen is never a palm, and neither is its eraser end.
        if (kind == PointerKind.STYLUS || kind == PointerKind.ERASER) {
            onStylusSeen(nowMillis)
            return Verdict.ALLOW
        }
        if (kind != PointerKind.FINGER) return Verdict.ALLOW

        if (pointerId in rejected) return Verdict.REJECT

        // While the pen is in range, anything bigger than a fingertip is the
        // hand holding it. Deliberately NOT "every finger is a palm": the pen
        // hovers while it is merely being held, so that rule stopped a child
        // drawing with a finger whenever a pen was anywhere near — reported
        // from the tablet the same afternoon it shipped. A fingertip still
        // draws, pen or no pen.
        if (stylusInRange(nowMillis)) {
            if (size > config.fingertipSize || touchMajor > config.fingertipTouchMajor) {
                rejected.add(pointerId)
                return Verdict.REJECT
            }
            return Verdict.ALLOW
        }

        // With no pen in play, both signals must agree. Size is normalized by
        // the platform and therefore comparable between devices; touch major is
        // in the digitiser's own units and was 0.1-6.9 here, which is plainly
        // not pixels. Requiring both means a device that reports touch major in
        // pixels — where every fingertip would clear a threshold of 1.2 —
        // fails safe: its normalized size keeps the touch allowed. A device
        // that reports neither gets no protection and no false rejection.
        if (size >= config.sizeThreshold && touchMajor >= config.touchMajorThreshold) {
            rejected.add(pointerId)
            return Verdict.REJECT
        }
        return Verdict.ALLOW
    }
}
