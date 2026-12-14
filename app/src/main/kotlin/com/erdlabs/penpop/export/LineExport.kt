// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import com.erdlabs.penpop.canvas.LogTrust
import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import java.util.concurrent.CancellationException

enum class LineMode {
    VECTOR,
    PICTURE_LEGACY,
    PICTURE_RECOLOURED,
    PICTURE_UNVERIFIED,
}

object LineExport {
    fun decide(
        drawing: Drawing,
        replay: (StrokeLog, Int, Int) -> IntArray = StrokeRecording::replayToPixels,
    ): LineMode = decide(
        log = drawing.strokeLog,
        width = drawing.width,
        height = drawing.height,
        actual = { drawing.readPixels(drawing.layerOf(LayerRole.LINE)) },
        replay = replay,
    )

    /**
     * The same decision from a [log] and the layer's pixels, for a caller that
     * holds a snapshot of them (the sharp-zoom render copies both under the
     * document gate and then decides off the main thread). [actual] is only
     * read once the cheap checks have passed.
     */
    fun decide(
        log: StrokeLog,
        width: Int,
        height: Int,
        actual: () -> IntArray,
        replay: (StrokeLog, Int, Int) -> IntArray = StrokeRecording::replayToPixels,
    ): LineMode {
        if (!log.complete) return LineMode.PICTURE_LEGACY
        if (log.entries.any { it.kind == StrokeEntryKind.RECOLOUR }) return LineMode.PICTURE_RECOLOURED

        val replayed = try {
            replay(log, width, height)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            return LineMode.PICTURE_UNVERIFIED
        }
        return if (LogTrust.explains(replayed, actual())) LineMode.VECTOR else LineMode.PICTURE_UNVERIFIED
    }
}
