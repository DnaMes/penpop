// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)

package com.erdlabs.penpop.canvas.reference

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Colouring pages with many small enclosed regions, drawn in code like the
 * first six in [ReferenceTemplates] (issue #26). Code-drawn means there is no
 * third-party artwork and nothing to record in `shared/LICENSES.md`.
 *
 * Every page is designed on a 1000 x 1000 grid and scaled, and keeps its ink
 * inside 60..940 on that grid: `ReferenceTemplatesTest` fails a page that
 * touches the edge.
 */
internal object SceneTemplates {

    private const val GRID = 1000f
    private const val LINE_WIDTH = 12f
    private const val INK = 0xFF334155.toInt()
    private const val SOFT = 0x1A475569

    internal fun page(w: Int, h: Int, draw: Canvas.(line: Paint) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(w / GRID, h / GRID)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            style = Paint.Style.STROKE
            strokeWidth = LINE_WIDTH
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.draw(line)
        return bitmap
    }

    /**
     * Opaque underlay drawn before every shape: the tint is translucent, so
     * without it an outline behind a shape shows through and cuts the bucket's
     * region in two.
     */
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SOFT
        style = Paint.Style.FILL
    }

    internal fun Canvas.shape(path: Path, line: Paint) {
        drawPath(path, white)
        drawPath(path, soft)
        drawPath(path, line)
    }

    internal fun Canvas.circle(cx: Float, cy: Float, r: Float, line: Paint) {
        drawCircle(cx, cy, r, white)
        drawCircle(cx, cy, r, soft)
        drawCircle(cx, cy, r, line)
    }

    internal fun Canvas.box(l: Float, t: Float, r: Float, b: Float, line: Paint, round: Float = 0f) {
        drawRoundRect(RectF(l, t, r, b), round, round, white)
        drawRoundRect(RectF(l, t, r, b), round, round, soft)
        drawRoundRect(RectF(l, t, r, b), round, round, line)
    }

    internal fun Canvas.oval(l: Float, t: Float, r: Float, b: Float, line: Paint) {
        drawOval(RectF(l, t, r, b), white)
        drawOval(RectF(l, t, r, b), soft)
        drawOval(RectF(l, t, r, b), line)
    }

    internal fun polygon(vararg xy: Float): Path = Path().apply {
        moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
        close()
    }

    internal fun Canvas.dot(cx: Float, cy: Float, r: Float) {
        drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK })
    }

    internal fun Canvas.segment(x1: Float, y1: Float, x2: Float, y2: Float, line: Paint) =
        drawLine(x1, y1, x2, y2, line)

    fun houseGarden(w: Int, h: Int): Bitmap = page(w, h) { line ->
        box(560f, 280f, 620f, 400f, line) // chimney, behind the roof
        box(250f, 450f, 650f, 800f, line)
        shape(polygon(200f, 450f, 450f, 250f, 700f, 450f), line)
        box(400f, 620f, 500f, 800f, line) // door
        dot(475f, 715f, 8f)
        box(290f, 520f, 370f, 600f, line)
        box(530f, 520f, 610f, 600f, line)
        segment(330f, 520f, 330f, 600f, line)
        segment(570f, 520f, 570f, 600f, line)
        box(770f, 650f, 810f, 800f, line) // trunk
        circle(790f, 580f, 95f, line) // crown
        circle(800f, 190f, 60f, line) // sun
        for (i in 0 until 8) {
            val a = i * Math.PI / 4
            val c = Math.cos(a).toFloat()
            val s = Math.sin(a).toFloat()
            segment(800f + c * 80f, 190f + s * 80f, 800f + c * 105f, 190f + s * 105f, line)
        }
        circle(170f, 180f, 45f, line) // cloud
        circle(230f, 160f, 55f, line)
        circle(295f, 185f, 42f, line)
        segment(100f, 800f, 900f, 800f, line)
        circle(150f, 860f, 22f, line) // flowers
        circle(250f, 870f, 22f, line)
        circle(650f, 870f, 22f, line)
    }

    fun fish(w: Int, h: Int): Bitmap = page(w, h) { line ->
        shape(polygon(690f, 500f, 860f, 370f, 860f, 630f), line) // tail
        shape(polygon(380f, 360f, 470f, 250f, 570f, 360f), line) // top fin
        shape(polygon(430f, 640f, 500f, 740f, 570f, 640f), line) // bottom fin
        oval(200f, 340f, 720f, 660f, line)
        circle(310f, 460f, 28f, line)
        dot(316f, 460f, 9f)
        drawArc(RectF(215f, 480f, 305f, 560f), 20f, 90f, false, line) // mouth
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val cx = 430f + col * 85f + if (row == 1) 40f else 0f
                drawArc(RectF(cx - 45f, 400f + row * 60f, cx + 45f, 490f + row * 60f), 90f, 180f, false, line)
            }
        }
        circle(170f, 260f, 34f, line) // bubbles
        circle(240f, 170f, 24f, line)
        circle(130f, 340f, 18f, line)
        val weed = Path().apply {
            moveTo(780f, 900f)
            quadTo(740f, 820f, 780f, 760f)
            quadTo(820f, 700f, 780f, 640f)
        }
        drawPath(weed, line)
        val weed2 = Path().apply {
            moveTo(860f, 900f)
            quadTo(900f, 830f, 860f, 770f)
        }
        drawPath(weed2, line)
        segment(100f, 900f, 900f, 900f, line)
    }

    fun car(w: Int, h: Int): Bitmap = page(w, h) { line ->
        shape(polygon(290f, 500f, 380f, 350f, 620f, 350f, 720f, 500f), line) // cabin
        shape(polygon(335f, 490f, 400f, 385f, 480f, 385f, 480f, 490f), line) // windows
        shape(polygon(520f, 385f, 600f, 385f, 665f, 490f, 520f, 490f), line)
        box(140f, 500f, 860f, 690f, line, 50f) // body
        circle(840f, 580f, 22f, line) // headlight
        box(150f, 560f, 180f, 600f, line, 10f) // tail light
        circle(320f, 700f, 90f, line)
        circle(320f, 700f, 38f, line)
        circle(680f, 700f, 90f, line)
        circle(680f, 700f, 38f, line)
        segment(60f, 800f, 940f, 800f, line)
        circle(150f, 250f, 40f, line) // cloud
        circle(210f, 235f, 48f, line)
        circle(270f, 255f, 36f, line)
        circle(800f, 220f, 55f, line) // sun
    }

    fun owl(w: Int, h: Int): Bitmap = page(w, h) { line ->
        shape(polygon(310f, 340f, 330f, 200f, 430f, 300f), line) // ears
        shape(polygon(690f, 340f, 670f, 200f, 570f, 300f), line)
        oval(290f, 280f, 710f, 800f, line) // body
        oval(380f, 590f, 620f, 770f, line) // belly
        oval(215f, 470f, 335f, 720f, line) // wings
        oval(665f, 470f, 785f, 720f, line)
        circle(410f, 450f, 88f, line) // eyes
        circle(590f, 450f, 88f, line)
        circle(410f, 450f, 36f, line)
        circle(590f, 450f, 36f, line)
        shape(polygon(465f, 520f, 535f, 520f, 500f, 590f), line) // beak
        segment(450f, 670f, 450f, 710f, line) // feathers
        segment(550f, 670f, 550f, 710f, line)
        segment(500f, 650f, 500f, 700f, line)
        box(160f, 830f, 840f, 880f, line, 24f) // branch
        segment(430f, 800f, 430f, 830f, line)
        segment(570f, 800f, 570f, 830f, line)
    }

    fun sailboat(w: Int, h: Int): Bitmap = page(w, h) { line ->
        shape(polygon(500f, 240f, 500f, 620f, 760f, 620f), line) // main sail
        shape(polygon(470f, 300f, 470f, 620f, 250f, 620f), line) // jib
        shape(polygon(500f, 160f, 500f, 230f, 600f, 195f), line) // flag
        segment(500f, 160f, 500f, 700f, line)
        shape(polygon(200f, 660f, 800f, 660f, 700f, 790f, 300f, 790f), line) // hull
        circle(400f, 725f, 24f, line) // portholes
        circle(500f, 725f, 24f, line)
        circle(600f, 725f, 24f, line)
        for (row in 0 until 2) {
            val y = 850f + row * 55f
            val wave = Path().apply {
                moveTo(100f, y)
                for (i in 0 until 4) {
                    quadTo(150f + i * 200f, y - 40f, 200f + i * 200f, y)
                    quadTo(250f + i * 200f, y + 40f, 300f + i * 200f, y)
                }
            }
            drawPath(wave, line)
        }
        circle(820f, 190f, 55f, line) // sun
        circle(170f, 220f, 40f, line) // cloud
        circle(225f, 205f, 48f, line)
        circle(285f, 225f, 36f, line)
    }

    fun robot(w: Int, h: Int): Bitmap = page(w, h) { line ->
        segment(500f, 200f, 500f, 130f, line)
        circle(500f, 105f, 32f, line)
        box(320f, 200f, 680f, 420f, line, 40f) // head
        circle(410f, 300f, 42f, line)
        circle(590f, 300f, 42f, line)
        dot(410f, 300f, 14f)
        dot(590f, 300f, 14f)
        box(420f, 365f, 580f, 395f, line, 10f) // mouth
        box(280f, 450f, 720f, 780f, line, 30f) // body
        box(380f, 520f, 620f, 690f, line, 20f) // panel
        circle(430f, 580f, 22f, line)
        circle(500f, 580f, 22f, line)
        circle(570f, 580f, 22f, line)
        box(420f, 630f, 580f, 660f, line, 10f)
        box(160f, 470f, 260f, 700f, line, 30f) // arms
        box(740f, 470f, 840f, 700f, line, 30f)
        box(340f, 780f, 440f, 880f, line, 20f) // legs
        box(560f, 780f, 660f, 880f, line, 20f)
    }

    fun iceCream(w: Int, h: Int): Bitmap = page(w, h) { line ->
        val cone = polygon(330f, 500f, 670f, 500f, 500f, 890f)
        shape(cone, line)
        save()
        clipPath(cone) // the waffle pattern stays inside the cone
        for (i in -3..3) {
            segment(500f + i * 70f - 200f, 480f, 500f + i * 70f + 200f, 900f, line)
            segment(500f + i * 70f + 200f, 480f, 500f + i * 70f - 200f, 900f, line)
        }
        restore()
        drawPath(cone, line)
        circle(500f, 470f, 170f, line) // lower scoop
        circle(500f, 290f, 125f, line) // upper scoop
        circle(500f, 140f, 36f, line) // cherry
        segment(500f, 104f, 560f, 70f, line)
        circle(430f, 470f, 14f, line) // sprinkles
        circle(540f, 520f, 14f, line)
        circle(575f, 440f, 14f, line)
        circle(465f, 290f, 12f, line)
        circle(540f, 320f, 12f, line)
    }

    fun snail(w: Int, h: Int): Bitmap = page(w, h) { line ->
        val body = Path().apply {
            moveTo(120f, 800f)
            lineTo(800f, 800f)
            quadTo(880f, 800f, 880f, 720f)
            lineTo(870f, 590f)
            quadTo(830f, 550f, 800f, 590f)
            quadTo(790f, 700f, 700f, 700f)
            lineTo(200f, 700f)
            quadTo(120f, 700f, 120f, 800f)
            close()
        }
        shape(body, line)
        segment(840f, 585f, 820f, 470f, line) // eye stalks
        segment(870f, 595f, 905f, 480f, line)
        circle(820f, 450f, 24f, line)
        circle(905f, 460f, 24f, line)
        dot(820f, 450f, 8f)
        dot(905f, 460f, 8f)
        drawArc(RectF(810f, 640f, 860f, 690f), 20f, 120f, false, line) // smile
        circle(400f, 480f, 240f, line) // shell
        circle(400f, 480f, 165f, line)
        circle(400f, 480f, 95f, line)
        circle(400f, 480f, 35f, line)
        segment(100f, 850f, 900f, 850f, line)
    }

}
