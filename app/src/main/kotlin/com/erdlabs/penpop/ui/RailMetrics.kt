// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import kotlin.math.ceil

/**
 * How tall the tool rail needs to be, in dp, for a given number of columns.
 *
 * Plain arithmetic on dp values rather than Compose measurement, for one
 * reason: the rail has to decide between one column and two *before* it lays
 * itself out, and a decision made from a measured height would settle a frame
 * late and flicker. It also makes the decision testable on the JVM, the way the
 * `fill` package's calibration is.
 *
 * The numbers mirror [Dimens]; the caller passes them in so this file stays
 * free of Compose types and its tests need no device.
 */
object RailMetrics {

    /**
     * Height the rail's content occupies, in dp.
     *
     * @param toolCount buttons in the tool grid — six to eight, depending on
     *   which tools the settings screen hides.
     * @param toolColumns columns those buttons are laid out in.
     * @param colourCount swatches in the quick palette.
     * @param colourColumns columns those swatches are laid out in.
     */
    fun requiredHeightDp(
        toolCount: Int,
        toolColumns: Int,
        colourCount: Int,
        colourColumns: Int,
        buttonDp: Float,
        swatchDp: Float,
        gapDp: Float,
        /**
         * Whether the "more colours" control is a swatch inside the palette
         * grid rather than a full-height button under it. It is a
         * colour-picking control like the swatches beside it, and at swatch
         * size with the gap gutter around it the effective target stays large
         * enough — see [Dimens.RAIL_SWATCH]. Worth about 21 dp, which is what
         * decides whether the rail fits a 359 dp column.
         */
        moreColoursAsSwatch: Boolean = false,
        /** Slack added to the result, so a layout is not chosen to the pixel. */
        marginDp: Float = 0f,
    ): Float {
        require(toolCount >= 0 && colourCount >= 0) { "counts must not be negative" }
        require(toolColumns >= 1 && colourColumns >= 1) { "columns must be at least 1" }

        val half = gapDp / 2f

        // Each section is a rounded surface with half-gap padding all round and
        // half-gap between its rows.
        fun section(rows: Int, rowHeight: Float, extraRows: Int = 0): Float {
            val total = rows + extraRows
            if (total == 0) return 0f
            return half * 2 + total * rowHeight + (total - 1) * half
        }

        val toolRows = ceil(toolCount / toolColumns.toFloat()).toInt()
        val colourRows = ceil(colourCount / colourColumns.toFloat()).toInt()

        // The colour section carries the swatch rows plus the "more colours"
        // button, which is a full-height button rather than a swatch.
        val tools = section(toolRows, buttonDp)
        val colours = if (moreColoursAsSwatch) {
            // The button joins the grid as one more swatch-sized cell.
            val rows = ceil((colourCount + 1) / colourColumns.toFloat()).toInt()
            section(rows, swatchDp)
        } else if (colourRows == 0) {
            section(0, swatchDp)
        } else {
            half * 2 + colourRows * swatchDp + (colourRows - 1) * half + half + buttonDp
        }

        // The rail's own padding above and below, and the gap between sections.
        return half * 2 + tools + half + colours + marginDp
    }

    /**
     * Width the rail needs for [toolColumns] columns of [buttonDp] buttons.
     *
     * Section padding on both sides, plus a half gap between neighbours.
     */
    fun requiredWidthDp(toolColumns: Int, buttonDp: Float, gapDp: Float): Float {
        require(toolColumns >= 1) { "columns must be at least 1" }
        val half = gapDp / 2f
        return half * 2 + toolColumns * buttonDp + (toolColumns - 1) * half
    }

    /**
     * The rail's layout for one window: columns, palette size, and whether the
     * "more colours" control folds into the palette grid.
     */
    data class Plan(
        val toolColumns: Int,
        val colourColumns: Int,
        val moreColoursAsSwatch: Boolean,
        /** How many quick swatches the palette shows. */
        val swatchCount: Int,
    )

    /**
     * Picks the rail layout for a window of [windowWidthDp] by [railHeightDp].
     *
     * Two constraints fight each other, and which one wins depends on the
     * window:
     *
     * - The **height** wants as few rows as possible, which means more columns
     *   and therefore a wider rail. That is what made the rail two columns on
     *   a 411 dp screen.
     * - The **width** wants the canvas to keep at least [minCanvasDp], because
     *   the rail sits next to the paper and takes the room from it.
     *
     * A portrait tablet has height to spare and width to spare, so it takes the
     * roomiest layout. A split-screen window is short *and* narrow: there the
     * canvas wins, the rail stays one column wide, and the rail scrolls rather
     * than eating the paper.
     *
     * The order of the candidates is "roomiest first" — the same order the
     * rail used before, so a window that is roomy enough still gets the twelve
     * quick colours it always had.
     *
     * @param windowWidthDp width of the app window in dp.
     * @param railHeightDp height the rail has under the top bar, in dp.
     * @param minCanvasDp width the paper must keep, in dp.
     * @param oneColumnWidthDp width of the one-column rail, in dp.
     * @param paletteTiers quick-palette sizes to try, roomiest first.
     */
    fun planFor(
        windowWidthDp: Float,
        railHeightDp: Float,
        toolCount: Int,
        buttonDp: Float,
        swatchDp: Float,
        gapDp: Float,
        minCanvasDp: Float,
        oneColumnWidthDp: Float = buttonDp + 2f * gapDp,
        paletteTiers: List<Int> = listOf(12, 10, 8, 6),
        marginDp: Float = 0f,
    ): Plan {
        require(toolCount >= 0) { "tool count must not be negative" }
        require(paletteTiers.isNotEmpty()) { "at least one palette tier is needed" }

        val candidates = paletteTiers.map { Plan(1, 2, false, it) } + listOf(
            Plan(2, 3, false, paletteTiers.last()),
            Plan(2, 3, true, paletteTiers.last()),
            Plan(3, 3, true, paletteTiers.last()),
        )

        fun widthOf(plan: Plan): Float =
            if (plan.toolColumns > 1) requiredWidthDp(plan.toolColumns, buttonDp, gapDp) else oneColumnWidthDp

        fun heightOf(plan: Plan): Float = requiredHeightDp(
            toolCount = toolCount,
            toolColumns = plan.toolColumns,
            colourCount = plan.swatchCount,
            colourColumns = plan.colourColumns,
            buttonDp = buttonDp,
            swatchDp = swatchDp,
            gapDp = gapDp,
            moreColoursAsSwatch = plan.moreColoursAsSwatch,
            marginDp = marginDp,
        )

        // Windows that cannot spare the canvas at all fall back to the
        // narrowest rail: something has to give, and a rail that is too wide
        // for the window takes the paper away entirely.
        val narrowest = candidates.filter { it.toolColumns == 1 }
        val pool = candidates.filter { widthOf(it) + minCanvasDp <= windowWidthDp }
            .ifEmpty { narrowest }

        return pool.firstOrNull { heightOf(it) <= railHeightDp }
            // Nothing fits the height: take the shortest rail, so the least of
            // it is below the fold.
            ?: pool.minByOrNull { heightOf(it) }
            ?: Plan(1, 2, false, paletteTiers.last())
    }
}
