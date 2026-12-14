// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.PopupWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView

/**
 * How tall the on-screen keyboard is, in pixels, on devices that do not say.
 *
 * `WindowInsets.ime` is the right answer and the app asks it first. On Android
 * 14 and older it reports 0 for this window: the activity declares
 * `adjustNothing` — deliberately, because `DrawingView` sizes its document to
 * the view and a resize would rescale the picture — and without the resize the
 * platform never tells the window the keyboard is there. Measured on the emulator's
 * API 33 instance against the tablet's API 36, same build:
 * `docs/measurements/2026-09-24-text-tool-keyboard.md`.
 *
 * `enableEdgeToEdge()` does make the insets arrive on API 33, and squeezes the
 * tool rail to a sliver on the way. Measured, and rejected.
 *
 * So the height is measured instead, by a second window that *is* resized. A
 * zero-width [PopupWindow] with `adjustResize` shrinks when the keyboard
 * appears; the difference between its visible frame and the screen is the
 * keyboard. The popup draws nothing, takes no input and never holds focus —
 * `INPUT_METHOD_NEEDED` plus `STATE_ALWAYS_HIDDEN` keep it from opening a
 * keyboard of its own, which would be a loop.
 *
 * This is the pre-insets idiom, used here as a fallback rather than as the
 * mechanism: on a device that reports the insets, the popup's number is never
 * read.
 */
@Composable
fun rememberMeasuredKeyboardHeight(): Int {
    val view = LocalView.current
    var height by remember { mutableIntStateOf(0) }

    DisposableEffect(view) {
        val probe = View(view.context)
        val popup = PopupWindow(view.context).apply {
            contentView = probe
            width = 0
            height = ViewGroup.LayoutParams.MATCH_PARENT
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            inputMethodMode = PopupWindow.INPUT_METHOD_NEEDED
            setBackgroundDrawable(null)
            isTouchable = false
            isFocusable = false
        }

        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val visible = Rect()
            probe.getWindowVisibleDisplayFrame(visible)
            // Measured against the ACTIVITY's root, not the probe's own. The
            // probe lives in the window that `adjustResize` shrinks, so its
            // rootView is already the shortened height and the difference comes
            // out as zero — which is exactly what happened on the first
            // attempt: the popup reported no keyboard and the canvas never
            // lifted. The activity's window is `adjustNothing` and keeps its
            // full height, which is the fixed rule to measure against.
            val measured = KeyboardProbe.heightFrom(
                rootHeight = view.rootView.height,
                visibleBottom = visible.bottom,
            )
            if (measured != height) height = measured
        }

        // showAtLocation needs a window token, which a view has only once it is
        // attached. Posting also keeps this off the first layout pass.
        val show = Runnable {
            if (!popup.isShowing && view.windowToken != null) {
                popup.showAtLocation(view, Gravity.NO_GRAVITY, 0, 0)
                probe.viewTreeObserver.addOnGlobalLayoutListener(listener)
            }
        }
        view.post(show)

        onDispose {
            view.removeCallbacks(show)
            if (popup.isShowing) {
                probe.viewTreeObserver.removeOnGlobalLayoutListener(listener)
                popup.dismiss()
            }
        }
    }

    return height
}

/**
 * The arithmetic behind [rememberMeasuredKeyboardHeight], apart from the
 * windows so it can be tested without either of them.
 */
object KeyboardProbe {

    /**
     * Below this, what is covered is a navigation bar or a rounding error
     * rather than a keyboard. Generous on purpose: a gesture navigation bar is
     * around 48 px, a three-button bar taller, and no keyboard is anywhere near
     * this short. Measured on the emulator's API 33 instance, the keyboard covered
     * 584 px of a 1080 px window.
     */
    const val MINIMUM_PX = 180

    /**
     * What the keyboard covers, given the activity window's height and the
     * bottom of the resized probe window's visible frame.
     *
     * [rootHeight] must come from the ACTIVITY's window, which is
     * `adjustNothing` and therefore keeps its full height. Measuring against
     * the probe's own root returns zero, because that is the window being
     * resized — the mistake cost one round trip on the device.
     */
    fun heightFrom(rootHeight: Int, visibleBottom: Int): Int {
        val covered = rootHeight - visibleBottom
        return if (covered > MINIMUM_PX) covered else 0
    }
}
