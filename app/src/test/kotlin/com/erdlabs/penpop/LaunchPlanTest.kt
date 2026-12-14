// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class LaunchPlanTest {

    @Test
    fun `first start plays the erdlabs intro and then the PenPop logo`() {
        assertThat(LaunchPlan.of(introShown = false, animationsOn = true))
            .isEqualTo(LaunchPlan(erdlabs = true, penpop = true))
    }

    @Test
    fun `every later start plays only the PenPop logo`() {
        assertThat(LaunchPlan.of(introShown = true, animationsOn = true))
            .isEqualTo(LaunchPlan(erdlabs = false, penpop = true))
    }

    @Test
    fun `with system animations off nothing plays`() {
        assertThat(LaunchPlan.of(introShown = false, animationsOn = false).skipAll).isTrue()
        assertThat(LaunchPlan.of(introShown = true, animationsOn = false).skipAll).isTrue()
    }

    @Test
    fun `timings match the launch brief`() {
        val e = LaunchPlan.ERDLABS
        val p = LaunchPlan.PENPOP
        assertThat(listOf(e.fadeInMs, e.holdMs, e.fadeOutMs)).containsExactly(800L, 1_400L, 800L).inOrder()
        assertThat(listOf(p.fadeInMs, p.holdMs, p.fadeOutMs)).containsExactly(400L, 600L, 400L).inOrder()
    }

    /** erdlabs 3 s, product 1.4 s, 4.4 s is the ceiling. */
    @Test
    fun `the brand timeline budget holds with erdlabs 3 s, product 1400 ms, ceiling 4400 ms`() {
        assertThat(LaunchPlan.ERDLABS.totalMs).isEqualTo(3_000L)
        assertThat(LaunchPlan.PENPOP.totalMs).isEqualTo(1_400L)
        assertThat(LaunchPlan.ERDLABS.totalMs + LaunchPlan.PENPOP.totalMs).isAtMost(4_400L)
    }

    /**
     * The version belongs in Settings > About and nowhere else: not on the
     * drawing screen, not on the splash. Only the About dialog may read it.
     */
    @Test
    fun `only the about dialog reads the version`() {
        val main = File("src/main/kotlin")
        assertThat(main.isDirectory).isTrue()
        val readers = main.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { Regex("""BuildConfig\.VERSION_NAME|R\.string\.about_version""").containsMatchIn(it.readText()) }
            .map { it.name }
            .toList()
        assertThat(readers).containsExactly("AboutDialog.kt")
    }
}
