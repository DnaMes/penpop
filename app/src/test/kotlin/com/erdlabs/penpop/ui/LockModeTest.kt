// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.ui

import android.app.ActivityManager.LOCK_TASK_MODE_LOCKED
import android.app.ActivityManager.LOCK_TASK_MODE_NONE
import android.app.ActivityManager.LOCK_TASK_MODE_PINNED
import com.erdlabs.penpop.ui.LockMode.Action
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LockModeTest {

    @Test
    fun `wanted and not pinned pins`() {
        assertThat(LockMode.decide(wanted = true, mode = LOCK_TASK_MODE_NONE)).isEqualTo(Action.PIN)
    }

    @Test
    fun `wanted and already pinned does nothing`() {
        assertThat(LockMode.decide(wanted = true, mode = LOCK_TASK_MODE_PINNED)).isEqualTo(Action.NONE)
    }

    @Test
    fun `not wanted but pinned unpins, which is how a crashed pin is un-stranded`() {
        assertThat(LockMode.decide(wanted = false, mode = LOCK_TASK_MODE_PINNED)).isEqualTo(Action.UNPIN)
    }

    @Test
    fun `a device owner's kiosk lock is never ours to release or repeat`() {
        assertThat(LockMode.decide(wanted = false, mode = LOCK_TASK_MODE_LOCKED)).isEqualTo(Action.NONE)
        assertThat(LockMode.decide(wanted = true, mode = LOCK_TASK_MODE_LOCKED)).isEqualTo(Action.NONE)
    }

    @Test
    fun `not wanted and not pinned does nothing`() {
        assertThat(LockMode.decide(wanted = false, mode = LOCK_TASK_MODE_NONE)).isEqualTo(Action.NONE)
    }
}
