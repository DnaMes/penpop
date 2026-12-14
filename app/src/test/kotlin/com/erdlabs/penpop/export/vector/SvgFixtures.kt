// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

fun strokeSvg(width: Int, height: Int, pathData: String, colour: Int, fillOpacity: Float): String {
    val rgb = colour and 0x00ffffff
    return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$width\" height=\"$height\" viewBox=\"0 0 $width $height\"><path d=\"$pathData\" fill=\"#${rgb.toString(16).padStart(6, '0')}\" fill-opacity=\"${SvgNumbers.fmt(fillOpacity)}\"/></svg>"
}
