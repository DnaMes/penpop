// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The open drawing's id must outlive the process.
 *
 * Autosave writes to whichever id is current. If a restart silently reset that
 * to a default, the drawing on screen would be written over a different saved
 * drawing — destroying work that was never even open.
 */
@RunWith(RobolectricTestRunner::class)
class CurrentDrawingTest {

    private fun fresh() = CurrentDrawing(ApplicationProvider.getApplicationContext())

    @Test
    fun `an id is created on first launch`() {
        assertThat(fresh().get()).isNotEmpty()
    }

    @Test
    fun `the same id is returned on a later call`() {
        val first = fresh().get()
        assertThat(fresh().get()).isEqualTo(first)
    }

    @Test
    fun `the id survives a new instance, standing in for a process restart`() {
        val chosen = DrawingStore.newId()
        fresh().set(chosen)
        // A new instance reads the same SharedPreferences the next launch would.
        assertThat(fresh().get()).isEqualTo(chosen)
    }

    @Test
    fun `switching drawings changes what autosave will write to`() {
        val c = fresh()
        val a = DrawingStore.newId()
        val b = DrawingStore.newId()
        c.set(a)
        assertThat(c.get()).isEqualTo(a)
        c.set(b)
        assertThat(c.get()).isEqualTo(b)
        assertThat(fresh().get()).isEqualTo(b)
    }
}
