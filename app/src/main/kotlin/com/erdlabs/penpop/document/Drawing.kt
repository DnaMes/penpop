// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.document

import android.graphics.Bitmap

/**
 * The document: an ordered stack of layers, drawn first to last.
 *
 * Deliberately free of view and input types so the whole model — and the fill
 * algorithm operating on it — is testable without a device.
 */
class Drawing(
    val width: Int,
    val height: Int,
    val layers: MutableList<Layer>,
    /**
     * The paper this drawing sits on, as an ARGB int.
     *
     * A property of the drawing rather than of the app, so a picture keeps the
     * paper it was made on when the setting later changes. The setting decides
     * what a *new* drawing starts with; see issue #14 for why the global
     * version shipped first.
     *
     * `var` because the app offers no way to repaper an existing drawing today
     * and a `val` would be the honest choice — but the restore path builds the
     * layers first and learns the paper from the manifest afterwards, and
     * threading it through every construction site to gain immutability here
     * buys less than it costs.
     */
    var paper: Int = DEFAULT_PAPER,
    /**
     * The printed rule on the paper (#48): lines, squares, dots. Paper, not
     * artwork: drawn under the layers, never in the stroke log, never seen by
     * the fill. Kept with the drawing for the same reason as [paper].
     */
    var pattern: PaperPattern = PaperPattern.NONE,
) {
    /**
     * Everything that happened to the LINE layer, as an ordered replay log.
     *
     * Additive: the layer bitmap stays what is displayed and what the fill
     * fences against. An older drawing has no log, which means "no geometry
     * known" rather than an error — see [StrokeLog].
     */
    var strokeLog: StrokeLog = StrokeLog()

    /** True when nothing has been drawn on the LINE layer at all. */
    fun lineLayerIsBlank(): Boolean {
        val line = layerOf(LayerRole.LINE)
        val px = IntArray(line.width * line.height)
        line.bitmap.getPixels(px, 0, line.width, 0, 0, line.width, line.height)
        return px.all { (it ushr 24) == 0 }
    }

    init {
        require(width > 0 && height > 0) { "invalid size ${width}x$height" }
        require(layers.isNotEmpty()) { "a drawing needs at least one layer" }
        require(layers.all { it.width == width && it.height == height }) {
            "all layers must match the document size"
        }
    }

    /** The first layer with [role]. */
    fun layerOf(role: LayerRole): Layer =
        layers.firstOrNull { it.role == role }
            ?: error("no layer with role $role")

    /** The first layer with [role], or null if absent. */
    fun layerOfOrNull(role: LayerRole): Layer? =
        layers.firstOrNull { it.role == role }

    /**
     * The TEXT layer, added on top of the stack the first time it is asked for.
     * Drawings saved before #29 have no such layer; they get one only when a
     * word is written, so nothing is migrated and nothing is stored empty.
     */
    fun textLayer(): Layer =
        layerOfOrNull(LayerRole.TEXT) ?: Layer(
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888),
            LayerRole.TEXT,
            name = "Text",
        ).also { layers.add(it) }

    /** The layers added in pro mode, bottom to top. */
    fun userLayers(): List<Layer> = layers.filter { it.role == LayerRole.USER }

    /**
     * Adds a blank [LayerRole.USER] layer, just below the TEXT layer if there is
     * one (words stay on top) and on top of everything else otherwise. Returns
     * null at [MAX_USER_LAYERS]: every full-size layer is megabytes of bitmap
     * and a PNG per autosave, so the cap is a memory decision, not a taste one.
     */
    fun addUserLayer(name: String): Layer? {
        if (userLayers().size >= MAX_USER_LAYERS) return null
        val layer = Layer(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888), LayerRole.USER, name)
        val textIndex = layers.indexOfFirst { it.role == LayerRole.TEXT }
        if (textIndex >= 0) layers.add(textIndex, layer) else layers.add(layer)
        return layer
    }

    /** Removes a user layer. The fixed layers cannot be removed. */
    fun removeUserLayer(layer: Layer): Boolean {
        require(layer.role == LayerRole.USER) { "only user layers can be removed, not ${layer.role}" }
        return layers.remove(layer)
    }

    /**
     * Moves a user layer one place up or down the stack. It may pass the fixed
     * PAINT and LINE layers (a user layer under the colour is legitimate) but
     * never goes below the reference image nor above the TEXT layer. Returns
     * false when it is already at that end.
     */
    fun moveUserLayer(layer: Layer, up: Boolean): Boolean {
        require(layer.role == LayerRole.USER) { "only user layers can be moved, not ${layer.role}" }
        val from = layers.indexOf(layer)
        if (from < 0) return false
        val lowest = if (layers.firstOrNull()?.role == LayerRole.BACKGROUND) 1 else 0
        val highest = if (layers.lastOrNull()?.role == LayerRole.TEXT) layers.size - 2 else layers.size - 1
        val to = if (up) from + 1 else from - 1
        if (to < lowest || to > highest) return false
        layers.removeAt(from)
        layers.add(to, layer)
        return true
    }

    /** Returns true if a layer with [role] exists. */
    fun hasLayer(role: LayerRole): Boolean =
        layers.any { it.role == role }

    /** Returns the background reference layer if present. */
    fun backgroundLayer(): Layer? =
        layerOfOrNull(LayerRole.BACKGROUND)

    /**
     * Sets or updates the non-editable background reference layer.
     * The background layer is placed at the bottom of the stack (index 0).
     */
    fun setBackgroundReference(bitmap: Bitmap, name: String = "Vorlage", opacity: Float = 0.5f) {
        require(bitmap.width == width && bitmap.height == height) {
            "reference bitmap size (${bitmap.width}x${bitmap.height}) must match document (${width}x${height})"
        }
        val existingIndex = layers.indexOfFirst { it.role == LayerRole.BACKGROUND }
        val newLayer = Layer(bitmap, LayerRole.BACKGROUND, name = name, opacity = opacity.coerceIn(0f, 1f))
        if (existingIndex >= 0) {
            layers[existingIndex] = newLayer
        } else {
            layers.add(0, newLayer)
        }
    }

    /** Removes the background reference layer if present. Returns true if a layer was removed. */
    fun removeBackgroundReference(): Boolean =
        layers.removeAll { it.role == LayerRole.BACKGROUND }

    /**
     * Copies a layer's pixels into a fresh [IntArray].
     *
     * Always whole-buffer — never `Bitmap.getPixel`, which costs a JNI crossing
     * per pixel and is roughly 100x slower.
     */
    fun readPixels(layer: Layer): IntArray {
        val out = IntArray(width * height)
        layer.bitmap.getPixels(out, 0, width, 0, 0, width, height)
        return out
    }

    /** Writes a whole pixel buffer back into a layer. */
    fun writePixels(layer: Layer, pixels: IntArray) {
        require(pixels.size == width * height) {
            "expected ${width * height} pixels, got ${pixels.size}"
        }
        layer.bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    /**
     * A copy of this drawing on a canvas at least [minWidth] x [minHeight],
     * with the existing artwork placed at the top left and the new area blank.
     *
     * This exists because a drawing outlives the layout it was made in. A
     * document is created at the view's size, so one saved while the tool rail
     * still occupied 252 px is 252 px narrower than the screen it is reopened
     * on — and `min(scaleX, scaleY)` fitting can never grow it back, because
     * the height already fills. The reported symptom is a picture "cut off left
     * and right", with the dead band split either side by the centring.
     *
     * **The artwork is copied, never rescaled.** Resampling the LINE layer
     * would smear its antialiased edges, and those edges are exactly what the
     * bucket fill's colour tolerance is calibrated against — the fill is the
     * reason this app exists, so a cosmetic fit is not worth degrading it.
     * Growing the canvas keeps every existing pixel bit-exact and simply gives
     * the child more paper.
     *
     * Placed at the top left rather than centred so document coordinates of the
     * existing artwork do not shift: history entries and the autosaved layers
     * both address pixels by absolute position.
     *
     * Returns `this` when the canvas is already large enough, so the common
     * case allocates nothing.
     */
    fun expandedTo(minWidth: Int, minHeight: Int): Drawing {
        if (width >= minWidth && height >= minHeight) return this
        val newWidth = maxOf(width, minWidth)
        val newHeight = maxOf(height, minHeight)

        val grown = layers.map { layer ->
            val bitmap = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(bitmap).drawBitmap(layer.bitmap, 0f, 0f, null)
            Layer(bitmap, layer.role, layer.name, layer.visible, layer.opacity)
        }
        // The log's coordinates are document pixels from the top-left, and this
        // grows the canvas rightwards and downwards without moving anything, so
        // it stays valid as it is — and would be silently lost if not carried.
        return Drawing(newWidth, newHeight, grown.toMutableList(), paper, pattern).also { it.strokeLog = strokeLog }
    }

    companion object {
        /** Most [LayerRole.USER] layers a drawing may hold; see [addUserLayer]. */
        const val MAX_USER_LAYERS = 4

        /** White. The paper every drawing made before #14 was actually on. */
        const val DEFAULT_PAPER = 0xFFFFFFFF.toInt()

        /**
         * Two fixed layers, PAINT below LINE. The child never sees them; the
         * ordering is what makes colouring non-destructive.
         */
        fun createKidMode(
            width: Int,
            height: Int,
            /**
             * The paper a *new* drawing starts on — this is where the setting
             * applies. An existing drawing keeps its own, which is the whole
             * point of #14.
             */
            paper: Int = DEFAULT_PAPER,
            pattern: PaperPattern = PaperPattern.NONE,
        ): Drawing {
            require(width > 0 && height > 0) { "invalid size ${width}x$height" }
            fun blank() = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            return Drawing(
                width = width,
                height = height,
                layers = mutableListOf(
                    // These two names are written into manifest.json and shown
                    // to nobody. They are data: translating them would rename
                    // the layers inside every drawing already saved.
                    Layer(blank(), LayerRole.PAINT, name = "Farbe"),
                    Layer(blank(), LayerRole.LINE, name = "Linien"),
                ),
                paper = paper,
                pattern = pattern,
            )
        }
    }
}
