// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith

/** A window or font change must not rebuild the drawing screen: that throws away undo and zoom. */
@RunWith(AndroidJUnit4::class)
class ConfigChangesTest {

    @Test
    fun `the drawing screen handles window and font changes itself`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val handled = context.packageManager
            .getActivityInfo(ComponentName(context, MainActivity::class.java), 0).configChanges
        mapOf(
            "smallestScreenSize" to ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE,
            "screenSize" to ActivityInfo.CONFIG_SCREEN_SIZE,
            "fontScale" to ActivityInfo.CONFIG_FONT_SCALE,
            "density" to ActivityInfo.CONFIG_DENSITY,
        ).forEach { (name, flag) -> assertWithMessage(name).that(handled and flag).isEqualTo(flag) }
    }
}
