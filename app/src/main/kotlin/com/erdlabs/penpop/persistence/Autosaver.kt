// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.util.Log
import com.erdlabs.penpop.document.Drawing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Automatically and periodically persists the drawing to local storage to prevent data loss.
 *
 * Saves are performed in two complementary ways:
 * 1. Debounced save: Shortly after mutations cease ([debounceMs] of inactivity).
 * 2. Periodic background save: Periodically every [periodicIntervalMs] while modified state exists,
 *    ensuring continuous drawing sessions or long pauses don't leave unsaved work in memory.
 * 3. Immediate flush: Via [flushNow] on lifecycle events such as `onPause` or navigation.
 *
 * All three routes funnel through [write], which holds [writeLock] for the
 * duration of the save. DrawingStore writes a drawing as several files and
 * renames them into place one by one, with no locking of its own, so two saves
 * running together against the same id can interleave — committing a manifest
 * from one snapshot beside layer bitmaps from another. Serialising here keeps
 * every file a save commits from the same snapshot.
 */
class Autosaver(
    private val store: DrawingStore,
    private val scope: CoroutineScope,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val periodicIntervalMs: Long = DEFAULT_PERIODIC_INTERVAL_MS,
) {

    private var pending: Job? = null
    private var periodicJob: Job? = null

    /** Serialises saves; see the class comment. */
    private val writeLock = Mutex()

    @Volatile
    private var latestDrawing: Drawing? = null
    @Volatile
    private var latestId: String? = null
    @Volatile
    private var isDirty: Boolean = false

    /** Raised by [discardAndRun]; a write made for an older value is dropped. */
    @Volatile
    private var epoch = 0

    /**
     * Bumped by every change. A write only marks the drawing clean when no change
     * came in after it was queued; otherwise an older save finishing late would
     * stop the periodic tick while a newer change still waits to be written.
     */
    @Volatile
    private var revision = 0L

    private val _saveFailed = MutableStateFlow(false)

    /**
     * True while the most recent autosave attempt failed. The drawing stays dirty,
     * so the periodic tick retries; the next successful save clears it.
     */
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    /**
     * Ensures the periodic auto-save ticker is running while there are dirty changes.
     */
    private fun ensurePeriodicActive() {
        if (periodicJob?.isActive != true) {
            periodicJob = scope.launch {
                while (isActive && isDirty) {
                    delay(periodicIntervalMs)
                    if (isDirty) {
                        // The epoch first: a discard that lands after this read makes
                        // the write stale, instead of being matched by a later read.
                        val queuedAt = epoch
                        val queuedRev = revision
                        val drawing = latestDrawing
                        val id = latestId
                        if (drawing != null && id != null) {
                            write(drawing, id, queuedAt, queuedRev)
                        }
                    }
                }
            }
        }
    }

    /**
     * Notes that [drawing] changed. Marks state as dirty and schedules a debounced write.
     */
    fun schedule(drawing: Drawing, id: String) {
        latestDrawing = drawing
        latestId = id
        isDirty = true
        revision++
        ensurePeriodicActive()
        pending?.cancel()
        val queuedAt = epoch
        val queuedRev = revision
        pending = scope.launch {
            delay(debounceMs)
            write(drawing, id, queuedAt, queuedRev)
        }
    }

    /**
     * Writes immediately, cancelling any pending debounced write.
     *
     * For `onPause`: Android may kill the process straight afterwards with no
     * further callback, so waiting out the debounce would lose the drawing.
     */
    fun flushNow(drawing: Drawing, id: String) {
        latestDrawing = drawing
        latestId = id
        isDirty = true
        revision++
        ensurePeriodicActive() // a failed flush is then retried by the periodic tick
        pending?.cancel()
        val queuedAt = epoch
        val queuedRev = revision
        // Not cancellable, waiting for the lock included: onPause and onStop each
        // flush, and onDestroy then calls stop(). A flush queued behind the one
        // that is still writing holds the newest strokes and must not be dropped.
        // ATOMIC: even a stop() that lands before the job has first run still lets
        // it start, and it then enters the non-cancellable block.
        pending = scope.launch(start = CoroutineStart.ATOMIC) {
            withContext(NonCancellable) { write(drawing, id, queuedAt, queuedRev) }
        }
    }

    /**
     * Drops everything that has not been written yet and runs [action] while no
     * save is running.
     */
    suspend fun <T> discardAndRun(action: suspend () -> T): T {
        // Bumped first: a flush that is already queued behind the lock cannot be
        // cancelled (it is NonCancellable on purpose), so it recognises itself as
        // stale by its epoch and writes nothing.
        epoch++
        pending?.cancel()
        latestDrawing = null
        latestId = null
        isDirty = false
        _saveFailed.value = false
        return writeLock.withLock { action() }
    }

    /** Stops background periodic autosave timers and pending jobs. */
    fun stop() {
        pending?.cancel()
        periodicJob?.cancel()
    }

    private suspend fun write(drawing: Drawing, id: String, queuedAt: Int, queuedRev: Long) = writeLock.withLock {
        if (queuedAt != epoch) return@withLock // discarded while it waited
        try {
            // Not cancellable: leaving the app flushes and then destroys the
            // activity within milliseconds, and stop() would otherwise cut the
            // last write off half-way. A save stages temp files and renames them
            // at the end, so letting it finish cannot leave a mixed state.
            withContext(NonCancellable) { store.save(drawing, id) }
            if (queuedRev == revision) isDirty = false
            _saveFailed.value = false
        } catch (e: Exception) {
            // Losing an autosave must not take the app down mid-drawing. The
            // drawing stays dirty, so the periodic tick retries, and the failure
            // is exposed through saveFailed for the UI. Logged, not swallowed.
            _saveFailed.value = true
            Log.w(TAG, "autosave of '$id' failed", e)
        }
    }

    companion object {
        const val TAG = "Autosaver"
        const val DEFAULT_DEBOUNCE_MS = 1000L
        const val DEFAULT_PERIODIC_INTERVAL_MS = 15_000L
    }
}
