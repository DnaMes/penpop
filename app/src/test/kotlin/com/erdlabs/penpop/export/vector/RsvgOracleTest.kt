// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.export.vector

import com.google.common.truth.Truth.assertThat
import com.erdlabs.penpop.document.StrokeEntry
import com.erdlabs.penpop.document.StrokeEntryKind
import com.erdlabs.penpop.tools.BrushType
import org.junit.Assume.assumeTrue
import org.junit.Test

class RsvgOracleTest {
    @Test fun `compare identical pixels`() {
        val metrics = compare(IntArray(4) { 0xffff0000.toInt() }, IntArray(4) { 0xffff0000.toInt() })
        assertThat(metrics.iou).isEqualTo(1.0)
        assertThat(metrics.meanAlphaDelta).isEqualTo(0.0)
        assertThat(metrics.maxRgbDelta).isEqualTo(0)
    }

    @Test fun `compare disjoint blobs`() {
        val a = IntArray(4).also { it[0] = 0xffff0000.toInt() }
        val b = IntArray(4).also { it[3] = 0xffff0000.toInt() }
        assertThat(compare(a, b).iou).isEqualTo(0.0)
    }

    @Test fun `rsvg renders opaque red rectangle in place`() {
        RsvgOracle.requireAvailable()
        val pixels = RsvgOracle.render("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"10\" height=\"10\"><rect x=\"2\" y=\"3\" width=\"4\" height=\"2\" fill=\"#ff0000\"/></svg>", 10, 10)
        assertThat(pixels[3 * 10 + 2]).isEqualTo(0xffff0000.toInt())
        assertThat(pixels[0]).isEqualTo(0)
    }

    @Test fun `half transparent fill has expected alpha`() {
        RsvgOracle.requireAvailable()
        val pixels = RsvgOracle.render("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"2\" height=\"2\"><rect width=\"2\" height=\"2\" fill=\"#ff0000\" fill-opacity=\"0.5\"/></svg>", 2, 2)
        assertThat(pixels[0] ushr 24).isWithin(2).of(128)
    }

    @Test fun `stroke fixture is accepted by xmllint`() {
        val entry = StrokeEntry(StrokeEntryKind.STROKE, BrushType.PEN.name, 0xff000000.toInt(), 8f, 1f, floatArrayOf(10f, 10f, 0.5f, 30f, 20f, 0.5f))
        val svg = strokeSvg(40, 40, CapsuleOutline.pathData(StrokeSegments.of(entry), false), entry.colour, 1f)
        val file = kotlin.io.path.createTempFile("penpop-", ".svg").toFile()
        try {
            file.writeText(svg)
            val process = runCatching { ProcessBuilder("xmllint", "--noout", file.absolutePath).start() }.getOrNull()
            assumeTrue("xmllint missing: XML check SKIPPED", process != null)
            assertThat(process!!.waitFor()).isEqualTo(0)
        } finally {
            file.delete()
        }
    }
}
