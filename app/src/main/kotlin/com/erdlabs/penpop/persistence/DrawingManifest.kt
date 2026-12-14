// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.PaperPattern

/**
 * Presentation metadata for one layer — everything the PNG itself cannot carry.
 */
data class LayerManifest(
    val role: LayerRole,
    val name: String,
    val visible: Boolean,
    val opacity: Float,
)

/**
 * The on-disk description of a drawing.
 *
 * Deliberately small and hand-readable: the pixels live in sibling PNG files,
 * and this records only what they cannot — canvas size, and which layer is
 * which. Layer **order** is part of that: PAINT below LINE is what makes
 * colouring non-destructive, so a save that reordered the layers would break
 * the guarantee on the next load.
 *
 * Every parse failure returns null rather than throwing. A child's drawing
 * failing to load should start a blank canvas, never crash the app.
 *
 * ### Why the JSON is written by hand
 *
 * `org.json` is on the compile classpath but is a **stub** in plain unit tests
 * — every method throws "not mocked" unless the test runs under Robolectric.
 * Using it would force a Robolectric runner onto what is otherwise pure data
 * handling, so this class serialises and parses its own small, fixed schema
 * instead and stays testable as a plain JVM class, like `fill` and `history`.
 *
 * The schema is four scalars and a list of four-field objects. Strings are
 * escaped for the characters JSON requires; layer names come from the app
 * itself, but a name is still user-visible data and must not be able to
 * produce malformed output.
 */
data class DrawingManifest(
    val version: Int,
    val width: Int,
    val height: Int,
    val layers: List<LayerManifest>,
    /**
     * The paper this drawing was made on, as an ARGB int.
     *
     * Optional, and deliberately does NOT bump [FORMAT_VERSION]. A build that
     * predates this field parses each key by name and simply never looks for
     * `paper`, so it reads these files exactly as it did before; bumping the
     * version instead would make every older build refuse them outright, since
     * [isUsable] rejects anything newer than it understands. Adding a field
     * nobody is required to read is the change that costs an old build
     * nothing.
     *
     * Absent means white — which is honest, because white is the paper every
     * drawing made before this field really was on.
     */
    val paper: Int = DEFAULT_PAPER,
    /**
     * The printed rule on the paper (#48), by enum name. Optional for the same
     * reason as [paper]: absent, or a name this build does not know, is plain
     * paper, and older builds never look for the key.
     */
    val pattern: PaperPattern = PaperPattern.NONE,
) {

    fun toJson(): String = buildString {
        append("{\n")
        append("  \"$KEY_VERSION\": ").append(version).append(",\n")
        append("  \"$KEY_WIDTH\": ").append(width).append(",\n")
        append("  \"$KEY_HEIGHT\": ").append(height).append(",\n")
        // Written as a signed decimal rather than hex: readInt already parses
        // that shape, and ARGB values above 0x7FFFFFFF are negative as Ints.
        append("  \"$KEY_PAPER\": ").append(paper).append(",\n")
        append("  \"$KEY_PATTERN\": \"").append(pattern.name).append("\",\n")
        append("  \"$KEY_LAYERS\": [\n")
        layers.forEachIndexed { i, layer ->
            append("    {")
            append("\"$KEY_ROLE\": \"").append(layer.role.name).append("\", ")
            append("\"$KEY_NAME\": \"").append(escape(layer.name)).append("\", ")
            append("\"$KEY_VISIBLE\": ").append(layer.visible).append(", ")
            append("\"$KEY_OPACITY\": ").append(layer.opacity)
            append("}")
            if (i < layers.lastIndex) append(",")
            append("\n")
        }
        append("  ]\n")
        append("}\n")
    }

    companion object {
        const val FORMAT_VERSION = 1

        /** White. What every drawing written before the paper field was on. */
        const val DEFAULT_PAPER = 0xFFFFFFFF.toInt()

        private const val KEY_VERSION = "version"
        private const val KEY_WIDTH = "width"
        private const val KEY_HEIGHT = "height"
        private const val KEY_PAPER = "paper"
        private const val KEY_PATTERN = "pattern"
        private const val KEY_LAYERS = "layers"
        private const val KEY_ROLE = "role"
        private const val KEY_NAME = "name"
        private const val KEY_VISIBLE = "visible"
        private const val KEY_OPACITY = "opacity"

        /**
         * Parses [json], or returns null if it is unreadable, incomplete, or
         * written by a newer version of the app.
         *
         * Refusing a future version is deliberate: silently misreading a format
         * we do not understand risks presenting a damaged drawing as if it were
         * intact.
         */
        fun fromJson(json: String): DrawingManifest? {
            val version = readInt(json, KEY_VERSION) ?: return null
            val width = readInt(json, KEY_WIDTH) ?: return null
            val height = readInt(json, KEY_HEIGHT) ?: return null

            val layers = readLayers(json) ?: return null
            // Absent is not an error: files written before this field existed
            // are the common case, and they were all on white paper.
            val paper = readInt(json, KEY_PAPER) ?: DEFAULT_PAPER

            val pattern = PaperPattern.fromName(
                Regex("\"$KEY_PATTERN\"\\s*:\\s*\"([A-Z_]+)\"").find(json)?.groupValues?.get(1),
            )

            val manifest = DrawingManifest(version, width, height, layers, paper, pattern)
            return if (manifest.isUsable()) manifest else null
        }

        /** Rejects manifests that parse but cannot describe a real drawing. */
        private fun DrawingManifest.isUsable(): Boolean =
            version <= FORMAT_VERSION &&
                width > 0 && height > 0 &&
                layers.isNotEmpty() &&
                layers.all { it.opacity in 0f..1f }

        private fun readInt(json: String, key: String): Int? =
            Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull()

        private fun readLayers(json: String): List<LayerManifest>? {
            // Closing brackets are escaped deliberately. An unescaped `}` or
            // `]` is accepted by the JVM's regex engine but rejected by
            // Android's ICU one with a PatternSyntaxException — so this parsed
            // fine in every unit test and threw on the device.
            val block = Regex("\"$KEY_LAYERS\"\\s*:\\s*\\[(.*?)\\]", RegexOption.DOT_MATCHES_ALL)
                .find(json)?.groupValues?.get(1) ?: return null

            val entries = Regex("\\{(.*?)\\}", RegexOption.DOT_MATCHES_ALL).findAll(block)
            val out = ArrayList<LayerManifest>()
            for (match in entries) {
                val body = match.groupValues[1]
                val roleName = readString(body, KEY_ROLE) ?: return null
                // Unknown role: refuse rather than guess. Getting this wrong
                // would put colour above the outline.
                val role = LayerRole.entries.firstOrNull { it.name == roleName } ?: return null
                val name = readString(body, KEY_NAME) ?: return null
                val visible = readBool(body, KEY_VISIBLE) ?: return null
                val opacity = readFloat(body, KEY_OPACITY) ?: return null
                out += LayerManifest(role, name, visible, opacity)
            }
            return out
        }

        private fun readString(json: String, key: String): String? =
            Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
                .find(json)?.groupValues?.get(1)?.let(::unescape)

        private fun readBool(json: String, key: String): Boolean? =
            Regex("\"$key\"\\s*:\\s*(true|false)").find(json)?.groupValues?.get(1)?.toBoolean()

        private fun readFloat(json: String, key: String): Float? =
            Regex("\"$key\"\\s*:\\s*(-?[\\d.]+(?:[eE][-+]?\\d+)?)")
                .find(json)?.groupValues?.get(1)?.toFloatOrNull()

        private fun escape(s: String): String = buildString {
            for (c in s) when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }

        private fun unescape(s: String): String = buildString {
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c != '\\' || i == s.lastIndex) { append(c); i++; continue }
                when (val n = s[i + 1]) {
                    '"' -> { append('"'); i += 2 }
                    '\\' -> { append('\\'); i += 2 }
                    'n' -> { append('\n'); i += 2 }
                    'r' -> { append('\r'); i += 2 }
                    't' -> { append('\t'); i += 2 }
                    'u' -> {
                        val hex = s.substring(i + 2, minOf(i + 6, s.length))
                        val code = hex.toIntOrNull(16)
                        if (code != null && hex.length == 4) { append(code.toChar()); i += 6 }
                        else { append(c); i++ }
                    }
                    else -> { append(n); i += 2 }
                }
            }
        }
    }
}
