// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas.reference

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.annotation.StringRes
import com.erdlabs.penpop.R

/**
 * [title] and [description] are resource ids rather than text, the same
 * reasoning as [com.erdlabs.penpop.tools.BrushType]: this is a plain data
 * object built at class-init, where there is no Context to resolve a string
 * with, so the resolving happens at the point of display instead.
 *
 * [id] stays a plain string and is not derived from the display name: it is
 * what render dispatch and (were it ever persisted) equality would use, and
 * it must not move when a translation changes.
 */
data class ReferenceTemplate(
    val id: String,
    @StringRes val title: Int,
    @StringRes val description: Int,
    val render: (width: Int, height: Int) -> Bitmap,
)

object ReferenceTemplates {

    val ALL: List<ReferenceTemplate> = listOf(
        ReferenceTemplate(
            id = "cat",
            title = R.string.reference_template_cat,
            description = R.string.reference_template_cat_description,
            render = { w, h -> renderCat(w, h) },
        ),
        ReferenceTemplate(
            id = "rocket",
            title = R.string.reference_template_rocket,
            description = R.string.reference_template_rocket_description,
            render = { w, h -> renderRocket(w, h) },
        ),
        ReferenceTemplate(
            id = "butterfly",
            title = R.string.reference_template_butterfly,
            description = R.string.reference_template_butterfly_description,
            render = { w, h -> renderButterfly(w, h) },
        ),
        ReferenceTemplate(
            id = "dino",
            title = R.string.reference_template_dino,
            description = R.string.reference_template_dino_description,
            render = { w, h -> renderDino(w, h) },
        ),
        ReferenceTemplate(
            id = "castle",
            title = R.string.reference_template_castle,
            description = R.string.reference_template_castle_description,
            render = { w, h -> renderCastle(w, h) },
        ),
        ReferenceTemplate(
            id = "flower",
            title = R.string.reference_template_flower,
            description = R.string.reference_template_flower_description,
            render = { w, h -> renderFlower(w, h) },
        ),
        ReferenceTemplate(
            id = "house",
            title = R.string.reference_template_house,
            description = R.string.reference_template_house_description,
            render = { w, h -> SceneTemplates.houseGarden(w, h) },
        ),
        ReferenceTemplate(
            id = "fish",
            title = R.string.reference_template_fish,
            description = R.string.reference_template_fish_description,
            render = { w, h -> SceneTemplates.fish(w, h) },
        ),
        ReferenceTemplate(
            id = "car",
            title = R.string.reference_template_car,
            description = R.string.reference_template_car_description,
            render = { w, h -> SceneTemplates.car(w, h) },
        ),
        ReferenceTemplate(
            id = "owl",
            title = R.string.reference_template_owl,
            description = R.string.reference_template_owl_description,
            render = { w, h -> SceneTemplates.owl(w, h) },
        ),
        ReferenceTemplate(
            id = "sailboat",
            title = R.string.reference_template_sailboat,
            description = R.string.reference_template_sailboat_description,
            render = { w, h -> SceneTemplates.sailboat(w, h) },
        ),
        ReferenceTemplate(
            id = "robot",
            title = R.string.reference_template_robot,
            description = R.string.reference_template_robot_description,
            render = { w, h -> SceneTemplates.robot(w, h) },
        ),
        ReferenceTemplate(
            id = "icecream",
            title = R.string.reference_template_icecream,
            description = R.string.reference_template_icecream_description,
            render = { w, h -> SceneTemplates.iceCream(w, h) },
        ),
        ReferenceTemplate(
            id = "snail",
            title = R.string.reference_template_snail,
            description = R.string.reference_template_snail_description,
            render = { w, h -> SceneTemplates.snail(w, h) },
        ),
        ReferenceTemplate(
            id = "train",
            title = R.string.reference_template_train,
            description = R.string.reference_template_train_description,
            render = { w, h -> ScenePages.train(w, h) },
        ),
        ReferenceTemplate(
            id = "balloon",
            title = R.string.reference_template_balloon,
            description = R.string.reference_template_balloon_description,
            render = { w, h -> ScenePages.balloon(w, h) },
        ),
        ReferenceTemplate(
            id = "rainbow",
            title = R.string.reference_template_rainbow,
            description = R.string.reference_template_rainbow_description,
            render = { w, h -> ScenePages.rainbow(w, h) },
        ),
        ReferenceTemplate(
            id = "ladybird",
            title = R.string.reference_template_ladybird,
            description = R.string.reference_template_ladybird_description,
            render = { w, h -> ScenePages.ladybird(w, h) },
        ),
        ReferenceTemplate(
            id = "mushroom",
            title = R.string.reference_template_mushroom,
            description = R.string.reference_template_mushroom_description,
            render = { w, h -> ScenePages.mushroomHouse(w, h) },
        ),
        ReferenceTemplate(
            id = "bear",
            title = R.string.reference_template_bear,
            description = R.string.reference_template_bear_description,
            render = { w, h -> ScenePages.bear(w, h) },
        ),
        ReferenceTemplate(
            id = "rabbit",
            title = R.string.reference_template_rabbit,
            description = R.string.reference_template_rabbit_description,
            render = { w, h -> ScenePages.rabbit(w, h) },
        ),
        ReferenceTemplate(
            id = "aeroplane",
            title = R.string.reference_template_aeroplane,
            description = R.string.reference_template_aeroplane_description,
            render = { w, h -> ScenePages.aeroplane(w, h) },
        ),
        ReferenceTemplate(
            id = "tractor",
            title = R.string.reference_template_tractor,
            description = R.string.reference_template_tractor_description,
            render = { w, h -> ScenePages.tractor(w, h) },
        ),
        ReferenceTemplate(
            id = "pizza",
            title = R.string.reference_template_pizza,
            description = R.string.reference_template_pizza_description,
            render = { w, h -> ScenePages.pizza(w, h) },
        ),
        ReferenceTemplate(
            id = "fire_truck",
            title = R.string.reference_template_fire_truck,
            description = R.string.reference_template_fire_truck_description,
            render = { w, h -> ScenePages.fireEngine(w, h) },
        ),
        ReferenceTemplate(
            id = "excavator",
            title = R.string.reference_template_excavator,
            description = R.string.reference_template_excavator_description,
            render = { w, h -> ScenePages.excavator(w, h) },
        ),
        ReferenceTemplate(
            id = "stegosaurus",
            title = R.string.reference_template_stegosaurus,
            description = R.string.reference_template_stegosaurus_description,
            render = { w, h -> ScenePages.stegosaurus(w, h) },
        ),
        ReferenceTemplate(
            id = "pirate_ship",
            title = R.string.reference_template_pirate_ship,
            description = R.string.reference_template_pirate_ship_description,
            render = { w, h -> ScenePages.pirateShip(w, h) },
        ),
        ReferenceTemplate(
            id = "unicorn",
            title = R.string.reference_template_unicorn,
            description = R.string.reference_template_unicorn_description,
            render = { w, h -> ScenePages.unicorn(w, h) },
        ),
        ReferenceTemplate(
            id = "dolphin",
            title = R.string.reference_template_dolphin,
            description = R.string.reference_template_dolphin_description,
            render = { w, h -> ScenePages.dolphin(w, h) },
        ),
    )

    private fun linePaint(strokeWidth: Float, color: Int = Color.BLACK): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

    private fun fillPaint(color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

    private fun renderCat(w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = minOf(w, h) * 0.012f
        val line = linePaint(stroke, 0xFF334155.toInt())
        val softFill = fillPaint(0x1A475569.toInt())

        val cx = w / 2f
        val cy = h / 2f + h * 0.05f
        val headR = minOf(w, h) * 0.22f

        // Ears
        val earLeft = Path().apply {
            moveTo(cx - headR * 0.8f, cy - headR * 0.5f)
            lineTo(cx - headR * 0.9f, cy - headR * 1.3f)
            lineTo(cx - headR * 0.2f, cy - headR * 0.9f)
            close()
        }
        val earRight = Path().apply {
            moveTo(cx + headR * 0.8f, cy - headR * 0.5f)
            lineTo(cx + headR * 0.9f, cy - headR * 1.3f)
            lineTo(cx + headR * 0.2f, cy - headR * 0.9f)
            close()
        }
        canvas.drawPath(earLeft, softFill)
        canvas.drawPath(earLeft, line)
        canvas.drawPath(earRight, softFill)
        canvas.drawPath(earRight, line)

        // Head
        canvas.drawCircle(cx, cy, headR, softFill)
        canvas.drawCircle(cx, cy, headR, line)

        // Eyes
        val eyeR = headR * 0.12f
        canvas.drawCircle(cx - headR * 0.35f, cy - headR * 0.1f, eyeR, fillPaint(0xFF334155.toInt()))
        canvas.drawCircle(cx + headR * 0.35f, cy - headR * 0.1f, eyeR, fillPaint(0xFF334155.toInt()))

        // Nose (Triangle)
        val nose = Path().apply {
            moveTo(cx, cy + headR * 0.12f)
            lineTo(cx - headR * 0.1f, cy + headR * 0.02f)
            lineTo(cx + headR * 0.1f, cy + headR * 0.02f)
            close()
        }
        canvas.drawPath(nose, fillPaint(0xFFE11D48.toInt()))

        // Mouth
        val mouth = Path().apply {
            moveTo(cx, cy + headR * 0.12f)
            lineTo(cx, cy + headR * 0.22f)
            moveTo(cx - headR * 0.18f, cy + headR * 0.25f)
            quadTo(cx - headR * 0.09f, cy + headR * 0.35f, cx, cy + headR * 0.22f)
            quadTo(cx + headR * 0.09f, cy + headR * 0.35f, cx + headR * 0.18f, cy + headR * 0.25f)
        }
        canvas.drawPath(mouth, line)

        // Whiskers
        val whiskers = Path().apply {
            // Left
            moveTo(cx - headR * 0.4f, cy + headR * 0.15f)
            lineTo(cx - headR * 1.2f, cy + headR * 0.05f)
            moveTo(cx - headR * 0.4f, cy + headR * 0.25f)
            lineTo(cx - headR * 1.2f, cy + headR * 0.3f)

            // Right
            moveTo(cx + headR * 0.4f, cy + headR * 0.15f)
            lineTo(cx + headR * 1.2f, cy + headR * 0.05f)
            moveTo(cx + headR * 0.4f, cy + headR * 0.25f)
            lineTo(cx + headR * 1.2f, cy + headR * 0.3f)
        }
        canvas.drawPath(whiskers, line)

        return bitmap
    }

    private fun renderRocket(w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = minOf(w, h) * 0.012f
        val line = linePaint(stroke, 0xFF1E293B.toInt())
        val softFill = fillPaint(0x180284C7.toInt())

        val cx = w / 2f
        val cy = h / 2f

        val rw = minOf(w, h) * 0.25f
        val rh = minOf(w, h) * 0.55f

        // Flames
        val flame = Path().apply {
            moveTo(cx - rw * 0.35f, cy + rh * 0.45f)
            lineTo(cx - rw * 0.2f, cy + rh * 0.75f)
            lineTo(cx, cy + rh * 0.55f)
            lineTo(cx + rw * 0.2f, cy + rh * 0.75f)
            lineTo(cx + rw * 0.35f, cy + rh * 0.45f)
            close()
        }
        canvas.drawPath(flame, fillPaint(0x33F97316.toInt()))
        canvas.drawPath(flame, linePaint(stroke, 0xFFEA580C.toInt()))

        // Fins (Wings)
        val leftFin = Path().apply {
            moveTo(cx - rw * 0.4f, cy + rh * 0.2f)
            lineTo(cx - rw * 0.9f, cy + rh * 0.45f)
            lineTo(cx - rw * 0.4f, cy + rh * 0.45f)
            close()
        }
        val rightFin = Path().apply {
            moveTo(cx + rw * 0.4f, cy + rh * 0.2f)
            lineTo(cx + rw * 0.9f, cy + rh * 0.45f)
            lineTo(cx + rw * 0.4f, cy + rh * 0.45f)
            close()
        }
        canvas.drawPath(leftFin, softFill)
        canvas.drawPath(leftFin, line)
        canvas.drawPath(rightFin, softFill)
        canvas.drawPath(rightFin, line)

        // Rocket Body
        val body = Path().apply {
            moveTo(cx, cy - rh * 0.5f)
            quadTo(cx + rw * 0.5f, cy - rh * 0.1f, cx + rw * 0.4f, cy + rh * 0.45f)
            lineTo(cx - rw * 0.4f, cy + rh * 0.45f)
            quadTo(cx - rw * 0.5f, cy - rh * 0.1f, cx, cy - rh * 0.5f)
            close()
        }
        canvas.drawPath(body, softFill)
        canvas.drawPath(body, line)

        // Window (Porthole)
        canvas.drawCircle(cx, cy - rh * 0.08f, rw * 0.22f, line)
        canvas.drawCircle(cx, cy - rh * 0.08f, rw * 0.16f, fillPaint(0x330284C7.toInt()))

        // Stars around
        val starPaint = linePaint(stroke * 0.8f, 0xFFEAB308.toInt())
        drawStar(canvas, cx - rw * 1.1f, cy - rh * 0.3f, rw * 0.15f, starPaint)
        drawStar(canvas, cx + rw * 1.1f, cy - rh * 0.2f, rw * 0.18f, starPaint)
        drawStar(canvas, cx + rw * 0.8f, cy + rh * 0.2f, rw * 0.12f, starPaint)

        return bitmap
    }

    private fun renderButterfly(w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = minOf(w, h) * 0.012f
        val line = linePaint(stroke, 0xFF334155.toInt())
        val softFill = fillPaint(0x228B5CF6.toInt())

        val cx = w / 2f
        val cy = h / 2f
        val bw = minOf(w, h) * 0.38f
        val bh = minOf(w, h) * 0.35f

        // Wings
        val wings = Path().apply {
            // Upper Left
            moveTo(cx, cy - bh * 0.2f)
            cubicTo(cx - bw * 0.8f, cy - bh * 1.1f, cx - bw * 1.1f, cy - bh * 0.1f, cx, cy)
            // Lower Left
            cubicTo(cx - bw * 0.9f, cy + bh * 0.2f, cx - bw * 0.6f, cy + bh * 0.9f, cx, cy + bh * 0.4f)
            // Lower Right
            cubicTo(cx + bw * 0.6f, cy + bh * 0.9f, cx + bw * 0.9f, cy + bh * 0.2f, cx, cy)
            // Upper Right
            cubicTo(cx + bw * 1.1f, cy - bh * 0.1f, cx + bw * 0.8f, cy - bh * 1.1f, cx, cy - bh * 0.2f)
            close()
        }
        canvas.drawPath(wings, softFill)
        canvas.drawPath(wings, line)

        // Wing inner patterns (Circles)
        canvas.drawCircle(cx - bw * 0.45f, cy - bh * 0.35f, bw * 0.16f, line)
        canvas.drawCircle(cx + bw * 0.45f, cy - bh * 0.35f, bw * 0.16f, line)
        canvas.drawCircle(cx - bw * 0.35f, cy + bh * 0.35f, bw * 0.12f, line)
        canvas.drawCircle(cx + bw * 0.35f, cy + bh * 0.35f, bw * 0.12f, line)

        // Butterfly Body
        val bodyRect = RectF(cx - bw * 0.06f, cy - bh * 0.4f, cx + bw * 0.06f, cy + bh * 0.5f)
        canvas.drawRoundRect(bodyRect, bw * 0.06f, bw * 0.06f, fillPaint(0xFF475569.toInt()))

        // Antennae
        val antennae = Path().apply {
            moveTo(cx, cy - bh * 0.4f)
            quadTo(cx - bw * 0.2f, cy - bh * 0.7f, cx - bw * 0.3f, cy - bh * 0.65f)
            moveTo(cx, cy - bh * 0.4f)
            quadTo(cx + bw * 0.2f, cy - bh * 0.7f, cx + bw * 0.3f, cy - bh * 0.65f)
        }
        canvas.drawPath(antennae, line)

        return bitmap
    }

    private fun renderDino(w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = minOf(w, h) * 0.012f
        val line = linePaint(stroke, 0xFF166534.toInt())
        val softFill = fillPaint(0x2222C55E.toInt())

        val size = minOf(w, h) * 0.35f
        // The drawing spans -1.3..+0.9 sizes horizontally, so centring on w / 2
        // pushed the tail to the edge; centre the drawn extent instead.
        val cx = w / 2f + size * 0.2f
        val cy = h / 2f

        val body = Path().apply {
            moveTo(cx - size * 0.8f, cy + size * 0.4f)
            // Tail
            quadTo(cx - size * 1.1f, cy + size * 0.1f, cx - size * 1.3f, cy - size * 0.2f)
            quadTo(cx - size * 0.9f, cy + size * 0.1f, cx - size * 0.5f, cy - size * 0.1f)
            // Back & Spikes
            quadTo(cx, cy - size * 0.4f, cx + size * 0.3f, cy - size * 0.6f)
            // Head
            quadTo(cx + size * 0.8f, cy - size * 0.7f, cx + size * 0.9f, cy - size * 0.4f)
            lineTo(cx + size * 0.6f, cy - size * 0.2f)
            // Neck & Belly
            quadTo(cx + size * 0.4f, cy + size * 0.2f, cx + size * 0.5f, cy + size * 0.5f)
            // Legs
            lineTo(cx + size * 0.3f, cy + size * 0.8f)
            lineTo(cx + size * 0.1f, cy + size * 0.8f)
            lineTo(cx + size * 0.15f, cy + size * 0.55f)
            lineTo(cx - size * 0.3f, cy + size * 0.55f)
            lineTo(cx - size * 0.35f, cy + size * 0.8f)
            lineTo(cx - size * 0.55f, cy + size * 0.8f)
            lineTo(cx - size * 0.5f, cy + size * 0.45f)
            close()
        }
        canvas.drawPath(body, softFill)
        canvas.drawPath(body, line)

        // Spikes on back
        val spikes = Path().apply {
            moveTo(cx - size * 0.4f, cy - size * 0.05f)
            lineTo(cx - size * 0.35f, cy - size * 0.25f)
            lineTo(cx - size * 0.2f, cy - size * 0.15f)

            moveTo(cx - size * 0.1f, cy - size * 0.25f)
            lineTo(cx, cy - size * 0.48f)
            lineTo(cx + size * 0.12f, cy - size * 0.35f)
        }
        canvas.drawPath(spikes, linePaint(stroke, 0xFF15803D.toInt()))

        // Eye & Smile
        canvas.drawCircle(cx + size * 0.68f, cy - size * 0.48f, size * 0.04f, fillPaint(0xFF166534.toInt()))
        canvas.drawArc(
            RectF(cx + size * 0.7f, cy - size * 0.35f, cx + size * 0.82f, cy - size * 0.25f),
            0f, 180f, false, line
        )

        return bitmap
    }

    private fun renderCastle(w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = minOf(w, h) * 0.012f
        val line = linePaint(stroke, 0xFF334155.toInt())
        val softFill = fillPaint(0x1E64748B.toInt())

        val size = minOf(w, h) * 0.4f
        // The drawing spans -1.25..+0.6 sizes vertically (flag to foundation),
        // so centring on h / 2 put the flag on the top edge.
        val cx = w / 2f
        val cy = h / 2f + size * 0.325f

        // Central wall and main gate
        val castlePath = Path().apply {
            // Left Tower
            moveTo(cx - size * 0.8f, cy + size * 0.6f)
            lineTo(cx - size * 0.8f, cy - size * 0.4f)
            // Left battlements
            lineTo(cx - size * 0.9f, cy - size * 0.4f)
            lineTo(cx - size * 0.9f, cy - size * 0.55f)
            lineTo(cx - size * 0.75f, cy - size * 0.55f)
            lineTo(cx - size * 0.75f, cy - size * 0.45f)
            lineTo(cx - size * 0.65f, cy - size * 0.45f)
            lineTo(cx - size * 0.65f, cy - size * 0.55f)
            lineTo(cx - size * 0.5f, cy - size * 0.55f)
            lineTo(cx - size * 0.5f, cy - size * 0.4f)
            lineTo(cx - size * 0.6f, cy - size * 0.4f)
            // Wall to center
            lineTo(cx - size * 0.6f, cy - size * 0.1f)
            // Center High Tower
            lineTo(cx - size * 0.35f, cy - size * 0.1f)
            lineTo(cx - size * 0.35f, cy - size * 0.7f)
            lineTo(cx, cy - size * 1.0f) // Roof peak
            lineTo(cx + size * 0.35f, cy - size * 0.7f)
            lineTo(cx + size * 0.35f, cy - size * 0.1f)
            // Wall to right
            lineTo(cx + size * 0.6f, cy - size * 0.1f)
            // Right Tower
            lineTo(cx + size * 0.6f, cy - size * 0.4f)
            lineTo(cx + size * 0.5f, cy - size * 0.4f)
            lineTo(cx + size * 0.5f, cy - size * 0.55f)
            lineTo(cx + size * 0.65f, cy - size * 0.55f)
            lineTo(cx + size * 0.65f, cy - size * 0.45f)
            lineTo(cx + size * 0.75f, cy - size * 0.45f)
            lineTo(cx + size * 0.75f, cy - size * 0.55f)
            lineTo(cx + size * 0.9f, cy - size * 0.55f)
            lineTo(cx + size * 0.9f, cy - size * 0.4f)
            lineTo(cx + size * 0.8f, cy - size * 0.4f)
            lineTo(cx + size * 0.8f, cy + size * 0.6f)
            close()
        }
        canvas.drawPath(castlePath, softFill)
        canvas.drawPath(castlePath, line)

        // Gate (Arch)
        val gate = Path().apply {
            moveTo(cx - size * 0.2f, cy + size * 0.6f)
            lineTo(cx - size * 0.2f, cy + size * 0.25f)
            arcTo(RectF(cx - size * 0.2f, cy + size * 0.1f, cx + size * 0.2f, cy + size * 0.4f), 180f, 180f, false)
            lineTo(cx + size * 0.2f, cy + size * 0.6f)
            close()
        }
        canvas.drawPath(gate, fillPaint(0xFF475569.toInt()))
        canvas.drawPath(gate, line)

        // Flag on center peak
        val flag = Path().apply {
            moveTo(cx, cy - size * 1.0f)
            lineTo(cx, cy - size * 1.25f)
            lineTo(cx + size * 0.25f, cy - size * 1.15f)
            lineTo(cx, cy - size * 1.05f)
        }
        canvas.drawPath(flag, fillPaint(0xFFDC2626.toInt()))
        canvas.drawPath(flag, line)

        return bitmap
    }

    private fun renderFlower(w: Int, h: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = minOf(w, h) * 0.012f
        val line = linePaint(stroke, 0xFF15803D.toInt())
        val flowerLine = linePaint(stroke, 0xFFD97706.toInt())

        val cx = w / 2f
        val cy = h / 2f + h * 0.05f
        val flowerR = minOf(w, h) * 0.12f

        // Stem & Leaves
        val stem = Path().apply {
            moveTo(cx, cy + flowerR)
            quadTo(cx - w * 0.05f, cy + h * 0.25f, cx, cy + h * 0.38f)
        }
        canvas.drawPath(stem, linePaint(stroke * 1.5f, 0xFF16A34A.toInt()))

        // Leaf
        val leaf = Path().apply {
            moveTo(cx - w * 0.02f, cy + h * 0.22f)
            quadTo(cx - w * 0.25f, cy + h * 0.15f, cx - w * 0.28f, cy + h * 0.25f)
            quadTo(cx - w * 0.15f, cy + h * 0.32f, cx - w * 0.02f, cy + h * 0.26f)
            close()
        }
        canvas.drawPath(leaf, fillPaint(0x3322C55E.toInt()))
        canvas.drawPath(leaf, line)

        // Petals (8 circular petals around center)
        val petalDist = flowerR * 1.35f
        for (i in 0 until 8) {
            val angle = i * (Math.PI / 4.0)
            val px = cx + (Math.cos(angle) * petalDist).toFloat()
            val py = cy + (Math.sin(angle) * petalDist).toFloat()
            canvas.drawCircle(px, py, flowerR * 0.7f, fillPaint(0x33FBBF24.toInt()))
            canvas.drawCircle(px, py, flowerR * 0.7f, flowerLine)
        }

        // Center
        canvas.drawCircle(cx, cy, flowerR, fillPaint(0xFFF59E0B.toInt()))
        canvas.drawCircle(cx, cy, flowerR, flowerLine)

        // Face in center
        val eyePaint = fillPaint(0xFF78350F.toInt())
        canvas.drawCircle(cx - flowerR * 0.35f, cy - flowerR * 0.15f, flowerR * 0.12f, eyePaint)
        canvas.drawCircle(cx + flowerR * 0.35f, cy - flowerR * 0.15f, flowerR * 0.12f, eyePaint)
        canvas.drawArc(
            RectF(cx - flowerR * 0.35f, cy - flowerR * 0.05f, cx + flowerR * 0.35f, cy + flowerR * 0.45f),
            0f, 180f, false, linePaint(stroke, 0xFF78350F.toInt())
        )

        return bitmap
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path()
        val innerRadius = radius * 0.4f
        for (i in 0 until 5) {
            val outerAngle = i * (2.0 * Math.PI / 5) - Math.PI / 2
            val innerAngle = outerAngle + Math.PI / 5
            val ox = cx + (Math.cos(outerAngle) * radius).toFloat()
            val oy = cy + (Math.sin(outerAngle) * radius).toFloat()
            val ix = cx + (Math.cos(innerAngle) * innerRadius).toFloat()
            val iy = cy + (Math.sin(innerAngle) * innerRadius).toFloat()
            if (i == 0) path.moveTo(ox, oy) else path.lineTo(ox, oy)
            path.lineTo(ix, iy)
        }
        path.close()
        canvas.drawPath(path, paint)
    }
}
