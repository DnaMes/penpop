// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.content.Context
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erdlabs.penpop.MainActivity
import com.erdlabs.penpop.canvas.DrawingView
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * What the app does to a stored drawing while it is still loading it, and when
 * it cannot read it at all (#79).
 *
 * Both are the same worst case: the child's picture is replaced by a blank
 * page. The unit tests never construct a DrawingView, so only a device sees
 * the activity lifecycle and the view meet.
 */
@RunWith(AndroidJUnit4::class)
class LoadSafetyOnDeviceTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    // Never the app's own drawings folder: these tests overwrite and damage what
    // they seed, and a device that also holds real pictures must lose none of
    // them. The activity is pointed here through MainActivity.storeFactory.
    private val root = File(context.cacheDir, "load-safety-test")
    private lateinit var currentBefore: String
    private val blue = 0xFF1E88E5.toInt()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        root.deleteRecursively()
        root.mkdirs()
        // The pointer to the open drawing lives in the app's preferences, so it
        // is put back afterwards.
        currentBefore = CurrentDrawing(context).get()
        MainActivity.storeFactory = { DrawingStore(root) }
    }

    @After
    fun tearDown() {
        scenario?.close()
        MainActivity.storeFactory = { DrawingStore(it) }
        CurrentDrawing(context).set(currentBefore)
        root.deleteRecursively()
    }

    private fun seed(id: String) {
        val d = Drawing.createKidMode(40, 24)
        d.writePixels(d.layerOf(LayerRole.PAINT), IntArray(40 * 24) { blue })
        runBlocking { DrawingStore(root).save(d, id) }
        CurrentDrawing(context).set(id)
    }

    private fun bytes(id: String) = File(root, "$id/PAINT.png").readBytes()

    private fun until(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return true
            SystemClock.sleep(50)
        }
        return condition()
    }

    private fun hasDrawingView(): Boolean {
        var found = false
        scenario!!.onActivity { found = containsDrawingView(it.window.decorView) }
        return found
    }

    private fun containsDrawingView(v: View): Boolean =
        v is DrawingView || (v is ViewGroup && (0 until v.childCount).any { containsDrawingView(v.getChildAt(it)) })

    @Test
    fun pausingBeforeTheLoadFinishesLeavesTheStoredDrawingAlone() {
        seed("held")
        val before = bytes("held")
        // The load is held shut, so the view stays on its blank placeholder for
        // as long as the test wants: no race, the window is open on purpose.
        val gate = CompletableDeferred<Unit>()
        MainActivity.storeFactory = {
            object : DrawingStore(root) {
                override suspend fun load(id: String): Drawing? {
                    gate.await()
                    return super.load(id)
                }
            }
        }

        scenario = ActivityScenario.launch(MainActivity::class.java)
        assertThat(until(10_000) { hasDrawingView() }).isTrue()
        scenario!!.moveToState(Lifecycle.State.STARTED) // onPause
        scenario!!.moveToState(Lifecycle.State.CREATED) // onStop
        // A flush is asynchronous and leaves nothing to wait on, so give a wrong
        // one time to land before looking: the old code wrote within milliseconds.
        SystemClock.sleep(1500)

        assertThat(bytes("held")).isEqualTo(before)
        gate.complete(Unit)
    }

    @Test
    fun anUnreadableDrawingIsLeftAloneAndANewPageIsStarted() {
        seed("damaged")
        // A truncated layer: the manifest still reads, the image does not.
        File(root, "damaged/PAINT.png").writeBytes(bytes("damaged").copyOf(20))
        val before = bytes("damaged")

        scenario = ActivityScenario.launch(MainActivity::class.java)
        val moved = until(10_000) { CurrentDrawing(context).get() != "damaged" }
        assertThat(moved).isTrue()

        val fresh = CurrentDrawing(context).get()
        scenario!!.moveToState(Lifecycle.State.STARTED) // onPause saves the new page
        assertThat(until(10_000) { DrawingStore(root).exists(fresh) })
            .isTrue()
        assertThat(bytes("damaged")).isEqualTo(before)
    }
}
