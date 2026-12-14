// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.LayerRole
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DrawingManifestTest {

    private fun sample() = DrawingManifest(
        version = DrawingManifest.FORMAT_VERSION,
        width = 1600,
        height = 2560,
        layers = listOf(
            LayerManifest(LayerRole.PAINT, name = "Farbe", visible = true, opacity = 1f),
            LayerManifest(LayerRole.LINE, name = "Linien", visible = true, opacity = 1f),
        ),
    )

    @Test
    fun `a file written before the paper field existed still reads, as white`() {
        // The compatibility that matters: every drawing already on a tablet
        // was written without this key. Absent must mean white, not a refused
        // file and not a black page.
        val old = """
            {
              "version": 1,
              "width": 1600,
              "height": 2560,
              "layers": [
                {"role": "PAINT", "name": "Farbe", "visible": true, "opacity": 1.0},
                {"role": "LINE", "name": "Linien", "visible": true, "opacity": 1.0}
              ]
            }
        """.trimIndent()

        val restored = DrawingManifest.fromJson(old)

        assertThat(restored).isNotNull()
        assertThat(restored!!.paper).isEqualTo(DrawingManifest.DEFAULT_PAPER)
    }

    @Test
    fun `the paper colour survives a round trip`() {
        val cream = sample().copy(paper = 0xFFFDF6E3.toInt())

        val restored = DrawingManifest.fromJson(cream.toJson())

        assertThat(restored).isEqualTo(cream)
        assertThat(restored!!.paper).isEqualTo(0xFFFDF6E3.toInt())
    }

    @Test
    fun `an opaque paper colour survives being negative as an Int`() {
        // 0xFF... exceeds Int.MAX_VALUE, so every opaque ARGB is a negative
        // Int. Writing it as decimal and reading it back with a signed regex
        // is the whole reason this works; a hex or unsigned assumption breaks
        // exactly here and nowhere else.
        val blue = sample().copy(paper = 0xFFEAF4FF.toInt())
        assertThat(blue.paper).isLessThan(0)

        assertThat(DrawingManifest.fromJson(blue.toJson())!!.paper).isEqualTo(blue.paper)
    }

    @Test
    fun `the format version is unchanged, so older builds still accept the file`() {
        // Adding the field deliberately did not bump the version: isUsable
        // rejects anything newer than the build understands, so a bump would
        // make every older build refuse files it can otherwise read fine.
        assertThat(DrawingManifest.FORMAT_VERSION).isEqualTo(1)
        assertThat(sample().copy(paper = 0xFFFDF6E3.toInt()).toJson())
            .contains("\"version\": 1")
    }

    @Test
    fun `a manifest survives a round trip through json`() {
        val restored = DrawingManifest.fromJson(sample().toJson())
        assertThat(restored).isEqualTo(sample())
    }

    @Test
    fun `layer order is preserved`() {
        // PAINT must come back before LINE. The ordering is what makes filling
        // non-destructive, so if a save silently reordered the layers, colour
        // would land on top of the outline after a reload.
        val restored = DrawingManifest.fromJson(sample().toJson())!!
        assertThat(restored.layers.map { it.role })
            .containsExactly(LayerRole.PAINT, LayerRole.LINE)
            .inOrder()
    }

    @Test
    fun `per-layer presentation metadata is preserved`() {
        val m = DrawingManifest(
            version = DrawingManifest.FORMAT_VERSION,
            width = 8, height = 8,
            layers = listOf(
                LayerManifest(LayerRole.PAINT, name = "Farbe", visible = false, opacity = 0.25f),
                LayerManifest(LayerRole.LINE, name = "Umriss", visible = true, opacity = 0.5f),
            ),
        )
        val restored = DrawingManifest.fromJson(m.toJson())!!
        assertThat(restored.layers[0].visible).isFalse()
        assertThat(restored.layers[0].opacity).isEqualTo(0.25f)
        assertThat(restored.layers[1].name).isEqualTo("Umriss")
        assertThat(restored.layers[1].opacity).isEqualTo(0.5f)
    }

    @Test
    fun `canvas size is preserved`() {
        val restored = DrawingManifest.fromJson(sample().toJson())!!
        assertThat(restored.width).isEqualTo(1600)
        assertThat(restored.height).isEqualTo(2560)
    }

    @Test
    fun `a manifest from a future version is refused`() {
        // Better to start blank than to misread a format we do not know.
        val future = sample().copy(version = DrawingManifest.FORMAT_VERSION + 1).toJson()
        assertThat(DrawingManifest.fromJson(future)).isNull()
    }

    @Test
    fun `malformed json returns null rather than throwing`() {
        for (bad in listOf("", "{", "not json at all", "[]", "{\"version\":1}")) {
            assertThat(DrawingManifest.fromJson(bad)).isNull()
        }
    }

    @Test
    fun `an unknown layer role returns null rather than guessing`() {
        val json = sample().toJson().replace("\"PAINT\"", "\"SPARKLES\"")
        assertThat(DrawingManifest.fromJson(json)).isNull()
    }

    @Test
    fun `a manifest with no layers is refused`() {
        val empty = DrawingManifest(
            version = DrawingManifest.FORMAT_VERSION,
            width = 8, height = 8, layers = emptyList(),
        )
        assertThat(DrawingManifest.fromJson(empty.toJson())).isNull()
    }

    @Test
    fun `a layer name with json metacharacters round trips`() {
        // The serialiser is hand-written, so escaping is this class's problem.
        // A name is user-visible data and must not be able to produce malformed
        // output that then fails to load.
        val awkward = "Tester's \"Bild\" \\ mit\tTab\nund Zeile"
        val m = sample().let {
            it.copy(layers = listOf(it.layers[0].copy(name = awkward), it.layers[1]))
        }
        val restored = DrawingManifest.fromJson(m.toJson())
        assertThat(restored).isNotNull()
        assertThat(restored!!.layers[0].name).isEqualTo(awkward)
    }

    @Test
    fun `an out of range opacity is refused`() {
        val bad = sample().let {
            it.copy(layers = listOf(it.layers[0].copy(opacity = 1.5f), it.layers[1]))
        }.toJson()
        assertThat(DrawingManifest.fromJson(bad)).isNull()
    }

    @Test
    fun `a nonsensical canvas size is refused`() {
        val bad = sample().copy(width = 0).toJson()
        assertThat(DrawingManifest.fromJson(bad)).isNull()
    }
}
