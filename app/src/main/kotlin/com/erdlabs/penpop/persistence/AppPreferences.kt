// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.erdlabs.penpop.R
import com.erdlabs.penpop.document.PaperPattern

/**
 * Paper a new drawing starts on.
 *
 * [label] names the colour for anyone who cannot see the swatch. The constant
 * names (`WHITE`, `CREAM`, `BLUE`) are what gets written to preferences, so
 * they are data and must not be renamed to suit a display; the resource is the
 * display, and the two are deliberately separate.
 */
enum class PaperColour(val argb: Int, @StringRes val label: Int) {
    WHITE(0xFFFFFFFF.toInt(), R.string.paper_white),
    CREAM(0xFFFDF6E3.toInt(), R.string.paper_cream),
    BLUE(0xFFEAF4FF.toInt(), R.string.paper_blue),
}

/** Defaults kept in one place so [AppPreferences.resetToDefaults] cannot drift. */
object BrushDefaults {
    const val SIZE_DP = 6f
    const val OPACITY = 1.0f
    /**
     * Off: the line is exactly where the pen is. Smoothing steadies a shaky hand
     * but pulls the drawn body of the stroke off the pen's real path, which
     * reads as lag on a fast stroke; it is an opt-in in the brush settings.
     */
    const val STABILISATION = 0f
}

/**
 * Every setting that has to survive a restart.
 *
 * Deliberately keeps the file and the dark-mode key that `ThemePreferences`
 * used, so upgrading does not reset a theme somebody already chose.
 */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyIntroFlag(context)
    }

    /**
     * One-shot upgrade from the flag 0.8.1 wrote to its own file. Without it an
     * existing install would replay the erdlabs intro once after updating.
     */
    private fun migrateLegacyIntroFlag(context: Context) {
        val legacy = context.getSharedPreferences(LEGACY_INTRO_PREFS_NAME, Context.MODE_PRIVATE)
        if (!legacy.contains(LEGACY_KEY_INTRO_SHOWN)) return
        val shown = legacy.getBoolean(LEGACY_KEY_INTRO_SHOWN, false)
        prefs.edit()
            .putBoolean(KEY_ERDLABS_INTRO_SHOWN, erdlabsIntroShown || shown)
            .apply()
        legacy.edit().remove(LEGACY_KEY_INTRO_SHOWN).apply()
    }

    var isDarkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    var zoomEnabled: Boolean
        get() = prefs.getBoolean(KEY_ZOOM, true)
        set(value) = prefs.edit().putBoolean(KEY_ZOOM, value).apply()

    /**
     * Whether the tool rail and the size slider step aside while a stroke is
     * being drawn. Off by default: when the rail leaves the layout the canvas
     * view changes width, the picture is refitted, and it visibly zooms every
     * time the pen touches down and lifts. Off keeps the menus on screen and the
     * canvas geometry fixed.
     */
    var hideMenusWhileDrawing: Boolean
        get() = prefs.getBoolean(KEY_HIDE_MENUS, false)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_MENUS, value).apply()

    /**
     * Whether the erdlabs intro has been shown on this installation. It plays
     * once, never on every launch (label rule); only the product logo follows
     * every start.
     */
    var erdlabsIntroShown: Boolean
        get() = prefs.getBoolean(KEY_ERDLABS_INTRO_SHOWN, false)
        set(value) = prefs.edit().putBoolean(KEY_ERDLABS_INTRO_SHOWN, value).apply()

    /**
     * Pro mode (issue #36): shows the layers panel. Off by default, and it only
     * adds controls: a drawing made in pro mode opens in easy mode with every
     * layer still composited.
     */
    var proMode: Boolean
        get() = prefs.getBoolean(KEY_PRO_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_PRO_MODE, value).apply()

    /**
     * Whether the app asks "Kind oder Profi?" on cold start.
     * True by default, allowing the parent or child to pick the right workspace.
     */
    var askModeOnStartup: Boolean
        get() = prefs.getBoolean(KEY_ASK_MODE_ON_STARTUP, true)
        set(value) = prefs.edit().putBoolean(KEY_ASK_MODE_ON_STARTUP, value).apply()

    /**
     * Whether the app pins itself to the screen (issue #27). Off by default: a
     * pinned app can only be left with the system's unpin gesture.
     */
    var lockMode: Boolean
        get() = prefs.getBoolean(KEY_LOCK_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCK_MODE, value).apply()

    var paperColour: PaperColour
        get() = runCatching { PaperColour.valueOf(prefs.getString(KEY_PAPER, null) ?: "") }
            .getOrDefault(PaperColour.WHITE)
        set(value) = prefs.edit().putString(KEY_PAPER, value.name).apply()

    /** The printed rule a new drawing starts with (#48). Stored by enum name, unknown means plain. */
    var paperPattern: PaperPattern
        get() = PaperPattern.fromName(prefs.getString(KEY_PATTERN, null))
        set(value) = prefs.edit().putString(KEY_PATTERN, value.name).apply()

    var brushSizeDp: Float
        get() = prefs.getFloat(KEY_BRUSH_SIZE, BrushDefaults.SIZE_DP)
        set(value) = prefs.edit().putFloat(KEY_BRUSH_SIZE, value).apply()

    var brushOpacity: Float
        get() = prefs.getFloat(KEY_BRUSH_OPACITY, BrushDefaults.OPACITY)
        set(value) = prefs.edit().putFloat(KEY_BRUSH_OPACITY, value).apply()

    var stabilisation: Float
        get() = prefs.getFloat(KEY_STABILISATION, BrushDefaults.STABILISATION)
        set(value) = prefs.edit().putFloat(KEY_STABILISATION, value).apply()

    var snappingEnabled: Boolean
        get() = prefs.getBoolean(KEY_SNAPPING, true)
        set(value) = prefs.edit().putBoolean(KEY_SNAPPING, value).apply()

    /** Shapes catch on the ends and corners of what is drawn (issue #47). On by default. */
    var pointSnappingEnabled: Boolean
        get() = prefs.getBoolean(KEY_POINT_SNAPPING, true)
        set(value) = prefs.edit().putBoolean(KEY_POINT_SNAPPING, value).apply()

    var pressureEnabled: Boolean
        get() = prefs.getBoolean(KEY_PRESSURE, true)
        set(value) = prefs.edit().putBoolean(KEY_PRESSURE, value).apply()

    /**
     * On by default since 2026-09-25.
     *
     * It was off because the switch used to mean "ignore every finger", and a
     * palm-rejection bug then meant the child could not draw at all. It no
     * longer means that: PalmGuard rejects a contact the size of a hand and
     * lets a fingertip through, both measured on the target tablet
     * (docs/measurements/2026-09-25-palm-probe.md). A device that reports
     * neither contact size nor touch major gets no protection and no false
     * rejection, so defaulting to on cannot take finger drawing away.
     */
    var palmRejection: Boolean
        get() = prefs.getBoolean(KEY_PALM, true)
        set(value) = prefs.edit().putBoolean(KEY_PALM, value).apply()

    var hiddenTools: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN_TOOLS, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN_TOOLS, value).apply()


    /**
     * Clears every setting, the theme included — the file is shared with it.
     * The intro flag is not a setting: resetting must not replay the intro.
     */
    fun resetToDefaults() {
        val introShown = erdlabsIntroShown
        prefs.edit().clear().putBoolean(KEY_ERDLABS_INTRO_SHOWN, introShown).apply()
    }

    companion object {
        const val TOOL_SHAPES = "shapes"
        const val TOOL_REFERENCE = "reference"
        const val TOOL_EXPORT = "export"

        // The file and this key are inherited from ThemePreferences on purpose.
        private const val PREFS_NAME = "penpop_theme_preferences"
        private const val KEY_DARK_MODE = "dark_mode_enabled"

        private const val KEY_ERDLABS_INTRO_SHOWN = "erdlabs_intro_shown"
        // Written by 0.8.1 and earlier: file "erdlabs", key "intro_shown". Read once, then removed.
        private const val LEGACY_INTRO_PREFS_NAME = "erdlabs"
        private const val LEGACY_KEY_INTRO_SHOWN = "intro_shown"
        private const val KEY_PRO_MODE = "pro_mode"
        private const val KEY_ASK_MODE_ON_STARTUP = "ask_mode_on_startup"
        private const val KEY_LOCK_MODE = "lock_mode"
        private const val KEY_ZOOM = "zoom_enabled"
        private const val KEY_HIDE_MENUS = "hide_menus_while_drawing"
        private const val KEY_PAPER = "paper_colour"
        private const val KEY_PATTERN = "paper_pattern"
        private const val KEY_BRUSH_SIZE = "brush_size_dp"
        private const val KEY_BRUSH_OPACITY = "brush_opacity"
        private const val KEY_STABILISATION = "stabilisation"
        private const val KEY_POINT_SNAPPING = "point_snapping_enabled"
        private const val KEY_SNAPPING = "snapping_enabled"
        private const val KEY_PRESSURE = "pressure_enabled"
        private const val KEY_PALM = "palm_rejection"
        private const val KEY_HIDDEN_TOOLS = "hidden_tools"
    }
}
