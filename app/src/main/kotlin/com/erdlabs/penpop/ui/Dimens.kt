// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import androidx.compose.ui.unit.dp

/**
 * Control sizes, in one place so they can be reasoned about and tested.
 *
 * The old toolbar failed here measurably: text buttons rendered **16 dp** tall
 * and colour circles **39 dp**, against Material's 48 dp minimum, and the
 * circles sat 14 px from the bottom edge. Every one of those numbers was a
 * miss risk for an adult and worse for a child.
 *
 * See `docs/design/toolbar-ux.md` for the sources behind these choices.
 */
object Dimens {

    /**
     * Material's minimum touch target. Nothing tappable goes below this.
     *
     * NN/G's touch-target guidance puts the practical floor at about 1 cm,
     * which is roughly 48 dp on a typical tablet — the same number from a
     * different direction.
     */
    val MIN_TOUCH = 48.dp

    /**
     * What this app actually uses for its main controls.
     *
     * Deliberately above the minimum: the minimum is where errors *start* being
     * unlikely for an adult, and the user here is six.
     */
    val TOOL_BUTTON = 56.dp

    /**
     * Tool button inside the narrow rail.
     *
     * Below [TOOL_BUTTON] because the rail is now a single column: at 56 dp it
     * would force the rail wider than the canvas can spare. Still above
     * [MIN_TOUCH], and the tools are the controls a child hits most often, so
     * they keep a comfortable target while the rail itself gets out of the way.
     */
    val RAIL_BUTTON = MIN_TOUCH

    /**
     * Icon inside a tool button.
     *
     * Explicit rather than "button minus padding": the icons were rendering at
     * 44 dp inside a 64 dp button, which read as oversized. Shrinking the icon
     * rather than the button is deliberate — the glyph is what looked wrong,
     * and the tappable area is what a six-year-old needs, so they are tuned
     * separately. DimensTest guards the button floor.
     */
    val TOOL_ICON = 22.dp

    /** Height of the top bar — the strip the title already occupied. */
    val TOP_BAR = 52.dp

    /** Tappable size in the top bar. Matches [TOOL_BUTTON]; was 44 dp, under the floor. */
    val TOP_BUTTON = MIN_TOUCH

    /** Icon inside a top-bar button. */
    val TOP_ICON = 24.dp

    /** Colour swatch in the picker grid. */
    val SWATCH = 64.dp

    /**
     * Colour swatch in the rail's always-visible strip.
     *
     * Below [MIN_TOUCH], and that is a deliberate trade rather than an
     * oversight. Twelve swatches at 48 dp make the rail tall enough to need
     * scrolling on a 1600 px tablet, and a colour you have to scroll to is one
     * a child will not find — the same failure, in a milder form, that hiding
     * these controls behind a dialog produced in the first place. A mis-tap
     * here selects a neighbouring colour, which is instantly visible and undone
     * with one more tap; a control that cannot be reached has no recovery.
     *
     * The [GAP] gutter between neighbours means the effective target is larger
     * than the circle itself. Anything genuinely destructive stays at
     * [TOOL_BUTTON].
     */
    val RAIL_SWATCH = 27.dp

    /**
     * The rail's width — three [RAIL_SWATCH] columns plus their gaps and the
     * padding on each side.
     *
     * One column wide. 148 dp while the rail carried undo, redo, new, clear,
     * save, gallery, share and about; 116 dp once those moved to [TOP_BAR];
     * 74 dp with one column of ten tools, which did not fit the screen height
     * and had to be scrolled; two columns (114 dp) fitted but were far too wide.
     * Back to one column, 72 dp, with the three shapes and the snapping magnet
     * folded into a single "Shapes" button, so six tools and the colours fit.
     *
     * The point is the canvas: a drawing app should spend its screen on paper,
     * and on a 2560 px-wide tablet this hands roughly 500 px back compared to
     * where the rail started.
     */
    val RAIL_WIDTH = 72.dp

    /** Gap between controls, so a near-miss hits nothing rather than the wrong thing. */
    val GAP = 12.dp

    /**
     * Inset between a dialog and the window edge (and the notice pill's sides).
     *
     * At 640x360 dp landscape the Material dialogs filled the short axis and
     * clipped; the export notice pill spanned the full width with no side margin
     * (#87). Matches the mode-selection dialog's existing 16 dp frame.
     */
    val DIALOG_EDGE = 16.dp

    /** Corner rounding shared by tiles, swatches and buttons. */
    val CORNER = 16.dp

    /** Ring drawn around the selected tool, colour or size. */
    val SELECTION_RING = 4.dp

    /**
     * Diameter of the brush-size preview dot at its largest.
     *
     * Fossify Paint scales a fixed 40 dp dot by `progress / 100` with a 0.03
     * floor so it never vanishes at the minimum width. The same idea is used
     * here, against [com.erdlabs.penpop.tools.BrushSize]'s dp range.
     */
    val SIZE_PREVIEW = 32.dp

    /** Length of the vertical width slider inside the rail. */
    val RAIL_SLIDER = 120.dp
}
