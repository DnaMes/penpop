// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.Drawing
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Debounced autosave.
 *
 * A single stroke produces many mutations, and a full-canvas save is expensive,
 * so writing on every one would make drawing stutter. These tests pin the
 * collapsing behaviour with virtual time rather than real delays.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AutosaverTest {

    @get:Rule val temp = TemporaryFolder()

    private val id = "current"

    /** Counts saves so the debouncing is observable. */
    private class CountingStore(
        root: java.io.File,
        io: kotlinx.coroutines.CoroutineDispatcher,
    ) : DrawingStore(root, io) {
        var saves = 0
            private set
        override suspend fun save(drawing: Drawing, id: String) {
            saves++
            super.save(drawing, id)
        }
    }

    @Test
    fun `a save that has started still finishes when the autosaver is stopped`() = runTest {
        // Leaving the app flushes and then destroys the activity within
        // milliseconds; stop() must not cut the last write in half-way.
        val dispatcher = StandardTestDispatcher(testScheduler)
        val gate = CompletableDeferred<Unit>()
        var finished = false
        val store = object : DrawingStore(temp.root, dispatcher) {
            override suspend fun save(drawing: Drawing, id: String) {
                gate.await()
                finished = true
            }
        }
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)

        saver.flushNow(Drawing.createKidMode(8, 8), id)
        scope.testScheduler.runCurrent() // the save has started and waits on the gate
        saver.stop()
        gate.complete(Unit)
        scope.testScheduler.advanceUntilIdle()

        assertThat(finished).isTrue()
    }

    @Test
    fun `a flush that is still waiting for the running save is not cut off by stop`() = runTest {
        // onPause starts a save, onStop queues a second flush behind it, and
        // onDestroy calls stop(): the queued one holds the newest strokes.
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firstGate = CompletableDeferred<Unit>()
        var saves = 0
        val store = object : DrawingStore(temp.root, dispatcher) {
            override suspend fun save(drawing: Drawing, id: String) {
                saves++
                if (saves == 1) firstGate.await()
            }
        }
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.flushNow(drawing, id)
        scope.testScheduler.runCurrent() // the first save runs and holds the lock
        saver.flushNow(drawing, id)
        scope.testScheduler.runCurrent() // the second one waits for the lock
        saver.stop()
        firstGate.complete(Unit)
        scope.testScheduler.advanceUntilIdle()

        assertThat(saves).isEqualTo(2)
    }

    @Test
    fun `a flush is still written when stop comes before it has run`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)

        saver.flushNow(Drawing.createKidMode(8, 8), id)
        saver.stop() // nothing has been dispatched yet
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.saves).isEqualTo(1)
    }

    @Test
    fun `rapid changes collapse into a single write`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)
        val drawing = Drawing.createKidMode(8, 8)

        repeat(20) {
            saver.schedule(drawing, id)
            scope.testScheduler.advanceTimeBy(10)
        }
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.saves).isEqualTo(1)
    }

    @Test
    fun `a change is written once the debounce elapses`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)

        saver.schedule(Drawing.createKidMode(8, 8), id)
        assertThat(store.saves).isEqualTo(0)   // not yet

        scope.testScheduler.advanceUntilIdle()
        assertThat(store.saves).isEqualTo(1)
        assertThat(store.exists(id)).isTrue()
    }

    @Test
    fun `separate edits far apart produce separate writes`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.schedule(drawing, id)
        scope.testScheduler.advanceUntilIdle()
        saver.schedule(drawing, id)
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.saves).isEqualTo(2)
    }

    @Test
    fun `flushNow writes immediately without waiting for the debounce`() = runTest {
        // onPause has no time to wait: Android may kill the process right after.
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 60_000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.schedule(drawing, id)
        saver.flushNow(drawing, id)
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.exists(id)).isTrue()
        // The pending debounced write must not also fire afterwards.
        assertThat(store.saves).isEqualTo(1)
    }

    @Test
    fun `continuous changes without pausing trigger periodic autosave`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        // debounce of 2s, but periodic interval of 5s
        val saver = Autosaver(store, scope, debounceMs = 2000, periodicIntervalMs = 5000)
        val drawing = Drawing.createKidMode(8, 8)

        // Continuously edit every 500ms for 12 seconds, resetting the 2s debounce every time
        repeat(24) {
            saver.schedule(drawing, id)
            scope.testScheduler.advanceTimeBy(500)
        }

        // Over 12 seconds with 5s periodic interval, periodic saves should have fired at least twice (at 5s and 10s)
        assertThat(store.saves).isAtLeast(2)

        // Once editing stops, debounce finishes the final write if dirty
        scope.testScheduler.advanceUntilIdle()
        assertThat(store.exists(id)).isTrue()
    }

    @Test
    fun `a flush that was already waiting does not bring a deleted drawing back`() = runTest {
        // "Reset everything" deletes every stored drawing. A save that is running
        // or queued at that moment must not write its files back afterwards.
        val dispatcher = StandardTestDispatcher(testScheduler)
        val gate = CompletableDeferred<Unit>()
        var saves = 0
        val store = object : DrawingStore(temp.root, dispatcher) {
            override suspend fun save(drawing: Drawing, id: String) {
                saves++
                if (saves == 1) gate.await()
                super.save(drawing, id)
            }
        }
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.flushNow(drawing, id)
        scope.testScheduler.runCurrent() // the first save holds the lock and waits on the gate
        saver.flushNow(drawing, id)
        scope.testScheduler.runCurrent() // the second flush is queued behind it
        scope.launch { saver.discardAndRun { store.deleteAll() } }
        scope.testScheduler.runCurrent()
        gate.complete(Unit)
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.exists(id)).isFalse()
    }

    @Test
    fun `drawing after a reset is saved again`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = CountingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.discardAndRun { store.deleteAll() }
        saver.schedule(drawing, "next")
        scope.testScheduler.advanceTimeBy(1500)
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.exists("next")).isTrue()
    }

    /**
     * Notices a save starting while another is still running.
     *
     * [DrawingStore.save] writes a manifest and one bitmap per layer, renaming
     * each into place separately and taking no lock of its own. Two saves
     * overlapping on the same id can therefore commit a manifest belonging to
     * one snapshot next to layer bitmaps from another, which loads as a
     * corrupt drawing rather than an old one.
     */
    private class OverlapDetectingStore(
        root: java.io.File,
        io: kotlinx.coroutines.CoroutineDispatcher,
    ) : DrawingStore(root, io) {
        private var inFlight = 0
        var sawOverlap = false
            private set
        var saves = 0
            private set

        override suspend fun save(drawing: Drawing, id: String) {
            saves++
            inFlight++
            if (inFlight > 1) sawOverlap = true
            try {
                // A real save is several file writes with suspension points
                // between them. Suspending here lets any other save that is
                // already due start running in the gap, which is exactly the
                // interleaving that corrupts the directory.
                kotlinx.coroutines.delay(50)
                if (inFlight > 1) sawOverlap = true
                super.save(drawing, id)
                if (inFlight > 1) sawOverlap = true
            } finally {
                inFlight--
            }
        }
    }

    @Test
    fun `a periodic save never overlaps a debounced one`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = OverlapDetectingStore(temp.root, dispatcher)
        val scope = TestScope(dispatcher)
        // A save takes 50ms of virtual time (see OverlapDetectingStore), and
        // the periodic tick is shorter than that, so the next writer becomes
        // due while the previous one is still mid-save.
        val saver = Autosaver(store, scope, debounceMs = 10, periodicIntervalMs = 20)
        val drawing = Drawing.createKidMode(8, 8)

        // Keep marking dirty so the periodic ticker keeps firing, and let the
        // debounced writer come due repeatedly in the same window.
        repeat(20) {
            saver.schedule(drawing, id)
            scope.testScheduler.advanceTimeBy(15)
        }
        scope.testScheduler.advanceUntilIdle()

        assertThat(store.saves).isAtLeast(2)
        assertThat(store.sawOverlap).isFalse()
        assertThat(store.exists(id)).isTrue()
    }

    @Test
    fun `a change made while an older save runs is still written by the periodic tick`() = runTest {
        // Without the revision check, the first save finishing would mark the
        // drawing clean and the periodic tick would stop, leaving the change
        // waiting for a debounce that is an hour away here.
        val dispatcher = StandardTestDispatcher(testScheduler)
        val gate = CompletableDeferred<Unit>()
        var saves = 0
        val store = object : DrawingStore(temp.root, dispatcher) {
            override suspend fun save(drawing: Drawing, id: String) {
                saves++
                if (saves == 1) gate.await()
                super.save(drawing, id)
            }
        }
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 3_600_000, periodicIntervalMs = 1_000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.schedule(drawing, id)
        scope.testScheduler.advanceTimeBy(1_000)
        scope.testScheduler.runCurrent() // periodic tick starts save 1, which waits on the gate
        assertThat(saves).isEqualTo(1)

        saver.schedule(drawing, id) // a change lands while save 1 is running
        gate.complete(Unit)
        scope.testScheduler.runCurrent() // save 1 finishes

        scope.testScheduler.advanceTimeBy(1_000)
        scope.testScheduler.runCurrent() // the next tick writes the change
        assertThat(saves).isEqualTo(2)

        saver.stop()
    }

    @Test
    fun `a failed autosave is reported, keeps retrying, and the next good save clears it`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var attempts = 0
        val store = object : DrawingStore(temp.root, dispatcher) {
            override suspend fun save(drawing: Drawing, id: String) {
                attempts++
                if (attempts == 1) throw java.io.IOException("storage full")
                super.save(drawing, id)
            }
        }
        val scope = TestScope(dispatcher)
        val saver = Autosaver(store, scope, debounceMs = 1000, periodicIntervalMs = 5_000)
        val drawing = Drawing.createKidMode(8, 8)

        saver.schedule(drawing, id)
        scope.testScheduler.advanceTimeBy(1_000)
        scope.testScheduler.runCurrent()
        assertThat(attempts).isEqualTo(1)
        assertThat(saver.saveFailed.value).isTrue()
        assertThat(store.exists(id)).isFalse()

        // Still dirty, so the periodic tick tries again and this one succeeds.
        scope.testScheduler.advanceTimeBy(5_000)
        scope.testScheduler.runCurrent()
        assertThat(attempts).isEqualTo(2)
        assertThat(saver.saveFailed.value).isFalse()
        assertThat(store.exists(id)).isTrue()

        saver.stop()
    }
}
