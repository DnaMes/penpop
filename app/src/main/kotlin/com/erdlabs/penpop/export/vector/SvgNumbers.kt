// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import java.util.Locale
import kotlin.math.abs

object SvgNumbers {
    fun fmt(v: Float): String {
        require(v.isFinite()) { "SVG number must be finite: $v" }
        if (abs(v) < 0.005f) return "0"
        val text = String.format(Locale.ROOT, "%.2f", v)
        var end = text.length
        while (end > 0 && text[end - 1] == '0') end--
        if (end > 0 && text[end - 1] == '.') end--
        return text.substring(0, end)
    }
}
