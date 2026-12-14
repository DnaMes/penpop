// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export

import android.graphics.Matrix
import android.graphics.Path
import com.erdlabs.penpop.canvas.StrokeDrier
import com.erdlabs.penpop.canvas.StrokeRecording
import com.erdlabs.penpop.canvas.StrokeRecolour
import com.erdlabs.penpop.canvas.StrokePoint
import com.erdlabs.penpop.canvas.WetStroke
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.tools.BrushType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LineExportTest {
    private val w = 220
    private val h = 160
    private val black = 0xFF000000.toInt()

    private fun strokeDrawing(): Drawing {
        val drawing = Drawing.createKidMode(w, h)
        val wet = WetStroke().apply {
            stabilizationLevel = 0f; width = 8f; colour = black; brushType = BrushType.PEN
        }
        wet.start(20f, 80f, 0.6f)
        wet.moveTo(100f, 80f, 0.6f)
        wet.finish(200f, 80f, 0.6f)
        val entry = StrokeRecording.freehand(
            wet.pointsSnapshot(), Matrix(), black, 8f, 1f, BrushType.PEN, true,
        )
        StrokeDrier().dryPath(
            Path(wet.pathForDrying()), drawing.layerOf(LayerRole.LINE), Matrix(), black, 8f,
            History(100, 256L * 1024 * 1024), BrushType.PEN, 1f,
            wet.buildRenderSegments(), drawing.strokeLog, entry,
        )
        return drawing
    }

    @Test fun `real drawn stroke is vector`() {
        assertThat(LineExport.decide(strokeDrawing())).isEqualTo(LineMode.VECTOR)
    }

    @Test fun `empty complete log on blank layer is vector`() {
        assertThat(LineExport.decide(Drawing.createKidMode(w, h))).isEqualTo(LineMode.VECTOR)
    }

    @Test fun `incomplete log is legacy without replay`() {
        val drawing = Drawing.createKidMode(w, h)
        drawing.strokeLog = StrokeLog(listOf(dummyEntry()), complete = false)
        assertThat(LineExport.decide(drawing) { _, _, _ -> error("replay called") })
            .isEqualTo(LineMode.PICTURE_LEGACY)
    }

    @Test fun `recolour log is picture without replay`() {
        val drawing = Drawing.createKidMode(w, h)
        drawing.strokeLog = StrokeLog(listOf(dummyEntry(StrokeEntryKind.RECOLOUR)))
        assertThat(LineExport.decide(drawing) { _, _, _ -> error("replay called") })
            .isEqualTo(LineMode.PICTURE_RECOLOURED)
    }

    @Test fun `changed entry colour makes line unverified`() {
        val drawing = strokeDrawing()
        val entry = drawing.strokeLog.entries.single()
        drawing.strokeLog.replace(entry, entry.withColour(0xFFFF0000.toInt()))
        assertThat(LineExport.decide(drawing)).isEqualTo(LineMode.PICTURE_UNVERIFIED)
    }

    @Test fun `out of memory during replay is unverified`() {
        assertThat(LineExport.decide(Drawing.createKidMode(w, h)) { _, _, _ -> throw OutOfMemoryError() })
            .isEqualTo(LineMode.PICTURE_UNVERIFIED)
    }

    private fun dummyEntry(kind: StrokeEntryKind = StrokeEntryKind.STROKE) =
        com.erdlabs.penpop.document.StrokeEntry(kind, kind.name, black, 8f, 1f,
            floatArrayOf(10f, 10f, StrokePoint.DEFAULT_PRESSURE))
}
