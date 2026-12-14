// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

/** What one entry in the [StrokeLog] did to the LINE layer. */
enum class StrokeEntryKind {
    /** A freehand stroke. */
    STROKE,

    /** A line, rectangle or circle from the shape tools. */
    SHAPE,

    /** An eraser pass. Recorded so a replay removes what the child removed. */
    ERASE,

    /**
     * A colour swap on the LINE layer, by tapping a line: one point, the tap.
     * A raster operation, and honest about it — replaying it floods from the tap
     * over the pixels the replay has produced so far, exactly as it did live.
     * Without it the log would keep describing lines in the colour they were
     * drawn in after the child had turned them red.
     */
    RECOLOUR,
}

/**
 * One thing that happened to the LINE layer, in the order it happened.
 *
 * Points are held flat — x, y, pressure, x, y, pressure — rather than as
 * objects. A busy drawing reaches tens of thousands of points, and a
 * [FloatArray] is a twelfth of the memory of the equivalent list of boxed
 * data classes.
 *
 * Coordinates are in DOCUMENT pixels, never view pixels: a log that depended on
 * the zoom level it was drawn at would replay differently at another.
 */
class StrokeEntry(
    val kind: StrokeEntryKind,
    /**
     * What drew it: `BrushType.name` for a stroke, `ShapeType.name` for a shape,
     * `ERASER` or `RECOLOUR` for the two operations.
     */
    val tool: String,
    val colour: Int,
    /** Base width in document pixels, before pressure. */
    val width: Float,
    val opacity: Float,
    val points: FloatArray,
    /**
     * The brush a shape was drawn with. A rectangle is a shape *and* a pencil
     * rectangle, and replaying it needs both. Empty where [tool] already is the
     * brush.
     */
    val brush: String = "",
) {
    val pointCount: Int get() = points.size / 3

    /**
     * The same entry in another colour. The points are shared, not copied: an
     * entry's points are never mutated after it is recorded, and a recolour is
     * meant to be cheap.
     */
    fun withColour(colour: Int) = StrokeEntry(kind, tool, colour, width, opacity, points, brush)

    override fun equals(other: Any?): Boolean =
        other is StrokeEntry &&
            kind == other.kind && tool == other.tool && colour == other.colour &&
            width == other.width && opacity == other.opacity && brush == other.brush &&
            points.contentEquals(other.points)

    override fun hashCode(): Int =
        ((kind.hashCode() * 31 + tool.hashCode()) * 31 + colour) * 31 + points.contentHashCode() +
            brush.hashCode()
}

/**
 * Everything that happened to the LINE layer, as an ordered replay log.
 *
 * The bitmap stays
 * the source of truth for what is displayed and what the fill fences against;
 * this is a parallel record, and the invariant that keeps the two honest is
 * that replaying the log into an empty layer reproduces the bitmap.
 *
 * ### Why the JSON is hand-written and hand-parsed, without regex
 *
 * The same two reasons `DrawingManifest` gives, and one more. `org.json` is a
 * stub in plain unit tests. Android's ICU regex engine rejects an unescaped `}`
 * or `]` that the JVM accepts, which has already shipped a parser here that
 * passed every test and threw on the tablet. And a log is mostly numbers: a
 * regex over a string of a hundred thousand of them is slow where a single
 * forward scan is not. So this reads the one shape it writes, by scanning, and
 * returns null for anything else rather than guessing.
 */
class StrokeLog(
    entries: List<StrokeEntry> = emptyList(),
    /**
     * Whether this log began on an empty LINE layer, so that replaying it
     * reproduces the layer.
     *
     * **The condition every consumer of the log has to check first.** A drawing
     * made before the log existed has line pixels the log knows nothing about.
     * Draw one new stroke on it and the log has an entry — and looks exactly like
     * one that is complete. Rebuilding the layer from it would erase the old
     * picture. So this is stored with the log and decided when the log is
     * created or loaded, never inferred from how many entries it holds.
     *
     * An incomplete log is still appended to and saved, harmlessly; it is simply
     * never trusted to stand in for the pixels.
     */
    val complete: Boolean = true,
) {

    private val _entries = ArrayList(entries)

    /**
     * A snapshot, not a live view. Drying runs on a background dispatcher while
     * autosave serialises from another, and iterating an ArrayList that is being
     * added to throws; every method here takes the same lock instead.
     */
    val entries: List<StrokeEntry> @Synchronized get() = ArrayList(_entries)

    val isEmpty: Boolean @Synchronized get() = _entries.isEmpty()

    /**
     * Bumped by every change to the entries, so something that derived from the
     * log (the sharp-zoom render, #23) can tell in one comparison whether what
     * it holds is still what the log says.
     */
    @Volatile
    var revision: Int = 0
        private set

    @Synchronized
    fun add(entry: StrokeEntry) {
        _entries.add(entry)
        revision++
    }

    /** Takes back the most recent entry, for undo. Returns it, or null. */
    @Synchronized
    fun removeLast(): StrokeEntry? =
        if (_entries.isEmpty()) null else _entries.removeAt(_entries.size - 1).also { revision++ }

    /**
     * Removes [entry] by identity, searching from the newest. Undo is last in,
     * first out, so this is nearly always the last one — but a lookup that
     * finds nothing is a harmless no-op where a blind removeLast would have
     * taken back somebody else's stroke.
     */
    @Synchronized
    fun remove(entry: StrokeEntry): Boolean {
        for (i in _entries.indices.reversed()) {
            if (_entries[i] === entry) {
                _entries.removeAt(i)
                revision++
                return true
            }
        }
        return false
    }

    /**
     * Swaps [old] for [new] in place, by identity, keeping its position in the
     * order. Position matters: a stroke recoloured after it was drawn must still
     * replay beneath the strokes drawn over it.
     */
    @Synchronized
    fun replace(old: StrokeEntry, new: StrokeEntry): Boolean {
        for (i in _entries.indices.reversed()) {
            if (_entries[i] === old) {
                _entries[i] = new
                revision++
                return true
            }
        }
        return false
    }

    @Synchronized
    fun clear() {
        _entries.clear()
        revision++
    }

    @Synchronized
    fun restoreAll(saved: List<StrokeEntry>) {
        _entries.clear()
        _entries.addAll(saved)
        revision++
    }

    @Synchronized
    fun toJson(): String = buildString {
        append("{\"version\":").append(FORMAT_VERSION)
        append(",\"complete\":").append(complete)
        append(",\"entries\":[")
        _entries.forEachIndexed { i, e ->
            if (i > 0) append(',')
            append("{\"kind\":\"").append(e.kind.name)
            append("\",\"tool\":\"").append(e.tool)
            append("\",\"brush\":\"").append(e.brush)
            append("\",\"colour\":").append(e.colour)
            append(",\"width\":").append(e.width)
            append(",\"opacity\":").append(e.opacity)
            append(",\"points\":[")
            e.points.forEachIndexed { j, v ->
                if (j > 0) append(',')
                append(v)
            }
            append("]}")
        }
        append("]}")
    }

    companion object {
        const val FORMAT_VERSION = 1

        /**
         * Parses what [toJson] writes. Returns null for anything else —
         * unreadable, truncated, or from a newer version of the app. A log that
         * cannot be trusted is worse than none: the bitmap is still intact, and
         * the stroke-level features simply stay unavailable for that drawing.
         */
        fun fromJson(json: String): StrokeLog? = try {
            Parser(json).parse()
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IndexOutOfBoundsException) {
            null
        }
    }

    /** A forward scanner over exactly the shape [toJson] produces. */
    private class Parser(private val s: String) {
        private var i = 0

        fun parse(): StrokeLog? {
            expect('{')
            expectKey("version")
            val version = readNumber().toInt()
            if (version > FORMAT_VERSION || version < 1) return null
            expect(',')
            expectKey("complete")
            val complete = readBool()
            expect(',')
            expectKey("entries")
            expect('[')
            val entries = ArrayList<StrokeEntry>()
            skipSpace()
            if (peek() == ']') {
                i++
            } else {
                while (true) {
                    entries.add(readEntry())
                    skipSpace()
                    val c = s[i++]
                    if (c == ']') break
                    require(c == ',') { "expected , or ] at $i" }
                }
            }
            expect('}')
            return StrokeLog(entries, complete)
        }

        private fun readEntry(): StrokeEntry {
            expect('{')
            expectKey("kind")
            val kindName = readString()
            val kind = StrokeEntryKind.entries.firstOrNull { it.name == kindName }
            requireNotNull(kind) { "unknown kind $kindName" }
            expect(',')
            expectKey("tool"); val tool = readString(); expect(',')
            expectKey("brush"); val brush = readString(); expect(',')
            expectKey("colour"); val colour = readNumber().toLong().toInt(); expect(',')
            expectKey("width"); val width = readNumber().toFloat(); expect(',')
            expectKey("opacity"); val opacity = readNumber().toFloat(); expect(',')
            expectKey("points")
            expect('[')
            val points = FloatArrayBuilder()
            skipSpace()
            if (peek() == ']') {
                i++
            } else {
                while (true) {
                    points.add(readNumber().toFloat())
                    skipSpace()
                    val c = s[i++]
                    if (c == ']') break
                    require(c == ',') { "expected , or ] in points at $i" }
                }
            }
            require(points.size % 3 == 0) { "points are not triples" }
            expect('}')
            return StrokeEntry(kind, tool, colour, width, opacity, points.toArray(), brush)
        }

        private fun expectKey(key: String) {
            require(readString() == key) { "expected key $key at $i" }
            expect(':')
        }

        private fun readString(): String {
            expect('"')
            val start = i
            while (s[i] != '"') i++
            return s.substring(start, i++)
        }

        private fun readBool(): Boolean {
            skipSpace()
            return when {
                s.startsWith("true", i) -> { i += 4; true }
                s.startsWith("false", i) -> { i += 5; false }
                else -> throw IllegalArgumentException("expected a boolean at $i")
            }
        }

        private fun readNumber(): Double {
            skipSpace()
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            require(i > start) { "expected a number at $start" }
            return s.substring(start, i).toDouble()
        }

        private fun expect(c: Char) {
            skipSpace()
            require(s[i] == c) { "expected '$c' at $i" }
            i++
        }

        private fun peek(): Char = s[i]

        private fun skipSpace() {
            while (i < s.length && s[i].isWhitespace()) i++
        }
    }

    /** Growable float storage without boxing. */
    private class FloatArrayBuilder {
        private var data = FloatArray(64)
        var size = 0
            private set

        fun add(v: Float) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = v
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }
}
