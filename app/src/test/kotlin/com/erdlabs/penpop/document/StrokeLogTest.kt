// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Plain JVM, no Robolectric: the log is hand-written JSON precisely so that it
 * does not depend on `org.json`, which is a stub here.
 */
class StrokeLogTest {

    private fun stroke(vararg points: Float, colour: Int = 0xFF000000.toInt()) = StrokeEntry(
        kind = StrokeEntryKind.STROKE,
        tool = "PENCIL",
        colour = colour,
        width = 12.5f,
        opacity = 0.85f,
        points = floatArrayOf(*points),
    )

    @Test
    fun `a log survives a round trip unchanged`() {
        val log = StrokeLog()
        log.add(stroke(10f, 20f, 0.5f, 11.25f, 21.5f, 0.75f))
        log.add(StrokeEntry(StrokeEntryKind.ERASE, "ERASER", 0, 24f, 1f, floatArrayOf(5f, 5f, 1f)))
        log.add(StrokeEntry(StrokeEntryKind.SHAPE, "RECTANGLE", 0xFFE53935.toInt(), 6f, 1f, floatArrayOf(0f, 0f, 1f, 100f, 50f, 1f)))

        val back = StrokeLog.fromJson(log.toJson())

        assertThat(back).isNotNull()
        assertThat(back!!.entries).containsExactlyElementsIn(log.entries).inOrder()
    }

    @Test
    fun `an empty log survives a round trip`() {
        assertThat(StrokeLog.fromJson(StrokeLog().toJson())!!.isEmpty).isTrue()
    }

    @Test
    fun `a negative colour, which every opaque ARGB int is, round-trips`() {
        // 0xFF000000 is negative as an Int. Parsed through a Double and back it
        // must land on the same Int, not overflow or lose the sign.
        val log = StrokeLog(listOf(stroke(1f, 2f, 0.5f, colour = 0xFF000000.toInt())))
        assertThat(StrokeLog.fromJson(log.toJson())!!.entries.single().colour)
            .isEqualTo(0xFF000000.toInt())
    }

    @Test
    fun `an entry with no points still parses`() {
        val log = StrokeLog(listOf(stroke()))
        assertThat(StrokeLog.fromJson(log.toJson())!!.entries.single().pointCount).isEqualTo(0)
    }

    @Test
    fun `a file from a newer app is refused rather than misread`() {
        val future = StrokeLog().toJson().replace("\"version\":1", "\"version\":99")
        assertThat(StrokeLog.fromJson(future)).isNull()
    }

    @Test
    fun `a truncated file returns null instead of throwing`() {
        val json = StrokeLog(listOf(stroke(1f, 2f, 0.5f))).toJson()
        assertThat(StrokeLog.fromJson(json.substring(0, json.length / 2))).isNull()
    }

    @Test
    fun `points that are not triples are refused`() {
        val json = StrokeLog(listOf(stroke(1f, 2f, 0.5f))).toJson().replace("[1.0,2.0,0.5]", "[1.0,2.0]")
        assertThat(StrokeLog.fromJson(json)).isNull()
    }

    @Test
    fun `an unknown kind is refused`() {
        val json = StrokeLog(listOf(stroke(1f, 2f, 0.5f))).toJson().replace("\"STROKE\"", "\"SMUDGE\"")
        assertThat(StrokeLog.fromJson(json)).isNull()
    }

    @Test
    fun `garbage returns null`() {
        assertThat(StrokeLog.fromJson("")).isNull()
        assertThat(StrokeLog.fromJson("not json")).isNull()
        assertThat(StrokeLog.fromJson("{}")).isNull()
    }

    @Test
    fun `removeLast takes back the newest entry, for undo`() {
        val log = StrokeLog()
        val first = stroke(1f, 1f, 1f)
        val second = stroke(2f, 2f, 1f)
        log.add(first)
        log.add(second)
        assertThat(log.removeLast()).isEqualTo(second)
        assertThat(log.entries).containsExactly(first)
        assertThat(StrokeLog().removeLast()).isNull()
    }

    @Test
    fun `a busy drawing parses in reasonable time`() {
        // 500 strokes of 200 points: 300,000 numbers. A regex over this is the
        // slow path the hand scanner exists to avoid.
        val log = StrokeLog()
        repeat(500) { s ->
            log.add(stroke(*FloatArray(600) { (it + s).toFloat() }))
        }
        val json = log.toJson()
        val start = System.nanoTime()
        val back = StrokeLog.fromJson(json)
        val ms = (System.nanoTime() - start) / 1_000_000
        assertThat(back!!.entries.size).isEqualTo(500)
        assertThat(ms).isLessThan(2_000L)
    }


    @Test
    fun `completeness survives a round trip, both ways`() {
        assertThat(StrokeLog.fromJson(StrokeLog(complete = true).toJson())!!.complete).isTrue()
        assertThat(StrokeLog.fromJson(StrokeLog(complete = false).toJson())!!.complete).isFalse()
    }

    @Test
    fun `replace keeps an entry's place in the order`() {
        val a = stroke(1f, 1f, 1f)
        val b = stroke(2f, 2f, 1f)
        val c = stroke(3f, 3f, 1f)
        val log = StrokeLog(listOf(a, b, c))
        val recoloured = b.withColour(0xFFE53935.toInt())

        assertThat(log.replace(b, recoloured)).isTrue()
        assertThat(log.entries).containsExactly(a, recoloured, c).inOrder()
    }

    @Test
    fun `replace finds nothing when the entry is not there`() {
        val log = StrokeLog(listOf(stroke(1f, 1f, 1f)))
        assertThat(log.replace(stroke(9f, 9f, 1f), stroke(8f, 8f, 1f))).isFalse()
    }

    @Test
    fun `withColour changes the colour and nothing else`() {
        val e = stroke(1f, 2f, 0.5f, 3f, 4f, 0.6f)
        val r = e.withColour(0xFF1E88E5.toInt())
        assertThat(r.colour).isEqualTo(0xFF1E88E5.toInt())
        assertThat(r.points).isSameInstanceAs(e.points)
        assertThat(r.width).isEqualTo(e.width)
        assertThat(r.kind).isEqualTo(e.kind)
    }

    @Test
    fun `the revision moves on every change and only on a change`() {
        val log = StrokeLog()
        val a = stroke(1f, 2f, 1f)
        val r0 = log.revision

        log.add(a)
        val r1 = log.revision
        assertThat(r1).isNotEqualTo(r0)

        assertThat(log.replace(a, stroke(1f, 2f, 1f, colour = 0xFFFF0000.toInt()))).isTrue()
        val r2 = log.revision
        assertThat(r2).isNotEqualTo(r1)

        // A miss changes nothing, so it must not look like a change.
        assertThat(log.remove(a)).isFalse()
        assertThat(log.revision).isEqualTo(r2)

        log.removeLast()
        assertThat(log.revision).isNotEqualTo(r2)
        val r3 = log.revision
        log.removeLast() // already empty
        assertThat(log.revision).isEqualTo(r3)
    }
}
