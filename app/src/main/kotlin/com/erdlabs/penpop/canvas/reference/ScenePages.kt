// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)

package com.erdlabs.penpop.canvas.reference

import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ten more colouring pages (issue #52), in the same style as [SceneTemplates]:
 * code-drawn on a 1000 x 1000 grid with the ink inside 60..940, shapes laid
 * over each other with an opaque underlay so every region is closed for the
 * bucket. Later shapes are drawn over earlier ones.
 */
internal object ScenePages {

    private fun rad(degrees: Float) = Math.toRadians(degrees.toDouble())

    fun train(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            box(220f, 320f, 290f, 450f, line) // chimney, behind the boiler
            box(200f, 300f, 310f, 335f, line, 10f)
            box(120f, 450f, 520f, 680f, line, 40f) // boiler
            box(520f, 360f, 740f, 680f, line) // cab
            box(570f, 410f, 690f, 520f, line) // cab window
            box(500f, 330f, 760f, 370f, line, 10f) // roof
            box(740f, 500f, 920f, 680f, line) // wagon
            segment(700f, 640f, 740f, 640f, line) // coupling
            box(780f, 540f, 880f, 620f, line) // wagon hatch
            for (x in listOf(200f, 330f, 460f)) {
                circle(x, 730f, 55f, line)
                dot(x, 730f, 10f)
            }
            circle(620f, 720f, 70f, line)
            dot(620f, 720f, 10f)
            for (x in listOf(790f, 880f)) {
                circle(x, 740f, 42f, line)
                dot(x, 740f, 8f)
            }
            circle(130f, 560f, 22f, line) // headlamp
            segment(60f, 800f, 940f, 800f, line) // rails
            circle(250f, 255f, 32f, line) // smoke
            circle(310f, 200f, 42f, line)
            circle(390f, 145f, 52f, line)
        }
    }

    fun balloon(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            segment(430f, 620f, 440f, 740f, line) // ropes, behind the basket
            segment(570f, 620f, 560f, 740f, line)
            segment(500f, 630f, 500f, 740f, line)
            box(430f, 740f, 570f, 840f, line, 10f) // basket
            segment(430f, 785f, 570f, 785f, line)
            circle(500f, 380f, 250f, line) // envelope
            drawPath(Path().apply { moveTo(500f, 130f); cubicTo(340f, 250f, 340f, 480f, 430f, 620f) }, line)
            drawPath(Path().apply { moveTo(500f, 130f); cubicTo(660f, 250f, 660f, 480f, 570f, 620f) }, line)
            circle(120f, 190f, 38f, line) // clouds, in the corners clear of the envelope
            circle(175f, 170f, 46f, line)
            circle(230f, 193f, 34f, line)
            circle(770f, 190f, 38f, line)
            circle(825f, 170f, 46f, line)
            circle(880f, 193f, 34f, line)
        }
    }

    fun rainbow(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            for (r in listOf(380f, 335f, 290f, 245f, 200f, 155f)) {
                drawArc(RectF(500f - r, 700f - r, 500f + r, 700f + r), 180f, 180f, false, line)
            }
            segment(120f, 700f, 880f, 700f, line)
            circle(150f, 700f, 55f, line) // a cloud at each foot
            circle(215f, 690f, 60f, line)
            circle(280f, 712f, 48f, line)
            circle(720f, 712f, 48f, line)
            circle(785f, 690f, 60f, line)
            circle(850f, 700f, 55f, line)
            circle(500f, 190f, 60f, line) // sun
            for (i in 0 until 12) {
                val c = cos(rad(i * 30f)).toFloat()
                val s = sin(rad(i * 30f)).toFloat()
                segment(500f + c * 78f, 190f + s * 78f, 500f + c * 105f, 190f + s * 105f, line)
            }
        }
    }

    fun ladybird(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            for (side in listOf(-1f, 1f)) {
                drawPath(Path().apply { moveTo(500f + side * 50f, 215f); quadTo(500f + side * 100f, 130f, 500f + side * 160f, 110f) }, line)
                circle(500f + side * 165f, 105f, 16f, line)
                segment(500f + side * 270f, 480f, 500f + side * 370f, 440f, line) // legs
                segment(500f + side * 285f, 590f, 500f + side * 390f, 600f, line)
                segment(500f + side * 260f, 720f, 500f + side * 360f, 790f, line)
            }
            oval(370f, 200f, 630f, 380f, line) // head
            circle(500f, 590f, 290f, line) // body
            segment(500f, 300f, 500f, 880f, line)
            dot(445f, 285f, 14f)
            dot(555f, 285f, 14f)
            circle(390f, 470f, 45f, line) // spots
            circle(610f, 470f, 45f, line)
            circle(360f, 640f, 50f, line)
            circle(640f, 640f, 50f, line)
            circle(430f, 790f, 38f, line)
            circle(570f, 790f, 38f, line)
        }
    }

    fun mushroomHouse(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            box(320f, 470f, 680f, 840f, line) // stem
            box(450f, 650f, 550f, 840f, line, 50f) // door
            dot(525f, 750f, 8f)
            circle(390f, 580f, 38f, line) // windows
            circle(610f, 580f, 38f, line)
            segment(390f, 542f, 390f, 618f, line)
            segment(610f, 542f, 610f, 618f, line)
            shape(
                Path().apply { moveTo(150f, 470f); cubicTo(150f, 170f, 850f, 170f, 850f, 470f); close() },
                line,
            ) // cap
            circle(500f, 330f, 45f, line) // spots
            circle(330f, 410f, 38f, line)
            circle(670f, 410f, 38f, line)
            circle(250f, 340f, 24f, line)
            circle(750f, 340f, 24f, line)
            segment(80f, 840f, 920f, 840f, line)
            circle(180f, 800f, 24f, line) // flowers
            segment(180f, 824f, 180f, 840f, line)
            circle(820f, 800f, 24f, line)
            segment(820f, 824f, 820f, 840f, line)
        }
    }

    fun bear(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            circle(260f, 230f, 90f, line) // ears, behind the head
            circle(260f, 230f, 45f, line)
            circle(740f, 230f, 90f, line)
            circle(740f, 230f, 45f, line)
            circle(500f, 470f, 300f, line) // head
            oval(380f, 500f, 620f, 680f, line) // muzzle
            oval(455f, 525f, 545f, 580f, line) // nose
            segment(500f, 580f, 500f, 615f, line)
            drawArc(RectF(440f, 580f, 500f, 650f), 20f, 140f, false, line)
            drawArc(RectF(500f, 580f, 560f, 650f), 20f, 140f, false, line)
            dot(400f, 420f, 24f) // eyes
            dot(600f, 420f, 24f)
            circle(320f, 540f, 36f, line) // cheeks
            circle(680f, 540f, 36f, line)
            shape(polygon(500f, 800f, 390f, 750f, 390f, 850f), line) // bow tie
            shape(polygon(500f, 800f, 610f, 750f, 610f, 850f), line)
            circle(500f, 800f, 28f, line)
        }
    }

    fun rabbit(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            oval(330f, 100f, 450f, 470f, line) // ears, behind the head
            oval(365f, 170f, 415f, 410f, line)
            oval(550f, 100f, 670f, 470f, line)
            oval(585f, 170f, 635f, 410f, line)
            circle(500f, 560f, 230f, line) // head
            dot(430f, 540f, 22f)
            dot(570f, 540f, 22f)
            shape(polygon(470f, 600f, 530f, 600f, 500f, 635f), line) // nose
            segment(500f, 635f, 500f, 662f, line)
            drawArc(RectF(450f, 640f, 500f, 690f), 10f, 150f, false, line)
            drawArc(RectF(500f, 640f, 550f, 690f), 20f, 150f, false, line)
            segment(330f, 620f, 410f, 630f, line) // whiskers
            segment(330f, 670f, 410f, 655f, line)
            segment(590f, 630f, 670f, 620f, line)
            segment(590f, 655f, 670f, 670f, line)
            segment(100f, 860f, 900f, 860f, line)
            for (x in listOf(180f, 260f, 740f, 820f)) { // flowers
                circle(x, 810f, 24f, line)
                segment(x, 834f, x, 860f, line)
            }
        }
    }

    fun aeroplane(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            shape(polygon(450f, 430f, 540f, 300f, 610f, 300f, 600f, 430f), line) // far wing
            shape(polygon(150f, 480f, 110f, 330f, 200f, 330f, 300f, 450f), line) // tail fin
            shape(polygon(190f, 540f, 110f, 620f, 240f, 620f), line) // tail wing
            oval(150f, 420f, 830f, 580f, line) // fuselage
            shape(polygon(420f, 520f, 330f, 730f, 470f, 730f, 600f, 520f), line) // near wing
            oval(380f, 690f, 480f, 760f, line) // engine
            for (x in listOf(300f, 370f, 440f, 510f, 580f)) circle(x, 480f, 24f, line)
            circle(730f, 478f, 30f, line) // cockpit
            circle(200f, 200f, 45f, line) // clouds
            circle(265f, 180f, 55f, line)
            circle(335f, 205f, 42f, line)
            circle(680f, 790f, 40f, line)
            circle(740f, 770f, 50f, line)
            circle(800f, 795f, 38f, line)
        }
    }

    fun tractor(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            box(780f, 330f, 820f, 440f, line) // exhaust
            circle(800f, 290f, 28f, line) // smoke
            circle(840f, 235f, 36f, line)
            box(480f, 430f, 860f, 620f, line, 20f) // hood
            box(250f, 280f, 480f, 520f, line) // cab
            box(285f, 320f, 445f, 440f, line) // cab window
            box(230f, 255f, 500f, 295f, line, 10f) // roof
            circle(300f, 620f, 170f, line) // rear wheel
            circle(300f, 620f, 100f, line)
            circle(300f, 620f, 35f, line)
            circle(720f, 705f, 95f, line) // front wheel
            circle(720f, 705f, 50f, line)
            circle(720f, 705f, 20f, line)
            segment(60f, 800f, 940f, 800f, line)
        }
    }

    fun pizza(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            circle(500f, 500f, 380f, line) // crust
            circle(500f, 500f, 320f, line)
            for (i in 0 until 8) {
                val edge = rad(i * 45f)
                segment(500f, 500f, 500f + cos(edge).toFloat() * 320f, 500f + sin(edge).toFloat() * 320f, line)
            }
            for (i in 0 until 8) {
                val mid = rad(i * 45f + 22.5f)
                circle(500f + cos(mid).toFloat() * 190f, 500f + sin(mid).toFloat() * 190f, 40f, line) // pepperoni
                val olive = rad(i * 45f + 22.5f + (if (i % 2 == 0) 8f else -8f))
                val ox = 500f + cos(olive).toFloat() * 270f
                val oy = 500f + sin(olive).toFloat() * 270f
                circle(ox, oy, 17f, line)
                dot(ox, oy, 6f)
            }
        }
    }

    fun fireEngine(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            segment(60f, 820f, 940f, 820f, line) // ground
            box(200f, 290f, 620f, 320f, line, 5f) // ladder base
            box(180f, 250f, 640f, 275f, line, 5f) // ladder top
            for (x in 230..590 step 45) {
                segment(x.toFloat(), 275f, x.toFloat(), 290f, line)
            }
            circle(750f, 270f, 25f, line) // beacon
            box(735f, 290f, 765f, 340f, line)
            box(160f, 340f, 860f, 680f, line, 25f) // main truck body
            box(680f, 370f, 830f, 500f, line, 10f) // front window
            box(500f, 370f, 640f, 500f, line, 10f) // side window
            box(200f, 400f, 440f, 620f, line, 8f) // equipment box
            circle(320f, 510f, 70f, line) // hose reel
            circle(320f, 510f, 25f, line)
            box(810f, 550f, 860f, 640f, line, 5f) // grille
            circle(835f, 530f, 20f, line) // headlight
            circle(300f, 720f, 90f, line) // rear wheel
            circle(300f, 720f, 50f, line)
            dot(300f, 720f, 15f)
            circle(720f, 720f, 90f, line) // front wheel
            circle(720f, 720f, 50f, line)
            dot(720f, 720f, 15f)
        }
    }

    fun excavator(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            segment(60f, 840f, 940f, 840f, line) // ground
            box(150f, 690f, 650f, 810f, line, 60f) // tracks
            for (x in listOf(220f, 330f, 440f, 550f)) {
                circle(x, 750f, 45f, line)
                dot(x, 750f, 12f)
            }
            box(180f, 650f, 600f, 690f, line, 10f) // chassis base
            box(180f, 460f, 360f, 650f, line, 20f) // engine
            box(360f, 380f, 560f, 650f, line, 15f) // cab
            box(410f, 410f, 530f, 530f, line, 10f) // window
            circle(460f, 355f, 20f, line) // beacon
            shape(polygon(540f, 620f, 720f, 320f, 670f, 300f, 510f, 600f), line) // main boom
            circle(695f, 310f, 25f, line) // joint
            shape(polygon(695f, 310f, 880f, 460f, 850f, 490f, 670f, 340f), line) // arm
            circle(865f, 475f, 20f, line) // joint
            shape(polygon(865f, 475f, 920f, 560f, 860f, 630f, 790f, 590f, 830f, 500f), line) // bucket
            for (y in listOf(570f, 600f, 630f)) {
                segment(860f, y, 880f, y, line) // teeth
            }
        }
    }

    fun stegosaurus(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            segment(60f, 820f, 940f, 820f, line) // ground
            // Back plates
            shape(polygon(300f, 450f, 320f, 340f, 360f, 370f, 340f, 430f), line)
            shape(polygon(380f, 410f, 420f, 260f, 470f, 300f, 440f, 400f), line)
            shape(polygon(480f, 400f, 530f, 240f, 590f, 280f, 560f, 410f), line)
            shape(polygon(600f, 420f, 650f, 280f, 700f, 330f, 670f, 450f), line)
            shape(polygon(710f, 480f, 750f, 380f, 780f, 420f, 760f, 520f), line)
            // Legs background
            box(260f, 640f, 330f, 790f, line, 15f)
            box(580f, 660f, 640f, 790f, line, 12f)
            // Body
            shape(polygon(250f, 580f, 320f, 440f, 500f, 400f, 680f, 460f, 750f, 600f, 680f, 690f, 300f, 690f), line)
            // Foreground legs
            box(320f, 640f, 400f, 820f, line, 20f)
            box(640f, 660f, 710f, 820f, line, 15f)
            // Tail & Spikes
            shape(polygon(270f, 630f, 150f, 680f, 180f, 720f, 300f, 680f), line)
            shape(polygon(160f, 670f, 100f, 630f, 140f, 690f), line)
            shape(polygon(140f, 700f, 80f, 720f, 140f, 730f), line)
            // Neck & Head
            shape(polygon(680f, 630f, 800f, 660f, 830f, 600f, 730f, 550f), line)
            circle(840f, 640f, 55f, line)
            circle(855f, 625f, 12f, line)
            dot(858f, 623f, 5f)
            drawPath(Path().apply { moveTo(860f, 660f); quadTo(850f, 675f, 835f, 665f) }, line)
            // Spots
            circle(420f, 520f, 25f, line)
            circle(510f, 560f, 30f, line)
            circle(600f, 510f, 20f, line)
        }
    }

    fun pirateShip(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            // Waves
            drawPath(Path().apply { moveTo(60f, 820f); quadTo(200f, 770f, 350f, 820f); quadTo(500f, 770f, 650f, 820f); quadTo(800f, 770f, 940f, 820f) }, line)
            drawPath(Path().apply { moveTo(60f, 860f); quadTo(220f, 820f, 380f, 860f); quadTo(540f, 820f, 700f, 860f); quadTo(820f, 820f, 940f, 860f) }, line)
            // Hull & Cabin
            shape(polygon(180f, 580f, 820f, 580f, 760f, 760f, 250f, 760f), line)
            box(180f, 480f, 320f, 580f, line, 10f)
            circle(250f, 530f, 25f, line)
            for (x in listOf(390f, 520f, 650f)) circle(x, 660f, 28f, line)
            // Fore mast & sail
            box(700f, 320f, 725f, 580f, line)
            box(640f, 360f, 780f, 500f, line, 20f)
            // Main mast & sail
            box(500f, 220f, 530f, 580f, line)
            box(370f, 270f, 660f, 460f, line, 30f)
            shape(polygon(530f, 220f, 630f, 250f, 530f, 280f), line) // flag
            circle(565f, 250f, 15f, line)
        }
    }

    fun unicorn(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            segment(60f, 840f, 940f, 840f, line) // ground
            // Back legs
            box(330f, 650f, 390f, 840f, line, 15f)
            box(390f, 660f, 440f, 820f, line, 12f)
            // Front legs
            box(560f, 650f, 620f, 840f, line, 15f)
            box(620f, 660f, 670f, 820f, line, 12f)
            for (x in listOf(330f, 390f, 560f, 620f)) segment(x, 800f, x + 50f, 800f, line)
            // Body
            circle(460f, 580f, 140f, line)
            // Neck & Head
            shape(polygon(540f, 560f, 660f, 380f, 720f, 420f, 580f, 630f), line)
            circle(700f, 360f, 80f, line)
            circle(770f, 380f, 45f, line) // muzzle
            dot(785f, 375f, 5f)
            drawPath(Path().apply { moveTo(790f, 395f); quadTo(775f, 410f, 760f, 400f) }, line)
            circle(710f, 340f, 14f, line)
            dot(713f, 338f, 6f)
            shape(polygon(650f, 290f, 630f, 200f, 680f, 270f), line) // ear
            // Horn
            shape(polygon(710f, 290f, 800f, 120f, 740f, 270f), line)
            segment(720f, 250f, 750f, 240f, line)
            segment(740f, 200f, 765f, 190f, line)
            // Mane & Tail
            circle(610f, 310f, 45f, line)
            circle(570f, 370f, 50f, line)
            circle(530f, 440f, 50f, line)
            circle(260f, 620f, 60f, line)
            circle(220f, 680f, 50f, line)
            // Magic stars
            circle(870f, 230f, 18f, line)
            circle(180f, 350f, 22f, line)
            circle(300f, 220f, 16f, line)
        }
    }

    fun dolphin(w: Int, h: Int): Bitmap = with(SceneTemplates) {
        page(w, h) { line ->
            // Ocean waves
            drawPath(Path().apply { moveTo(60f, 760f); quadTo(220f, 690f, 380f, 760f); quadTo(540f, 690f, 700f, 760f); quadTo(820f, 690f, 940f, 760f) }, line)
            drawPath(Path().apply { moveTo(60f, 840f); quadTo(260f, 790f, 460f, 840f); quadTo(660f, 790f, 860f, 840f); lineTo(940f, 840f) }, line)
            // Dorsal fin
            shape(polygon(500f, 270f, 460f, 170f, 420f, 290f), line)
            // Body
            shape(polygon(750f, 450f, 680f, 330f, 520f, 270f, 360f, 320f, 250f, 440f, 200f, 530f, 270f, 500f, 420f, 420f, 580f, 410f, 710f, 480f), line)
            circle(780f, 450f, 40f, line) // snout
            circle(710f, 385f, 14f, line) // eye
            dot(713f, 382f, 6f)
            drawPath(Path().apply { moveTo(760f, 460f); quadTo(780f, 470f, 800f, 460f) }, line)
            // Flipper
            shape(polygon(520f, 410f, 570f, 530f, 470f, 450f), line)
            // Tail flukes
            shape(polygon(200f, 530f, 120f, 520f, 160f, 620f, 200f, 550f, 240f, 620f, 220f, 520f), line)
            // Sun & rays
            circle(820f, 180f, 60f, line)
            for (i in 0 until 6) {
                val a = i * Math.PI / 3
                segment(820f + cos(a).toFloat() * 75f, 180f + sin(a).toFloat() * 75f, 820f + cos(a).toFloat() * 95f, 180f + sin(a).toFloat() * 95f, line)
            }
            // Splashes
            circle(320f, 640f, 15f, line)
            circle(280f, 610f, 12f, line)
            circle(660f, 660f, 14f, line)
        }
    }
}
