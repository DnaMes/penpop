// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Settings have to survive a restart.
 *
 * Before this class only the theme did: brush size, opacity, stabilisation and
 * snapping all reset on every launch, which reads as the app forgetting.
 */
@RunWith(RobolectricTestRunner::class)
class AppPreferencesTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()
    private fun fresh() = AppPreferences(context())

    @Test
    fun `lock mode is off by default and survives a new instance`() {
        assertThat(fresh().lockMode).isFalse()
        fresh().lockMode = true
        assertThat(fresh().lockMode).isTrue()
    }

    @Test
    fun `snapping to points is on by default, and both snaps are remembered`() {
        assertThat(fresh().pointSnappingEnabled).isTrue()
        fresh().pointSnappingEnabled = false
        fresh().snappingEnabled = false
        assertThat(fresh().pointSnappingEnabled).isFalse()
        assertThat(fresh().snappingEnabled).isFalse()
    }

    @Test
    fun `the erdlabs intro is unseen on a fresh install, remembered, and survives a reset`() {
        assertThat(fresh().erdlabsIntroShown).isFalse()
        fresh().erdlabsIntroShown = true
        assertThat(fresh().erdlabsIntroShown).isTrue()
        fresh().resetToDefaults()
        assertThat(fresh().erdlabsIntroShown).isTrue()
    }

    @Test
    fun `the intro flag written by v0_8_1 migrates once and is removed from the old file`() {
        context().getSharedPreferences("erdlabs", Context.MODE_PRIVATE)
            .edit().putBoolean("intro_shown", true).commit()
        assertThat(fresh().erdlabsIntroShown).isTrue()
        val legacy = context().getSharedPreferences("erdlabs", Context.MODE_PRIVATE)
        assertThat(legacy.contains("intro_shown")).isFalse()
    }

    @Test
    fun `zoom is on by default`() {
        assertThat(fresh().zoomEnabled).isTrue()
    }

    @Test
    fun `zoom survives a new instance`() {
        fresh().zoomEnabled = false
        assertThat(fresh().zoomEnabled).isFalse()
    }

    @Test
    fun `smoothing is off by default so the line is exactly where the pen is`() {
        assertThat(fresh().stabilisation).isEqualTo(0f)
    }

    @Test
    fun `menus stay on screen while drawing by default`() {
        assertThat(fresh().hideMenusWhileDrawing).isFalse()
    }

    @Test
    fun `hiding the menus survives a new instance and a reset clears it`() {
        fresh().hideMenusWhileDrawing = true
        assertThat(fresh().hideMenusWhileDrawing).isTrue()
        fresh().resetToDefaults()
        assertThat(fresh().hideMenusWhileDrawing).isFalse()
    }

    @Test
    fun `brush settings survive a new instance`() {
        val prefs = fresh()
        prefs.brushSizeDp = 24f
        prefs.brushOpacity = 0.5f
        prefs.snappingEnabled = false
        val reopened = fresh()
        assertThat(reopened.brushSizeDp).isEqualTo(24f)
        assertThat(reopened.brushOpacity).isEqualTo(0.5f)
        assertThat(reopened.snappingEnabled).isFalse()
    }

    @Test
    fun `a theme written by the old ThemePreferences file is still read`() {
        // The old class used this exact file and key. Reusing both is what
        // stops an upgrade from silently resetting someone's dark mode.
        context().getSharedPreferences("penpop_theme_preferences", Context.MODE_PRIVATE)
            .edit().putBoolean("dark_mode_enabled", true).commit()
        assertThat(fresh().isDarkMode).isTrue()
    }

    @Test
    fun `hidden tools default to none and round-trip`() {
        assertThat(fresh().hiddenTools).isEmpty()
        fresh().hiddenTools = setOf(AppPreferences.TOOL_SHAPES)
        assertThat(fresh().hiddenTools).containsExactly(AppPreferences.TOOL_SHAPES)
    }

    @Test
    fun `paper colour defaults to white and round-trips`() {
        assertThat(fresh().paperColour).isEqualTo(PaperColour.WHITE)
        fresh().paperColour = PaperColour.CREAM
        assertThat(fresh().paperColour).isEqualTo(PaperColour.CREAM)
    }

    @Test
    fun `reset restores every default`() {
        val prefs = fresh()
        prefs.zoomEnabled = false
        prefs.brushSizeDp = 30f
        prefs.resetToDefaults()
        val reopened = fresh()
        assertThat(reopened.zoomEnabled).isTrue()
        assertThat(reopened.brushSizeDp).isEqualTo(BrushDefaults.SIZE_DP)
    }
}
