// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CanvasTransformTest {

    private val tolerance = 0.001f

    @Test
    fun `identity transform maps a point to itself`() {
        val t = CanvasTransform.IDENTITY
        val (x, y) = t.screenToDocument(100f, 200f)
        assertThat(x).isWithin(tolerance).of(100f)
        assertThat(y).isWithin(tolerance).of(200f)
    }

    @Test
    fun `pure translation subtracts the offset`() {
        val t = CanvasTransform(scale = 1f, offsetX = 50f, offsetY = 30f)
        val (x, y) = t.screenToDocument(100f, 200f)
        assertThat(x).isWithin(tolerance).of(50f)
        assertThat(y).isWithin(tolerance).of(170f)
    }

    @Test
    fun `pure scale divides by the factor`() {
        val t = CanvasTransform(scale = 2f, offsetX = 0f, offsetY = 0f)
        val (x, y) = t.screenToDocument(100f, 200f)
        assertThat(x).isWithin(tolerance).of(50f)
        assertThat(y).isWithin(tolerance).of(100f)
    }

    @Test
    fun `scale and translation compose in the right order`() {
        // Document point is first scaled, then translated, on the way to screen.
        val t = CanvasTransform(scale = 2f, offsetX = 50f, offsetY = 30f)
        val (x, y) = t.screenToDocument(250f, 230f)
        assertThat(x).isWithin(tolerance).of(100f)
        assertThat(y).isWithin(tolerance).of(100f)
    }

    @Test
    fun `round trip through both directions is stable`() {
        // This is the property Fossify violates — their sample and their draw
        // use different spaces, so a round trip does not return the input.
        val t = CanvasTransform(scale = 1.75f, offsetX = -120f, offsetY = 64f)
        val (dx, dy) = t.screenToDocument(933f, 412f)
        val (sx, sy) = t.documentToScreen(dx, dy)
        assertThat(sx).isWithin(0.01f).of(933f)
        assertThat(sy).isWithin(0.01f).of(412f)
    }

    @Test
    fun `screenToDocumentPixel floors to an integer pixel index`() {
        val t = CanvasTransform(scale = 1f, offsetX = 0f, offsetY = 0f)
        val p = t.screenToDocumentPixel(10.9f, 20.1f, docWidth = 100, docHeight = 100)
        assertThat(p).isEqualTo(10 to 20)
    }

    @Test
    fun `screenToDocumentPixel returns null outside the document`() {
        val t = CanvasTransform.IDENTITY
        assertThat(t.screenToDocumentPixel(-1f, 5f, 100, 100)).isNull()
        assertThat(t.screenToDocumentPixel(5f, -1f, 100, 100)).isNull()
        assertThat(t.screenToDocumentPixel(100f, 5f, 100, 100)).isNull()
        assertThat(t.screenToDocumentPixel(5f, 100f, 100, 100)).isNull()
    }

    @Test
    fun `zoomed and panned tap resolves to the correct document pixel`() {
        // The concrete regression: at 3x zoom panned by (600, 400), a tap at
        // screen (900, 700) must land on document pixel (100, 100).
        val t = CanvasTransform(scale = 3f, offsetX = 600f, offsetY = 400f)
        val p = t.screenToDocumentPixel(900f, 700f, docWidth = 1600, docHeight = 2560)
        assertThat(p).isEqualTo(100 to 100)
    }

    @Test
    fun `rejects a non positive scale`() {
        runCatching { CanvasTransform(scale = 0f, offsetX = 0f, offsetY = 0f) }
            .also { assertThat(it.isFailure).isTrue() }
        runCatching { CanvasTransform(scale = -1f, offsetX = 0f, offsetY = 0f) }
            .also { assertThat(it.isFailure).isTrue() }
    }
}
