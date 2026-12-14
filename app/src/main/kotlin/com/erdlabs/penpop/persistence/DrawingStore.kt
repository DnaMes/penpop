// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.persistence

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.StrokeLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * Reads and writes drawings under [root], one directory per drawing:
 *
 * ```
 * <root>/<id>/manifest.json
 * <root>/<id>/PAINT.png
 * <root>/<id>/LINE.png
 * ```
 *
 * Layers are stored as **separate files**. Flattening them into one image would
 * be much less code and would quietly destroy the property the whole app exists
 * for: after a reload PAINT and LINE would be a single image, so filling could
 * no longer be guaranteed not to damage the outline.
 *
 * PNG rather than JPEG, because the layers carry alpha and the fill calibration
 * depends on the exact antialiased edge values that JPEG would smear.
 *
 * Loading is best-effort: any damage returns null so the caller can start with
 * a blank canvas. A child's drawing failing to load must never crash the app.
 */
open class DrawingStore(
    private val root: File,
    /**
     * Where the blocking file work runs. Injectable so tests can drive it on
     * their own scheduler — with the default, virtual-time `advanceUntilIdle`
     * returns before real IO on another thread has finished, and assertions
     * race the write.
     */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    fun exists(id: String): Boolean = manifestFile(id).isFile

    /**
     * Writes [drawing] under [id], atomically enough to survive power loss.
     *
     * Every file is written to `.tmp` and then renamed into place, so an
     * interrupted save leaves the previous good version intact rather than a
     * half-written PNG that would fail to load forever.
     */
    open suspend fun save(drawing: Drawing, id: String) = withContext(io) {
        val dir = File(root, id)
        if (!dir.exists()) {
            dir.mkdirs()
            // The new directory is an entry of `root`; without this a power loss
            // right after the first save can lose the whole drawing.
            syncDirectory(root)
        }

        // A previous save may have been cut off with its commit half done; finish
        // it before this one stages files under the same names.
        recoverInterruptedSave(dir)

        // Write every temp file first; only rename once all of them exist, so a
        // crash midway cannot leave a mix of old and new layers.
        val staged = ArrayList<Move>(drawing.layers.size + 3)

        val stems = layerStems(drawing.layers.map { it.role })
        drawing.layers.forEachIndexed { index, layer ->
            val target = File(dir, "${stems[index]}$PNG")
            val tmp = File(dir, "${stems[index]}$PNG$TMP")
            tmp.outputStream().use { out ->
                if (!layer.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("PNG compression failed for ${layer.role}")
                }
                out.syncToDisk()
            }
            staged += Move(tmp, target)
        }

        val manifest = DrawingManifest(
            version = DrawingManifest.FORMAT_VERSION,
            width = drawing.width,
            height = drawing.height,
            layers = drawing.layers.map {
                LayerManifest(it.role, it.name, it.visible, it.opacity)
            },
            paper = drawing.paper,
            pattern = drawing.pattern,
        )
        // Thumbnail before the manifest, so it is renamed before the file the
        // gallery keys on — a listed drawing always has its preview.
        writeThumbnail(drawing, dir).let { (tmp, target) -> staged += Move(tmp, target) }

        // The stroke log rides with the layers and is staged the same way, so a
        // crash cannot leave a log that describes different pixels. An empty
        // log removes any file left from before: a cleared drawing reloaded
        // with its old log would carry strokes that no longer exist. The removal
        // is a move of the commit like any other, so a save that fails while it is
        // still preparing leaves the previous log in place.
        val strokesTarget = File(dir, STROKES)
        if (drawing.strokeLog.isEmpty) {
            staged += Move(null, strokesTarget)
        } else {
            val strokesTmp = File(dir, "$STROKES$TMP")
            strokesTmp.writeDurably(drawing.strokeLog.toJson())
            staged += Move(strokesTmp, strokesTarget)
        }

        val manifestTmp = File(dir, "$MANIFEST$TMP")
        manifestTmp.writeDurably(manifest.toJson())
        staged += Move(manifestTmp, File(dir, MANIFEST))

        // Every temp file is on the disk now. Publish the list of moves as one
        // file, atomically: from the moment it exists, the new generation is the
        // one that counts, and a load after a power loss finishes the moves
        // ([recoverInterruptedSave]). Before it exists the old generation counts.
        // Without it a loss between two moves left layers of the new save next
        // to the manifest of the old one.
        syncDirectory(dir)

        // Under the lock for the whole commit: the journal exists from here to its
        // deletion, and a load that met it would take a save that is still running
        // for one that was cut off, and finish its moves from the other side.
        synchronized(commitLock) {
            publishJournal(dir, staged)

            // The manifest is renamed last: it is what `exists` and `load` key on,
            // so until it lands the drawing is simply "not saved yet" rather than
            // "saved but missing layers".
            commitStaged(staged)
            syncDirectory(dir)
            File(dir, JOURNAL).delete()
            // The deletion has to be durable too: a journal that came back after a
            // power loss would be replayed over the temp files of the NEXT save.
            syncDirectory(dir)
        }

        // A layer deleted since the last save leaves its PNG behind, which the
        // manifest no longer names. Remove only the numbered USER files that
        // are no longer wanted; every other file is left strictly alone.
        val wanted = stems.map { "$it$PNG" }.toSet()
        dir.listFiles { f -> USER_FILE.matches(f.name) && f.name !in wanted }?.forEach { it.delete() }
    }

    /**
     * Loads the drawing stored under [id], or null if it is absent or damaged.
     *
     * The whole body is guarded: decoding a truncated PNG does not reliably
     * return null — it can throw from deep inside the image decoder (observed:
     * `IIOException: I/O error reading PNG header!`). Since the entire point of
     * this method is that a damaged file starts a blank canvas instead of
     * crashing, any failure has to become null here. The cause is logged rather
     * than swallowed silently.
     */
    open suspend fun load(id: String): Drawing? = withContext(io) {
        try {
            loadOrThrow(id)
        } catch (e: Exception) {
            Log.w(TAG, "drawing '$id' could not be loaded, starting blank", e)
            null
        }
    }

    // Under the commit lock from the first file to the last: a save that replaced
    // files in between would hand back a picture made of two generations, which
    // the next autosave would then write down as if it were one. Decoding the
    // bitmaps in the lock costs a commit a short wait; that is the cheaper side.
    private fun loadOrThrow(id: String): Drawing? = synchronized(commitLock) { loadLocked(id) }

    private fun loadLocked(id: String): Drawing? {
        val dir = File(root, id)
        if (dir.isDirectory) recoverInterruptedSave(dir)
        val manifestText = manifestFile(id).takeIf { it.isFile }?.readText() ?: return null
        val manifest = DrawingManifest.fromJson(manifestText) ?: return null

        val layers = ArrayList<Layer>(manifest.layers.size)
        val stems = layerStems(manifest.layers.map { it.role })
        for ((index, entry) in manifest.layers.withIndex()) {
            val file = File(dir, "${stems[index]}$PNG")
            if (!file.isFile) return null

            // decodeFile returns null for some kinds of damage and throws for
            // others (a truncated header throws) — hence the guard in load().
            val decoded = BitmapFactory.decodeFile(file.path) ?: return null

            // BitmapFactory returns an IMMUTABLE bitmap, and every layer has to
            // be writable — the first fill or stroke after a restore calls
            // setPixels on it, which throws IllegalStateException on an
            // immutable bitmap and killed the app. The config must also be
            // ARGB_8888, which Layer requires.
            //
            // A JVM unit test cannot catch this: Robolectric's bitmaps are
            // writable regardless. It needs the instrumented test.
            val bitmap = if (decoded.isMutable && decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, /* isMutable = */ true)
                    ?.also { if (it !== decoded) decoded.recycle() }
                    ?: return null
            }
            if (bitmap.width != manifest.width || bitmap.height != manifest.height) {
                return null
            }

            layers += Layer(
                bitmap = bitmap,
                role = entry.role,
                name = entry.name,
                visible = entry.visible,
                opacity = entry.opacity,
            )
        }

        return Drawing(
            width = manifest.width,
            height = manifest.height,
            layers = layers,
            paper = manifest.paper,
            pattern = manifest.pattern,
        ).also { drawing -> drawing.strokeLog = loadStrokeLog(dir, drawing) }
    }

    /**
     * The stroke log for a drawing that has just been loaded.
     *
     * A log that is present and parses is taken as stored, its completeness flag
     * included. Anything else — no file, or a damaged one — leaves the pixels as
     * the only truth, and the drawing gets an empty log that counts as
     * **complete only if the LINE layer is blank**.
     *
     * That last condition is the one that matters. Every drawing made before the
     * log existed has line pixels the log knows nothing about; treating its
     * empty log as complete would let the first new stroke make it look
     * trustworthy, and a rebuild from it would erase the picture. A damaged file
     * costs the geometry, never the picture, and this keeps it that way.
     */
    private fun loadStrokeLog(dir: File, drawing: Drawing): StrokeLog {
        val file = File(dir, STROKES)
        if (file.isFile) {
            StrokeLog.fromJson(file.readText())?.let { return it }
            Log.w(TAG, "unreadable stroke log in ${dir.name}; opening without geometry")
        }
        return StrokeLog(complete = drawing.lineLayerIsBlank())
    }

    /**
     * Every saved drawing, newest first.
     *
     * Forgiving by design: a directory left behind by an interrupted first save
     * has no readable manifest, and one damaged drawing must not stop the whole
     * gallery from opening. Anything unreadable is skipped silently — that is
     * the documented contract here, not a swallowed error.
     */
    suspend fun list(): List<DrawingSummary> = withContext(io) {
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return@withContext emptyList()
        dirs.mapNotNull { dir ->
            val manifest = File(dir, MANIFEST)
            if (!manifest.isFile) return@mapNotNull null
            // Parse rather than trusting the file's presence: a half-written
            // manifest exists but cannot be opened as a drawing.
            if (DrawingManifest.fromJson(runCatching { manifest.readText() }.getOrNull() ?: "") == null) {
                return@mapNotNull null
            }
            DrawingSummary(id = dir.name, lastModified = manifest.lastModified())
        }.sortedByDescending { it.lastModified }
    }

    /**
     * Removes every saved drawing. Used by "reset everything" in settings.
     *
     * Walks `root`, the store's own directory and the same field [list] walks.
     * There is no `dir` field on this class — each drawing's directory is
     * derived per id inside [save] and [load].
     */
    suspend fun deleteAll() = withContext(io) {
        root.listFiles()?.filter { it.isDirectory }?.forEach { it.deleteRecursively() }
        Unit
    }

    /**
     * Writes [drawing] to [target] as one flat PNG, for sharing or printing.
     *
     * This is the **only** place flattening is correct. The stored format keeps
     * the layers apart so a fill can never damage an outline; an export is a
     * picture for someone else to look at and is never loaded back as artwork.
     *
     * Composited onto white paper, at full resolution, in layer order — so the
     * LINE outline stays above the PAINT colour exactly as it does on screen.
     */
    suspend fun export(drawing: Drawing, target: File) = withContext(io) {
        target.parentFile?.mkdirs()

        val w = drawing.width
        val h = drawing.height
        val out = IntArray(w * h) { PAPER }
        val row = IntArray(w * h)

        for (layer in drawing.layers) {
            if (!layer.visible) continue
            layer.bitmap.getPixels(row, 0, w, 0, 0, w, h)
            val layerAlpha = layer.opacity.coerceIn(0f, 1f)
            for (i in row.indices) {
                val src = row[i]
                val a = (((src ushr 24) and 0xFF) * layerAlpha).toInt()
                if (a == 0) continue
                out[i] = if (a == 255) src else blend(src, out[i], a)
            }
        }

        val flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        flat.setPixels(out, 0, w, 0, 0, w, h)

        // Straight to the target rather than tmp-then-rename: an export is a
        // fresh artefact the user asked for, not a replacement for state the
        // app depends on. A half-written export is re-exportable; a half-written
        // drawing would be lost work.
        target.outputStream().use { stream ->
            if (!flat.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                error("PNG compression failed for the export")
            }
            stream.flush()
        }
    }

    /** The small flattened preview for [id], or null if absent or unreadable. */
    suspend fun loadThumbnail(id: String): Bitmap? = withContext(io) {
        val file = File(File(root, id), THUMB)
        if (!file.isFile) return@withContext null
        try {
            BitmapFactory.decodeFile(file.path)
        } catch (e: Exception) {
            // Same hazard as the layers: a truncated image can throw from
            // inside the decoder rather than returning null.
            Log.w(TAG, "thumbnail for '$id' is unreadable", e)
            null
        }
    }

    /**
     * Writes the flattened preview used by the gallery.
     *
     * Scaled from the live bitmaps rather than by re-decoding what was just
     * written — a tile must never cost two full-size PNG decodes. Composited
     * onto **white**, because the layers are transparent and a transparent
     * thumbnail is invisible against a light grid.
     *
     * This is the only place layers are flattened, and it is safe: the result
     * is a preview and is never loaded back as artwork.
     */
    private fun writeThumbnail(drawing: Drawing, dir: File): Pair<File, File> {
        val scale = minOf(
            THUMB_MAX_PX.toFloat() / drawing.width,
            THUMB_MAX_PX.toFloat() / drawing.height,
            1f,
        )
        val w = (drawing.width * scale).toInt().coerceAtLeast(1)
        val h = (drawing.height * scale).toInt().coerceAtLeast(1)

        // Composite in pixels rather than through Canvas.
        //
        // The Canvas route is a trap here: drawing a fully transparent layer
        // with a null paint REPLACED the destination instead of blending over
        // it, so painting the empty LINE layer wiped out the PAINT layer and
        // the paper, leaving a blank preview. Explicit source-over arithmetic
        // is unambiguous, testable, and cheap at preview size.
        // The paper of this drawing, with its rule: a cream, ruled page is cream and ruled in the gallery too.
        val out = drawing.pattern.pixels(w, h, drawing.paper)
        val row = IntArray(w * h)
        for (layer in drawing.layers) {
            if (!layer.visible) continue
            val scaled = Bitmap.createScaledBitmap(layer.bitmap, w, h, /* filter = */ true)
            scaled.getPixels(row, 0, w, 0, 0, w, h)
            val layerAlpha = layer.opacity.coerceIn(0f, 1f)
            for (i in row.indices) {
                val src = row[i]
                val a = (((src ushr 24) and 0xFF) * layerAlpha).toInt()
                if (a == 0) continue          // transparent: leave what is below
                if (a == 255) { out[i] = src; continue }
                out[i] = blend(src, out[i], a)
            }
        }

        val thumb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        thumb.setPixels(out, 0, w, 0, 0, w, h)

        val tmp = File(dir, "$THUMB$TMP")
        tmp.outputStream().use { stream ->
            if (!thumb.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                error("PNG compression failed for the thumbnail")
            }
            stream.syncToDisk()
        }
        // Nothing is recycled: createScaledBitmap returns the SOURCE itself
        // when no scaling is needed, so recycling "the scaled copy" would
        // destroy a live layer of the drawing being saved.
        return tmp to File(dir, THUMB)
    }

    /** Moves every staged file into place, in order. */
    private fun commitStaged(staged: List<Move>) {
        for ((tmp, target) in staged) {
            if (tmp == null) {
                target.delete() // nothing to move in: the file is to be gone
            } else if (!commitFile(tmp, target)) {
                target.delete()
                if (!commitFile(tmp, target)) error("could not commit ${target.name}")
            }
        }
    }

    /**
     * One step of a commit: [tmp] replaces [target], or, with no [tmp], [target]
     * is removed. Written to the journal as `tmp-name TAB target-name`, with `-`
     * for a removal.
     */
    private data class Move(val tmp: File?, val target: File)

    private fun publishJournal(dir: File, staged: List<Move>) {
        val tmp = File(dir, "$JOURNAL$TMP")
        tmp.writeDurably(staged.joinToString("\n") { (from, to) -> "${from?.name ?: "-"}\t${to.name}" })
        if (!tmp.renameTo(File(dir, JOURNAL))) error("could not publish the save journal")
        syncDirectory(dir)
    }

    /**
     * Finishes a save that was cut off after its journal was published: the temp
     * files named in it are complete (they were synced before the journal
     * existed), so moving the rest into place yields the new generation whole.
     * A temp file that is already gone was moved before the cut; a removal is
     * repeated, which does no harm.
     */
    private fun recoverInterruptedSave(dir: File) = synchronized(commitLock) {
        val journal = File(dir, JOURNAL)
        if (!journal.isFile) return@synchronized
        val moves = journal.readLines().mapNotNull { line ->
            line.split('\t').takeIf { it.size == 2 }?.let { (from, to) ->
                Move(if (from == "-") null else File(dir, from), File(dir, to))
            }
        }
        val remaining = moves.filter { (tmp, _) -> tmp == null || tmp.isFile }
        if (remaining.isNotEmpty()) Log.w(TAG, "finishing an interrupted save of '${dir.name}'")
        commitStaged(remaining)
        syncDirectory(dir)
        journal.delete()
        syncDirectory(dir)
    }

    /**
     * Makes the directory's own entries (a new file, a rename) durable. Best
     * effort: a file system that refuses to sync a directory keeps working, and
     * the file contents were synced on their own already.
     */
    private fun syncDirectory(dir: File) {
        try {
            FileChannel.open(dir.toPath(), StandardOpenOption.READ).use { it.force(true) }
        } catch (e: IOException) {
            Log.w(TAG, "could not sync directory ${dir.name}", e)
        }
    }

    /** Moves one staged file into place. Open so a test can cut a save short. */
    protected open fun commitFile(tmp: File, target: File): Boolean = tmp.renameTo(target)

    /**
     * Forces what was written onto the disk. A temp file is renamed into place
     * right after, and without this a power loss soon after the rename can leave
     * an empty file under the final name on some file systems: the old good copy
     * is gone and the new one has no content. A tablet whose battery dies in the
     * middle of a drawing is the normal case here, not a rare one.
     *
     * Only the files are synced, not the directory entry; a lost rename keeps the
     * previous complete version, which is the accepted outcome.
     */
    private fun java.io.FileOutputStream.syncToDisk() {
        flush()
        fd.sync()
    }

    private fun File.writeDurably(text: String) {
        outputStream().use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.syncToDisk()
        }
    }

    /** Source-over composite of [src] at alpha [a] onto opaque [dst]. */
    private fun blend(src: Int, dst: Int, a: Int): Int {
        val inv = 255 - a
        fun ch(shift: Int) =
            ((((src ushr shift) and 0xFF) * a + ((dst ushr shift) and 0xFF) * inv) / 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun manifestFile(id: String) = File(File(root, id), MANIFEST)

    companion object {
        private const val TAG = "DrawingStore"
        private const val MANIFEST = "manifest.json"
        private const val STROKES = "strokes.json"
        private const val JOURNAL = "save.journal"

        /**
         * Serialises the commit phase of every save with every recovery. One lock
         * for all drawings, because the phase is a handful of renames and it is
         * the same process that writes and reads; the slow work (encoding and
         * syncing the files) happens before it.
         */
        private val commitLock = Any()
        private const val PNG = ".png"
        private const val TMP = ".tmp"
        private const val THUMB = "thumb.png"

        /** Matches `USER.png` and `USER_2.png`, the files a user layer may be stored in. */
        private val USER_FILE = Regex("USER(_\\d+)?\\.png")

        /**
         * The file stem each layer is stored under, by position.
         *
         * The first layer of a role keeps the role's own name, which is what every
         * drawing saved before pro layers used, so none of them has to move; a
         * second and later layer of the same role gets `_<n>`. Save and load both
         * derive the names from the layer order, so they cannot disagree.
         */
        internal fun layerStems(roles: List<com.erdlabs.penpop.document.LayerRole>): List<String> {
            val seen = HashMap<com.erdlabs.penpop.document.LayerRole, Int>()
            return roles.map { role ->
                val n = (seen[role] ?: 0) + 1
                seen[role] = n
                if (n == 1) role.name else "${role.name}_$n"
            }
        }

        /** Longest edge of a gallery preview. */
        const val THUMB_MAX_PX = 256

        /**
         * Layers are transparent, so anything flattened out of them needs
         * paper underneath or it is invisible — a blank thumbnail on a light
         * grid, or an export that looks empty in a viewer.
         */
        private const val PAPER = 0xFFFFFFFF.toInt()

        private val idCounter = java.util.concurrent.atomic.AtomicLong(0)

        /**
         * A fresh drawing id, usable directly as a directory name.
         *
         * A bare timestamp is not enough: two drawings created within the same
         * millisecond would collide, and the second would silently overwrite
         * the first. The counter makes that impossible within a process, and
         * the timestamp keeps ids roughly ordered across restarts.
         */
        fun newId(): String = "d${System.currentTimeMillis()}-${idCounter.incrementAndGet()}"
    }
}
