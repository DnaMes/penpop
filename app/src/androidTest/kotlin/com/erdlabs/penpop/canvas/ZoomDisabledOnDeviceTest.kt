// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.document.Drawing
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

/**
 * With zoom switched off a pinch must do nothing at all.
 *
 * The setting exists because a six-year-old who pinches by accident cannot
 * pinch his way back out, and a picture stranded at 4x with the controls off
 * screen is an app that has trapped its user.
 */
@RunWith(AndroidJUnit4::class)
class ZoomDisabledOnDeviceTest {

    private fun view(zoom: Boolean): DrawingView =
        DrawingView(ApplicationProvider.getApplicationContext()).apply {
            zoomEnabled = zoom
            layout(0, 0, 1000, 800)
            drawing = Drawing.createKidMode(1000, 800)
        }

    /** Two fingers moving apart around the centre. */
    private fun pinchOutwards(v: DrawingView) {
        val t = android.os.SystemClock.uptimeMillis()
        fun ev(action: Int, x0: Float, x1: Float): MotionEvent {
            val props = arrayOf(
                MotionEvent.PointerProperties().apply { id = 0 },
                MotionEvent.PointerProperties().apply { id = 1 },
            )
            val coords = arrayOf(
                MotionEvent.PointerCoords().apply { x = x0; y = 400f; pressure = 1f },
                MotionEvent.PointerCoords().apply { x = x1; y = 400f; pressure = 1f },
            )
            return MotionEvent.obtain(t, t, action, 2, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        }
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, 400f, 600f))
        v.dispatchTouchEvent(
            ev(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 400f, 600f)
        )
        repeat(5) { i ->
            v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, 400f - i * 30, 600f + i * 30))
        }
    }

    @Test
    fun a_pinch_does_nothing_when_zoom_is_disabled() {
        val v = view(zoom = false)
        pinchOutwards(v)
        assertThat(v.viewportIsTransformed).isFalse()
    }

    @Test
    fun a_pinch_still_zooms_when_zoom_is_enabled() {
        val v = view(zoom = true)
        pinchOutwards(v)
        assertThat(v.viewportIsTransformed).isTrue()
    }
}
