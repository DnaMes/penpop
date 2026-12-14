// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.content.Context

/**
 * Remembers which drawing is open.
 *
 * This has to survive the process being killed. Autosave writes to whichever id
 * is current, so if that id lived only in memory, a restart could reset it to a
 * default and then write the drawing on screen over a *different* saved
 * drawing. Losing one drawing is bad; silently overwriting another with it is
 * worse.
 */
class CurrentDrawing(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * The open drawing's id, creating one on first ever launch.
     *
     * Reading and writing go through the same key, so the id chosen here is the
     * one autosave will use.
     */
    fun get(): String {
        prefs.getString(KEY_ID, null)?.let { return it }
        val fresh = DrawingStore.newId()
        set(fresh)
        return fresh
    }

    fun set(id: String) {
        // Committed synchronously: onPause may be the last code that runs
        // before the process dies, and an apply() could still be in flight.
        prefs.edit().putString(KEY_ID, id).commit()
    }

    private companion object {
        const val PREFS = "penpop.current"
        const val KEY_ID = "drawingId"
    }
}
