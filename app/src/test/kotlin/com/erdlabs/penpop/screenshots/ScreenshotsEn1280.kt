// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.screenshots

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w1280dp-h800dp-land-xhdpi")
class ScreenshotsEn1280 : ScreenshotScenarios("en-1280x800", scale = 0.5)
