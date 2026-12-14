// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

/**
 * What a layer is for.
 *
 * In kid mode exactly one of each exists. In pro mode there may be many, but
 * fill still needs to know which layer acts as the fence and which receives
 * the colour.
 */
enum class LayerRole {
    /** Non-editable reference or background image for tracing and drawing alongside inspiration. */
    BACKGROUND,

    /** Colour. Sits below LINE so a fill can never damage an outline. */
    PAINT,

    /** Outlines. Acts as the fence for fills and is never modified by them. */
    LINE,

    /**
     * Written words (issue #29). Above LINE so a pen stroke drawn afterwards
     * cannot cover a name, and deliberately NOT part of the fill's fence: that
     * comes from LINE alone, so colour still runs under the letters instead of
     * stopping at them. Created on the first word; a drawing made before it
     * existed simply has none.
     */
    TEXT,

    /**
     * A layer the grown-up adds in pro mode (issue #37), any number up to
     * [Drawing.MAX_USER_LAYERS]. Raster only and outside the stroke log, which
     * describes LINE alone; never part of the fill's fence, which comes from
     * LINE alone too. Strokes drawn into one cannot damage an outline.
     */
    USER,
}
