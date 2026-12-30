// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.app.ActivityOptions
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.erdlabs.penpop.persistence.AppPreferences

/**
 * Launch sequence (see [LaunchPlan]): on the first start of an installation the
 * erdlabs mark fades in and out (3.0 s), then on every start the PenPop mark
 * does (1.4 s), and the drawing screen fades in from the same backdrop.
 *
 * Every mark fades both ways. On Android 12+ the system's own splash would show
 * the PenPop icon before any of this, so that splash is made empty (see
 * `values-v31/themes.xml`). The clock starts at the first drawn frame, not when
 * the views are built: a slow tablet must still see the whole
 * sequence.
 *
 * Kept short on purpose. The primary user is a child who opens this app several
 * times a day; after the one-off intro the sequence is 1.4 s. Tapping anywhere
 * skips the whole sequence straight to drawing. With the system's animations
 * turned off nothing plays. Silent by design: no audio track. The app is used in
 * waiting rooms and at bedtime.
 */
class SplashActivity : ComponentActivity() {

    private var finished = false

    /** The two marks, kept so they can be re-measured when the window changes. */
    private var erdlabsMark: ImageView? = null
    private var penpopMark: ImageView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // PenPop is already running below: the launcher started us on top of it
        // because its intent differs from the task's first one. Going on would put
        // a second drawing screen over the open picture, both saving to it.
        if (!isTaskRoot) {
            finish()
            return
        }

        val prefs = AppPreferences(this)
        val animationsOn =
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        val plan = LaunchPlan.of(prefs.erdlabsIntroShown, animationsOn)
        if (plan.skipAll) {
            proceed()
            return
        }

        // Fullscreen: the splash should not sit inside system chrome.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val root = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(MATCH, MATCH)
            setBackgroundColor(getColor(R.color.splash_backdrop))
        }

        // Sized from the window, not left to the bitmap: the masters are 1024 px
        // and would otherwise fill whatever room they are given.
        //
        // The *window* is the measure, not the display. The app is no longer
        // pinned to landscape (issue #67), so the splash can open in a portrait
        // tablet or in a split-screen window; a mark sized for the display
        // would be larger than the window it has to fit in.
        val shortSide = shortSidePx()
        val erdlabs = centredImage(R.drawable.erdlabs_mark, (shortSide * ERDLABS_FRACTION).toInt())
            .apply { alpha = 0f }
        val penpop = centredImage(R.drawable.penpop_logo, (shortSide * PENPOP_FRACTION).toInt()).apply {
            alpha = 0f
            scaleX = START_SCALE
            scaleY = START_SCALE
        }
        erdlabsMark = erdlabs
        penpopMark = penpop
        root.addView(erdlabs)
        root.addView(penpop)
        setContentView(root)

        root.setOnClickListener {
            erdlabs.animate().cancel()
            penpop.animate().cancel()
            proceed()
        }

        // erdlabs in, hold, out; then PenPop in, hold, out; then the app. The
        // chain starts on the first frame, so a slow first draw cannot eat it.
        Choreographer.getInstance().postFrameCallback {
            if (isFinishing) return@postFrameCallback
            if (plan.erdlabs) {
                // Used up as soon as it starts: a tap or a kill mid-way still counts as seen.
                prefs.erdlabsIntroShown = true
                fadeThrough(erdlabs, LaunchPlan.ERDLABS) { showPenPop(penpop) }
            } else {
                showPenPop(penpop)
            }
        }
    }

    /**
     * The activity handles orientation and screen size itself, so it is not
     * recreated when the window changes. The marks have to be measured again,
     * or they keep the size of the window they were born in — a mark sized for
     * a full-screen tablet would overflow a split-screen window.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val shortSide = shortSidePx()
        erdlabsMark?.let { resizeMark(it, (shortSide * ERDLABS_FRACTION).toInt()) }
        penpopMark?.let { resizeMark(it, (shortSide * PENPOP_FRACTION).toInt()) }
    }

    /** The shorter side of the window, in pixels: the window, not the display, so a split-screen mark fits. */
    private fun shortSidePx(): Int = minOf(WindowSize.widthPx(resources), WindowSize.heightPx(resources))

    /** Re-measures a centred mark; the layout params carry the size. */
    private fun resizeMark(mark: ImageView, sizePx: Int) {
        val params = mark.layoutParams
        if (params.width == sizePx && params.height == sizePx) return
        params.width = sizePx
        params.height = sizePx
        mark.layoutParams = params
    }

    /** Fade [mark] in, hold, fade out; [onDone] runs when it is gone. A skip stops the chain. */
    private fun fadeThrough(mark: ImageView, t: MarkTiming, onFadeOutStart: () -> Unit = {}, onDone: () -> Unit) {
        mark.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(0L)
            .setDuration(t.fadeInMs)
            .withEndAction {
                if (isFinishing) return@withEndAction
                mark.animate()
                    .alpha(0f)
                    .setStartDelay(t.holdMs)
                    .setDuration(t.fadeOutMs)
                    .withStartAction { if (!isFinishing) onFadeOutStart() }
                    .withEndAction { if (!isFinishing) onDone() }
                    .start()
            }
            .start()
    }

    private fun showPenPop(penpop: ImageView) {
        // The app starts as the mark begins to fade out and fades in over it, so
        // the two cross-dissolve; the splash stays under it until the fade is
        // done. Starting only at the end left a bare backdrop for as long as the
        // app takes to compose.
        fadeThrough(penpop, LaunchPlan.PENPOP, onFadeOutStart = ::launchApp) { finish() }
    }

    /** Starts the app, once. Guarded so a tap during the animation cannot double-start it. */
    private fun launchApp() {
        if (finished) return
        finished = true
        // The drawing screen fades in over the splash instead of being cut to.
        // Passed as launch options: on Android 14+ the activity-transition
        // overrides configure the activity they are called ON (here the splash,
        // not the app), and overridePendingTransition is deprecated there; the
        // options work on every version.
        val fade = ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out)
        startActivity(Intent(this, MainActivity::class.java), fade.toBundle())
    }

    /** A tap: straight to the app, and out of the way. */
    private fun proceed() {
        launchApp()
        finish()
    }

    private fun centredImage(resId: Int, sizePx: Int): ImageView = ImageView(this).apply {
        setImageResource(resId)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = FrameLayout.LayoutParams(sizePx, sizePx).apply {
            gravity = Gravity.CENTER
        }
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT

        /** Mark sizes as a fraction of the screen's shorter side. */
        const val ERDLABS_FRACTION = 0.62f
        const val PENPOP_FRACTION = 0.58f

        /** PenPop grows from here to full size while it fades in. */
        const val START_SCALE = 0.9f
    }
}
