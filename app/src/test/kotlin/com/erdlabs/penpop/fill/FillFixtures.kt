// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.fill

/**
 * Synthetic pixel buffers for fill tests. Deliberately tiny and readable —
 * every fixture is small enough to reason about by hand, and none of them
 * require a device or a real Bitmap.
 */
object FillFixtures {

    const val TRANSPARENT = 0x00000000
    const val WHITE = 0xFFFFFFFF.toInt()
    const val BLACK = 0xFF000000.toInt()
    const val RED = 0xFFFF0000.toInt()

    /** Parses rows of characters into an ARGB buffer via [palette]. */
    fun parse(rows: List<String>, palette: Map<Char, Int>): IntArray {
        val w = rows[0].length
        val out = IntArray(w * rows.size)
        for (y in rows.indices) {
            require(rows[y].length == w) { "row $y has length ${rows[y].length}, expected $w" }
            for (x in 0 until w) {
                out[y * w + x] = palette[rows[y][x]]
                    ?: error("no palette entry for '${rows[y][x]}'")
            }
        }
        return out
    }

    /** '#' = opaque black line, '.' = white background. */
    fun lineArt(vararg rows: String): IntArray =
        parse(rows.toList(), mapOf('#' to BLACK, '.' to WHITE))

    /** Renders a mask back to rows for readable assertions. */
    fun render(mask: BooleanArray, width: Int): List<String> =
        mask.toList().chunked(width) { chunk ->
            chunk.joinToString("") { if (it) "#" else "." }
        }

    /** A closed 8x8 box with a 1px black border and a white interior. */
    fun closedBox(): IntArray = lineArt(
        "########",
        "#......#",
        "#......#",
        "#......#",
        "#......#",
        "#......#",
        "#......#",
        "########",
    )

    /** The same box with a 1px hole in the right wall — the "gap" case. */
    fun boxWithGap(): IntArray = lineArt(
        "########",
        "#......#",
        "#......#",
        "#.......",   // <- gap here
        "#......#",
        "#......#",
        "#......#",
        "########",
    )

    /**
     * A box whose walls are antialiased: the border ramps from black through
     * mid grey to white rather than switching in one pixel. This is what a
     * real brush stroke looks like and what breaks a tolerance-1 fill.
     */
    fun antialiasedBox(): IntArray {
        val grey = 0xFF808080.toInt()
        return parse(
            listOf(
                "########",
                "#gggggg#",
                "#g....g#",
                "#g....g#",
                "#g....g#",
                "#g....g#",
                "#gggggg#",
                "########",
            ),
            mapOf('#' to BLACK, 'g' to grey, '.' to WHITE),
        )
    }
}
