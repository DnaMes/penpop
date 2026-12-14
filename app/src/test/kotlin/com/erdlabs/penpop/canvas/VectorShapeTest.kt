// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class VectorShapeTest {

    private fun lineShape() = VectorShape().apply {
        shapeType = ShapeType.LINE
        width = 6f
        colour = Color.BLACK
        snappingEnabled = true
    }

    private fun rectShape() = VectorShape().apply {
        shapeType = ShapeType.RECTANGLE
        width = 6f
        colour = Color.BLACK
        snappingEnabled = true
    }

    private fun circleShape() = VectorShape().apply {
        shapeType = ShapeType.CIRCLE
        width = 6f
        colour = Color.BLACK
        snappingEnabled = true
    }

    @Test
    fun `vector shape starts empty and becomes active upon start and move`() {
        val s = lineShape()
        assertThat(s.isEmpty).isTrue()

        s.start(10f, 10f)
        assertThat(s.isEmpty).isFalse()

        s.moveTo(100f, 100f)
        assertThat(s.isEmpty).isFalse()

        s.reset()
        assertThat(s.isEmpty).isTrue()
    }

    @Test
    fun `line snaps to exact horizontal angle (0 degrees) when close`() {
        val s = lineShape()
        // Drag slightly off-horizontal (y went from 50 to 52 over 100px = ~1.1 degrees)
        s.start(10f, 50f)
        s.moveTo(110f, 52f)

        assertThat(s.snapInfo.isSnapped).isTrue()
        assertThat(s.snapInfo.isAngleSnap).isTrue()
        assertThat(s.snapInfo.guideStartY).isEqualTo(50f)
        assertThat(s.snapInfo.guideEndY).isEqualTo(50f) // Snapped to perfect horizontal
    }

    @Test
    fun `line snaps to exact vertical angle (90 degrees) when close`() {
        val s = lineShape()
        // Drag slightly off-vertical (x went from 50 to 53 over 100px)
        s.start(50f, 10f)
        s.moveTo(53f, 110f)

        assertThat(s.snapInfo.isSnapped).isTrue()
        assertThat(s.snapInfo.isAngleSnap).isTrue()
        assertThat(s.snapInfo.guideStartX).isEqualTo(50f)
        assertThat(s.snapInfo.guideEndX).isEqualTo(50f) // Snapped to perfect vertical
    }

    @Test
    fun `line snaps to 45 degree diagonal when close`() {
        val s = lineShape()
        // 45 degrees would be (100, 100) delta; test with (100, 104) which is ~46 degrees (within threshold)
        s.start(0f, 0f)
        s.moveTo(100f, 104f)

        assertThat(s.snapInfo.isSnapped).isTrue()
        assertThat(s.snapInfo.isAngleSnap).isTrue()
        assertThat(s.snapInfo.description).contains("Diagonale")
    }

    @Test
    fun `snapping disabled preserves exact free coordinates for lines`() {
        val s = lineShape()
        s.snappingEnabled = false
        s.start(10f, 50f)
        s.moveTo(110f, 55f)

        assertThat(s.snapInfo.isSnapped).isFalse()
    }

    @Test
    fun `rectangle snaps to 1 to 1 perfect square when dimensions are close`() {
        val s = rectShape()
        // Width = 100, Height = 95 -> aspect ratio difference is 5% (< 16% threshold)
        s.start(10f, 10f)
        s.moveTo(110f, 105f)

        assertThat(s.snapInfo.isSnapped).isTrue()
        assertThat(s.snapInfo.isAspectSnap).isTrue()
        assertThat(s.snapInfo.description).contains("Quadrat")

        val path = s.pathForDrying()
        assertThat(path.isEmpty).isFalse()
    }

    @Test
    fun `circle snaps to 1 to 1 perfect circle`() {
        val s = circleShape()
        // Width = 120, Height = 110
        s.start(20f, 20f)
        s.moveTo(140f, 130f)

        assertThat(s.snapInfo.isSnapped).isTrue()
        assertThat(s.snapInfo.isAspectSnap).isTrue()
        assertThat(s.snapInfo.description).contains("Kreis")
    }

    @Test
    fun `drawing vector shape marks pixels on canvas`() {
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = rectShape()
        s.start(20f, 20f)
        s.moveTo(100f, 100f)

        s.drawInto(canvas)

        // Pixels on the rectangle perimeter should be drawn
        val hasPixels = (20..100).any { x -> bitmap.getPixel(x, 20) != 0 }
        assertThat(hasPixels).isTrue()
    }

    @Test
    fun `bounds enclose shape properly`() {
        val s = circleShape()
        s.start(30f, 30f)
        s.moveTo(90f, 90f)

        val bounds = s.bounds()
        assertThat(bounds.left).isAtMost(30)
        assertThat(bounds.top).isAtMost(30)
        assertThat(bounds.right).isAtLeast(90)
        assertThat(bounds.bottom).isAtLeast(90)
    }

    private fun triangleShape(snapping: Boolean = true) = VectorShape().apply {
        shapeType = ShapeType.TRIANGLE
        width = 6f
        colour = Color.BLACK
        snappingEnabled = snapping
    }

    @Test
    fun `a triangle dragged down has its apex in the middle of the start edge and its base on the end edge`() {
        val s = triangleShape(snapping = false)
        s.start(100f, 100f)
        s.moveTo(200f, 250f)

        val shape = s.resolvedGeometry()!!
        assertThat(shape.type).isEqualTo(ShapeType.TRIANGLE)
        val b = android.graphics.RectF()
        s.pathForDrying().computeBounds(b, true)
        assertThat(b.left).isWithin(0.01f).of(100f)
        assertThat(b.right).isWithin(0.01f).of(200f)
        assertThat(b.top).isWithin(0.01f).of(100f)
        assertThat(b.bottom).isWithin(0.01f).of(250f)
    }

    @Test
    fun `the magnet makes a nearly equilateral triangle exactly equilateral`() {
        val s = triangleShape()
        s.start(100f, 100f)
        // Base 200, so the equilateral height is 173.2; 165 is within 12 %.
        s.moveTo(300f, 265f)

        assertThat(s.snapInfo.isSnapped).isTrue()
        val shape = s.resolvedGeometry()!!
        assertThat(shape.y1 - shape.y0).isWithin(0.05f).of(200f * 0.8660254f)
    }

    @Test
    fun `a clearly different triangle is left alone by the magnet, and by switching it off`() {
        val tall = triangleShape()
        tall.start(100f, 100f)
        tall.moveTo(200f, 400f)
        assertThat(tall.snapInfo.isSnapped).isFalse()
        assertThat(tall.resolvedGeometry()!!.y1).isEqualTo(400f)

        val off = triangleShape(snapping = false)
        off.start(100f, 100f)
        off.moveTo(300f, 265f)
        assertThat(off.snapInfo.isSnapped).isFalse()
        assertThat(off.resolvedGeometry()!!.y1).isEqualTo(265f)
    }

    // --- snapping to existing points (issue #47) ---

    private fun withTargets(type: ShapeType, enabled: Boolean = true, magnet: Boolean = true) = VectorShape().apply {
        shapeType = type
        width = 6f
        colour = Color.BLACK
        snappingEnabled = magnet
        pointSnapEnabled = enabled
        pointRadius = 22f
        pointTargets = floatArrayOf(100f, 100f, 300f, 200f)
    }

    @Test
    fun `a line that starts near a point starts exactly on it`() {
        val s = withTargets(ShapeType.LINE)
        s.start(110f, 94f)
        s.moveTo(250f, 400f)

        val g = s.resolvedGeometry()!!
        assertThat(g.x0).isEqualTo(100f)
        assertThat(g.y0).isEqualTo(100f)
    }

    @Test
    fun `a line that ends near a point ends exactly on it, and beats the angle magnet`() {
        val s = withTargets(ShapeType.LINE)
        s.start(50f, 200f)
        // Near (300, 200) and also within the horizontal magnet's reach: the point wins.
        s.moveTo(292f, 208f)

        val g = s.resolvedGeometry()!!
        assertThat(g.x1).isEqualTo(300f)
        assertThat(g.y1).isEqualTo(200f)
    }

    @Test
    fun `out of reach nothing is caught, and switched off nothing is caught`() {
        val far = withTargets(ShapeType.LINE)
        far.start(160f, 100f) // 60 px from (100, 100)
        far.moveTo(500f, 450f)
        assertThat(far.resolvedGeometry()!!.x0).isEqualTo(160f)

        val off = withTargets(ShapeType.LINE, enabled = false, magnet = false)
        off.start(110f, 94f)
        off.moveTo(292f, 208f)
        val g = off.resolvedGeometry()!!
        assertThat(g.x0).isEqualTo(110f)
        assertThat(g.x1).isEqualTo(292f)
    }

    @Test
    fun `a rectangle, a circle and a triangle catch on points the same way`() {
        for (type in listOf(ShapeType.RECTANGLE, ShapeType.CIRCLE, ShapeType.TRIANGLE)) {
            val s = withTargets(type)
            s.start(106f, 104f)
            s.moveTo(296f, 205f)
            val g = s.resolvedGeometry()!!
            assertThat(g.x0).isEqualTo(100f)
            assertThat(g.y0).isEqualTo(100f)
            assertThat(g.x1).isEqualTo(300f)
            assertThat(g.y1).isEqualTo(200f)
        }
    }

    @Test
    fun `the end can catch on the point the shape began on without the shape vanishing`() {
        val s = withTargets(ShapeType.LINE)
        s.start(105f, 102f)
        s.moveTo(103f, 101f)
        // Both ends are the same point: a zero-length line, not a crash.
        assertThat(s.resolvedGeometry()).isNull()
    }

    @Test
    fun `translate moves endpoints and bounds correctly`() {
        val s = circleShape()
        s.start(300f, 300f)
        s.moveTo(400f, 400f)
        val boundsBefore = Rect(s.bounds())
        s.translate(50f, -30f)
        val boundsAfter = s.bounds()
        assertThat(boundsAfter.left).isEqualTo(boundsBefore.left + 50)
        assertThat(boundsAfter.top).isEqualTo(boundsBefore.top - 30)

        val resolved = s.resolvedGeometry()!!
        assertThat(resolved.x0).isEqualTo(350f)
        assertThat(resolved.y0).isEqualTo(270f)
    }

    @Test
    fun `hitTest identifies interior and slop boundaries`() {
        val s = rectShape()
        s.start(100f, 100f)
        s.moveTo(200f, 200f)
        assertThat(s.hitTest(150f, 150f)).isTrue()
        assertThat(s.hitTest(300f, 300f)).isFalse()
        assertThat(s.hitTest(205f, 205f, slopPx = 10f)).isTrue()
    }

    @Test
    fun `resolvedGeometry reflects translation`() {
        val s = lineShape()
        s.snappingEnabled = false
        s.start(10f, 10f)
        s.moveTo(50f, 50f)
        s.translate(20f, 30f)
        val resolved = s.resolvedGeometry()
        assertThat(resolved).isNotNull()
        assertThat(resolved!!.x0).isEqualTo(30f)
        assertThat(resolved.y0).isEqualTo(40f)
        assertThat(resolved.x1).isEqualTo(70f)
        assertThat(resolved.y1).isEqualTo(80f)
    }

    @Test
    fun `confirm and discard buttons are positioned and hit-testable`() {
        val s = circleShape()
        s.start(100f, 100f)
        s.moveTo(200f, 200f)
        s.isPlacing = true

        val confirm = s.confirmButtonBounds()
        val discard = s.discardButtonBounds()
        assertThat(confirm.isEmpty).isFalse()
        assertThat(discard.isEmpty).isFalse()

        assertThat(s.hitTestConfirm(confirm.centerX(), confirm.centerY())).isTrue()
        assertThat(s.hitTestDiscard(discard.centerX(), discard.centerY())).isTrue()
        assertThat(s.hitTestConfirm(0f, 0f)).isFalse()
        assertThat(s.hitTestDiscard(0f, 0f)).isFalse()
    }

    @Test
    fun `drawInto renders placement controls when placing`() {
        val s = circleShape()
        s.start(100f, 100f)
        s.moveTo(200f, 200f)
        s.isPlacing = true

        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        s.drawInto(canvas)

        val confirm = s.confirmButtonBounds()
        val discard = s.discardButtonBounds()
        // Sample circle fill inside the button away from the white center icon
        val confirmPixel = bitmap.getPixel((confirm.centerX() - 12f).toInt(), (confirm.centerY() - 12f).toInt())
        assertThat(confirmPixel).isEqualTo(0xFF16A34A.toInt())

        val discardPixel = bitmap.getPixel((discard.centerX() - 12f).toInt(), discard.centerY().toInt())
        assertThat(discardPixel).isEqualTo(0xFFDC2626.toInt())
    }

    @Test
    fun `confirm and discard buttons clamped inside view bounds near canvas edges`() {
        val s = rectShape()
        s.viewWidth = 500f
        s.viewHeight = 500f
        s.start(400f, 400f)
        s.moveTo(490f, 490f)
        s.isPlacing = true

        val confirm = s.confirmButtonBounds()
        val discard = s.discardButtonBounds()

        assertThat(confirm.right).isAtMost(500f)
        assertThat(confirm.bottom).isAtMost(500f)
        assertThat(discard.right).isAtMost(500f)
        assertThat(discard.top).isAtLeast(0f)
    }

    @Test
    fun `translating shape off-screen to the left produces valid non-inverted bounds`() {
        val s = lineShape()
        s.start(100f, 100f)
        s.moveTo(200f, 200f)
        s.translate(-1000f, 0f)

        val b = s.bounds()
        assertThat(b.left).isAtMost(b.right)
        assertThat(b.top).isAtMost(b.bottom)
    }

    @Test
    fun `translating shape clears caught snap targets`() {
        val s = withTargets(ShapeType.LINE)
        s.start(104f, 104f)
        s.moveTo(300f, 300f)
        s.translate(50f, 50f)
        // startTarget and endTarget should be reset upon translate, and shape retains shifted position
        val resolved = s.resolvedGeometry()!!
        assertThat(resolved.x0).isEqualTo(150f)
        assertThat(resolved.y0).isEqualTo(150f)
    }
}
