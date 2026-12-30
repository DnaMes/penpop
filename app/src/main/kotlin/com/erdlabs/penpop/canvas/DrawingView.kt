// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.canvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.input.motionprediction.MotionEventPredictor
import android.widget.FrameLayout
import com.erdlabs.penpop.BuildConfig
import com.erdlabs.penpop.WindowSize
import com.erdlabs.penpop.document.DocumentOperationGate
import com.erdlabs.penpop.document.StrokeLog
import com.erdlabs.penpop.export.LineExport
import com.erdlabs.penpop.export.LineMode
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.Layer
import com.erdlabs.penpop.document.PaperPattern
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.document.history.History
import com.erdlabs.penpop.document.history.CompoundEdit
import com.erdlabs.penpop.document.history.HistoryEntries
import com.erdlabs.penpop.document.history.HistoryEntry
import com.erdlabs.penpop.document.history.StrokeLogClearEdit
import com.erdlabs.penpop.document.history.UndoableEdit
import com.erdlabs.penpop.fill.BucketFill
import com.erdlabs.penpop.fill.FillConfig
import com.erdlabs.penpop.fill.FillResult
import com.erdlabs.penpop.input.GestureSession
import com.erdlabs.penpop.input.InputRouter
import com.erdlabs.penpop.input.PointerKind
import com.erdlabs.penpop.canvas.reference.ReferenceFitMode
import com.erdlabs.penpop.canvas.reference.ReferenceImageHelper
import kotlin.math.abs
import com.erdlabs.penpop.tools.BucketTool
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.EraserTool
import com.erdlabs.penpop.tools.ColourSampler
import com.erdlabs.penpop.tools.SampledLayer
import com.erdlabs.penpop.tools.TextTool
import com.erdlabs.penpop.tools.RecolourResult
import com.erdlabs.penpop.tools.RecolourTool
import com.erdlabs.penpop.tools.ToolKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The drawing surface.
 *
 * The live (wet) stroke is drawn straight into [onDraw] by [WetStroke], as a
 * plain `Canvas.drawPath()` on this view. When a stroke finishes it is
 * composited into the LINE layer bitmap and the wet stroke is reset in the same
 * frame. See [WetStroke] for why this replaced androidx.ink.
 */
class DrawingView(context: Context) : FrameLayout(context) {

    /**
     * Converts dp to pixels for this screen.
     *
     * Every spatial default in this view goes through here. Hardcoded pixels
     * are calibrated to exactly one device and render at a different physical
     * size on any other — see [FillConfig.forDensity] for the same problem in
     * the fill parameters, where it is a correctness bug rather than a cosmetic
     * one.
     */
    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density

    /**
     * The document. Created lazily at the view's own size in [onSizeChanged],
     * so the canvas fills the screen exactly and the transform stays 1:1.
     *
     * A fixed portrait document was the original design and it was wrong: on
     * this landscape tablet a 1600x2560 page fitted to a 2560x1490 view used
     * only 36% of the width, leaving 814px of dead space on each side. Drawing
     * in those margins did nothing at all.
     */
    var drawing: Drawing = Drawing.createKidMode(FALLBACK_W, FALLBACK_H)
        set(value) {
            field = value
            // A drawing assigned from outside — a restored one — must not be
            // replaced by the blank view-sized document onSizeChanged creates
            // on first layout. Whichever arrives second would otherwise win,
            // which is a race between disk IO and measurement.
            drawingSizedToView = true
            activeLayer = null
            // The sharp render belongs to the old drawing; do not hold its memory.
            sharpJob?.cancel()
            sharpLine?.recycle()
            sharpLine = null
            // The paper belongs to the drawing, so opening an old picture puts
            // its own paper back rather than whatever the setting says today.
            paperColour = value.paper
            paperPattern = value.pattern
            patternGeometry = null
            updateTransform(width, height)
            invalidate()
        }

    /**
     * Backdrop between the paper and the view's edge, in dp (issue #42).
     * Settable so on-device tests that drive view coordinates as document
     * coordinates can ask for the 1:1 fit; the app never changes it.
     */
    var paperMarginDp: Float = PAPER_MARGIN_DP
        set(value) {
            field = value
            updateTransform(width, height)
        }

    /** True once [drawing] has been sized to the view rather than the fallback. */
    private var drawingSizedToView = false

    /**
     * The paper a drawing created from here starts on.
     *
     * Distinct from [paperColour], which is the paper of the drawing currently
     * open. The setting decides what a *new* picture gets; an existing one
     * keeps what it was made on. Held as a plain field rather than read from
     * preferences so the view stays free of storage.
     */
    var newDrawingPaper: Int = Drawing.DEFAULT_PAPER

    /** The printed rule a drawing created from here starts with; see [newDrawingPaper]. */
    var newDrawingPattern: PaperPattern = PaperPattern.NONE

    var brushColor: Int = 0xFF000000.toInt()
        set(value) {
            field = value
            if (vectorShape.isPlacing) {
                vectorShape.colour = value
                invalidate(vectorShape.bounds())
            }
        }

    /** Selected preset brush type. */
    var brushType: BrushType = BrushType.PEN
        set(value) {
            field = value
            if (vectorShape.isPlacing) {
                vectorShape.brushType = value
                invalidate(vectorShape.bounds())
            }
        }

    /** Brush opacity, 0.01..1.0. */
    var brushOpacity: Float = 1.0f
        set(value) {
            field = value
            if (vectorShape.isPlacing) {
                vectorShape.opacity = value
                invalidate(vectorShape.bounds())
            }
        }

    /**
     * When false, stroke width and opacity ignore reported stylus pressure.
     *
     * Per `docs/measurements/2026-08-20-stylus-probe.md`, the active stylus
     * on this device family reports 365 distinct pressure values with ample
     * range, so pressure dynamics work — this is a stylistic choice for the
     * child, not a workaround for missing hardware support, hence default on.
     */
    var pressureEnabled: Boolean = true

    /**
     * Brush width in pixels, resolved from [BRUSH_SIZE_DP] against this
     * screen's density.
     *
     * A raw pixel default draws a physically different line on every device —
     * 12 px is 0.95 mm at 320 dpi but 1.43 mm at 213 dpi.
     */
    var brushSize: Float = dp(BRUSH_SIZE_DP)
        set(value) {
            field = value
            if (vectorShape.isPlacing) {
                vectorShape.width = value
                invalidate(vectorShape.bounds())
            }
        }

    /** Which tool a touch drives. Stroke tools go to ink; BUCKET taps fill. */
    var tool: ToolKind = ToolKind.BRUSH
        set(value) {
            if (field != value) {
                commitPendingShape()
                field = value
            }
        }

    /** When true a brush stroke is drawn as a straight line; see [WetStroke]. */
    var straightLine: Boolean = false
        set(value) {
            field = value
            wetStroke.straightLine = value
        }

    /**
     * When true, a new shape catches on the ends and corners of what is already
     * drawn (issue #47), within [POINT_SNAP_RADIUS_DP]. Separate from
     * [snappingEnabled], the angle and ratio magnet.
     */
    var pointSnappingEnabled: Boolean = true

    /** When true, vector shapes snap to exact angles (0°, 45°, 90°) and aspect ratios (1:1). */
    var snappingEnabled: Boolean = true
        set(value) {
            field = value
            vectorShape.snappingEnabled = value
        }

    /**
     * The pro-mode layer that brush strokes and shapes are drawn into
     * (issue #37), or null for the normal behaviour: the LINE layer, with every
     * stroke recorded in the stroke log. A layer that is not in the current
     * drawing is ignored, so a stale selection can never draw into a layer that
     * was deleted or belongs to another drawing.
     */
    var activeLayer: Layer? = null

    /** Where a finished stroke or shape of [target] is dried, and whether the log may hear of it. */
    private fun dryTarget(target: Drawing, chosen: Layer?): Layer =
        chosen?.takeIf { it.role == LayerRole.USER && it in target.layers }
            ?: target.layerOf(LayerRole.LINE)

    // --- sharp zoom (#23 phase 4) ---
    //
    // The LINE layer is a bitmap at document resolution, so zoomed in it is
    // visibly stepped. Above SHARP_MIN_ZOOM the stroke log is replayed at screen
    // resolution into a view-sized bitmap and drawn instead. Nothing here runs
    // per frame: the replay happens once the view has been still for a moment,
    // off the main thread, and onDraw only draws one more bitmap. While the view
    // moves, and until the render lands, the ordinary layer bitmap is drawn, as
    // before. The fill and every other tool still work on the document-resolution
    // bitmap, so a fill gives the same result at any zoom.

    /** Switch for sharp zoom; off falls back to the layer bitmap at every scale. */
    var sharpZoomEnabled: Boolean = true
        set(value) {
            field = value
            scheduleSharp()
            invalidate()
        }

    private var sharpLine: Bitmap? = null
    private val sharpMatrix = Matrix()
    private var sharpRevision = -1
    private var sharpDrawing: Drawing? = null
    private var sharpJob: Job? = null

    /** What the last trust check said about which log; avoids replaying twice per stroke. */
    private var verdictDrawing: Drawing? = null
    private var verdictRevision = -1
    private var verdictTrusted = false

    /** True when a sharp render is on screen, for tests. */
    val isSharpLineActive: Boolean get() = sharpLine != null && sharpIsCurrent()

    private fun sharpIsCurrent(): Boolean =
        sharpDrawing === drawing &&
            sharpRevision == drawing.strokeLog.revision &&
            sharpMatrix == documentToView

    private fun notifyDrawingChanged() {
        scheduleSharp()
        onDrawingChanged?.invoke()
    }

    /** Brings the sharp render in line with the view, debounced. Cheap to call often. */
    private fun scheduleSharp() {
        sharpJob?.cancel()
        sharpJob = null
        if (!sharpZoomEnabled || viewport.userScale < SHARP_MIN_ZOOM || width <= 0 || height <= 0) {
            sharpLine?.recycle()
            sharpLine = null
            return
        }
        if (sharpLine != null && sharpIsCurrent()) return
        val target = drawing
        val matrix = Matrix(documentToView)
        val w = width
        val h = height
        sharpJob = viewScope.launch {
            delay(SHARP_DEBOUNCE_MS)
            val log = target.strokeLog
            val snapshot = documentOperations.run {
                withContext(Dispatchers.Default) {
                    SharpSnapshot(
                        log = StrokeLog(log.entries, log.complete),
                        revision = log.revision,
                        pixels = target.readPixels(target.layerOf(LayerRole.LINE)),
                    )
                }
            }
            // Once a log has been verified against its layer, entries added since
            // came from the live drawing path whose replay parity the tests pin,
            // so it stays trusted until it stops being complete or takes a patch
            // swap (RECOLOUR), which only the full check can judge. That keeps a
            // busy drawing from replaying twice per stroke.
            // ponytail: trust is carried forward, not re-proved per stroke; re-run
            // the full check on every revision if a LINE write ever bypasses the log.
            val carried = verdictDrawing === target && verdictTrusted && snapshot.log.complete &&
                snapshot.log.entries.none { it.kind == com.erdlabs.penpop.document.StrokeEntryKind.RECOLOUR }
            val trusted = if (carried || (verdictDrawing === target && verdictRevision == snapshot.revision)) {
                verdictTrusted || carried
            } else {
                withContext(Dispatchers.Default) {
                    LineExport.decide(snapshot.log, target.width, target.height, { snapshot.pixels }) ==
                        LineMode.VECTOR
                }.also {
                    verdictDrawing = target
                    verdictRevision = snapshot.revision
                    verdictTrusted = it
                }
            }
            if (!trusted) return@launch
            val rendered = withContext(Dispatchers.Default) {
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                try {
                    // Abandoned as soon as a newer job replaces this one, so a
                    // long replay never keeps running under the next stroke.
                    StrokeRecording.replayInto(
                        Layer(bitmap, LayerRole.LINE, "sharp"), snapshot.log, matrix,
                        cancelled = { !isActive },
                    )
                    bitmap
                } catch (e: Throwable) {
                    bitmap.recycle()
                    throw e
                }
            }
            // Still what was asked for? A stroke, an undo or a pinch since then
            // makes this one stale: drop it, a newer job is already queued.
            if (drawing === target && target.strokeLog.revision == snapshot.revision && documentToView == matrix) {
                sharpLine?.recycle()
                sharpLine = rendered
                sharpMatrix.set(matrix)
                sharpRevision = snapshot.revision
                sharpDrawing = target
                invalidate()
            } else {
                rendered.recycle()
            }
        }
    }

    private class SharpSnapshot(val log: StrokeLog, val revision: Int, val pixels: IntArray)

    /**
     * The points a new shape can catch on, in VIEW pixels: those of the log that
     * still have line work under them (a rubbed-out shape is still in the log),
     * mapped through the current transform.
     */
    private fun sharedVisibleTargets(): FloatArray {
        val line = drawing.layerOf(LayerRole.LINE).bitmap
        val inDoc = SnapTargets.visible(SnapTargets.of(drawing.strokeLog), INK_REACH_PX) { x, y ->
            x in 0 until line.width && y in 0 until line.height && (line.getPixel(x, y) ushr 24) > INK_ALPHA
        }
        documentToView.mapPoints(inDoc)
        return inDoc
    }

    /**
     * Mirror every freehand stroke across the vertical middle of the paper, so
     * half the effort makes a whole butterfly (issue #32). Brush strokes only:
     * shapes and the eraser are not mirrored.
     */
    var symmetryEnabled: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /**
     * Whether two fingers may zoom and pan the canvas.
     *
     * Off is a real choice, not a debug switch: a child who pinches by accident
     * cannot pinch his way back, and a picture stranded at 4x with the controls
     * off screen has trapped its user. Held here rather than read from
     * preferences so the view stays free of storage.
     */
    var zoomEnabled: Boolean = true

    /** Exposed for tests; the viewport itself stays private. */
    val viewportIsTransformed: Boolean get() = viewport.isTransformed

    /** Freehand stroke stabilization and tremor reduction strength (0.0 = off, 1.0 = maximum). */
    var stabilizationLevel: Float
        get() = wetStroke.stabilizationLevel
        set(value) {
            wetStroke.stabilizationLevel = value
        }

    /**
     * Invoked with the opaque ARGB colour under a tap of the eyedropper. The
     * caller decides what to do with it; the view never changes its own colour.
     */
    var onColourSampled: ((Int) -> Unit)? = null

    /** Reports what a recolour tap did, so the UI can say when it hit paper. */
    var onRecolourResult: ((RecolourResult) -> Unit)? = null

    /** Invoked when a fill is large enough to need confirmation. */
    var onFillNeedsConfirmation: ((FillResult.NeedsConfirmation) -> Unit)? = null

    /** Invoked when a large fill has been applied, so the UI can offer a prominent undo action. */
    var onLargeFillApplied: (() -> Unit)? = null

    /**
     * The bucket, with its gap-closing parameters rescaled to this screen.
     *
     * [FillConfig.KID_DEFAULT]'s gapSize and dilation are pixel counts measured
     * on a 320 dpi tablet. Used unscaled on a screen of a different density
     * they bridge a physically different gap, so an outline that fills cleanly
     * on one device can leak on another — the exact defect this app exists to
     * fix. The density comes from the real display metrics; tolerance is a
     * colour distance and stays untouched.
     */
    private val recolourTool = RecolourTool()

    private val bucketTool = BucketTool(
        BucketFill(FillConfig.forDensity(resources.displayMetrics.densityDpi.toFloat()))
    )

    /**
     * The eraser. Its [EraserTool.size] is set per gesture from [brushSize],
     * converted into document units, so the rubber is as wide on the paper as
     * the pen looks on the glass.
     */
    /** The document-to-view transform when the current stroke began; constant while it is drawn. */
    private val grainSnapshot = Matrix()

    /** The live stroke, drawn straight into [onDraw]; see [WetStroke]. */
    private val wetStroke = WetStroke()

    /** The mirror image of [wetStroke] while [symmetryEnabled]; empty otherwise. */
    private val mirrorStroke = WetStroke()

    /** View x of the paper's vertical middle, latched when a mirrored stroke starts. */
    private var mirrorAxisX = 0f

    private fun mirrorX(x: Float): Float = 2f * mirrorAxisX - x

    /**
     * Guesses where the pen will be one refresh from now, so the live tip can be
     * drawn there. Created lazily because it needs this view's display; null
     * `predict()` results (too few samples yet) simply mean no prediction.
     */
    private var predictor: MotionEventPredictor? = null

    private fun predictorOrNull(): MotionEventPredictor? {
        predictor?.let { return it }
        return runCatching { MotionEventPredictor.newInstance(this) }.getOrNull().also { predictor = it }
    }

    /** The live vector shape, drawn straight into [onDraw]; see [VectorShape]. */
    private val vectorShape = VectorShape()

    /** View-to-document transform latched when the current stroke began. */
    private val strokeTransform = Matrix()

    /** Which document the current stroke belongs to. */
    private var strokeDrawing: Drawing? = null

    /** Document generation the current stroke began in. */
    private var strokeGeneration = 0L

    /** Live feedback for the rubber; see [EraserPreview]. */
    private val eraserPreview = EraserPreview()

    private val eraserTool = EraserTool()
    private val eraserPath = Path()

    /**
     * The eraser's centreline as numbers. A Path cannot be read back, and the
     * stroke log needs the points; kept in step with [eraserPath] by
     * [eraserBegin], [eraserExtend] and [eraserDiscard].
     */
    private val eraserPoints = PointBuffer()

    private fun eraserBegin(x: Float, y: Float) {
        eraserPath.rewind()
        eraserPoints.clear()
        eraserPath.moveTo(x, y)
        eraserPoints.add(x, y)
    }

    private fun eraserExtend(x: Float, y: Float) {
        eraserPath.lineTo(x, y)
        eraserPoints.add(x, y)
    }

    private fun eraserDiscard() {
        eraserPath.rewind()
        eraserPoints.clear()
    }
    private val eraserPoint = FloatArray(2)

    /** True between an eraser ACTION_DOWN and its matching lift or cancel. */
    private var erasing = false

    /**
     * Predicts where the pen is heading, so the wet stroke can be drawn ahead
     * of the last delivered sample.
     *
     * Created lazily against this view because the predictor needs the view's
     * display refresh rate to know how far ahead to extrapolate — this tablet
     * runs at 90 Hz, so a frame of travel is 11.1 ms of pen movement.
     */



    private val viewScope = CoroutineScope(Dispatchers.Main.immediate)
    private val documentOperations = DocumentOperationGate()

    /**
     * True while a fill or its confirmation is pending; mutations are blocked.
     *
     * Deliberately not the same signal as [onFillInFlightChanged]. This stays
     * true across a pending confirmation — nothing may touch the document while
     * the child is being asked — whereas the callback reports whether *work* is
     * running, and a dialog awaiting an answer is not work. Setting this field
     * therefore never broadcasts on its own; [fillWorkRunning] does that.
     */
    private var fillInFlight = false

    /** Mirrors what [onFillInFlightChanged] last reported, so it never fires twice. */
    private var fillWorkRunning = false
        set(value) {
            if (field == value) return
            field = value
            onFillInFlightChanged?.invoke(value)
        }
    private var pendingFillConfirmation: FillResult.NeedsConfirmation? = null
    private var pendingFillGeneration = -1L

    /**
     * Invoked after anything changes the pixels — a dried stroke, a fill, an
     * undo or a redo. The autosave hangs off this; without it a change could
     * be made and never written.
     */
    var onDrawingChanged: (() -> Unit)? = null

    /**
     * Whether a resting hand is kept off the paper. See [PalmGuard]: a fingertip
     * still draws, which is why this can be on by default where the old
     * finger-blocking switch could not.
     */
    var palmRejection: Boolean
        get() = inputRouter.palmRejection
        set(value) {
            inputRouter.palmRejection = value
            if (!value) inputRouter.palmGuard.reset()
        }

    /** Adapts the canvas backdrop and boundary frame to dark or light UI theme. */
    var isDarkMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                framePaint.color = if (value) DARK_FRAME_COLOR else LIGHT_FRAME_COLOR
                invalidate()
            }
        }

    val history = History()

    private val inputRouter = InputRouter()
    private val drier = StrokeDrier()
    private val layerPaint = Paint()

    /** The dashed mirror axis shown while [symmetryEnabled]. */
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(24f, 16f), 0f)
    }

    /** Opaque paper under the layers. */
    private val paperPaint = Paint().apply {
        color = PAPER_COLOR
        style = Paint.Style.FILL
    }

    /**
     * The colour of the paper the drawing sits on.
     *
     * Three things have to agree on this, and they are easy to change apart:
     * the background painted here, the eraser — which rubs out by painting
     * paper colour rather than by clearing, see [EraserPreview] — and the
     * exporter, which composites onto its own opaque ground. A cream page
     * erased with white leaves white scars, and exports as a white picture.
     */
    var paperColour: Int = PAPER_COLOR
        set(value) {
            if (field == value) return
            field = value
            paperPaint.color = value
            invalidate()
        }

    /**
     * The printed rule of the open drawing (#48), drawn between the paper and
     * the layers. Set through [setPattern] to change an open drawing.
     */
    var paperPattern: PaperPattern = PaperPattern.NONE
        set(value) {
            if (field == value) return
            field = value
            patternGeometry = null
            invalidate()
        }

    /** The rule's numbers for the current drawing size; rebuilt when the pattern or the size changes. */
    private var patternGeometry: PaperPattern.Geometry? = null
    private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun drawRule(canvas: Canvas) {
        val geometry = patternGeometry
            ?: paperPattern.geometry(drawing.width, drawing.height).also { patternGeometry = it }
        PaperPattern.draw(canvas, geometry, paperColour, patternPaint)
    }

    /** Re-papers the open drawing and queues a save; the one entry for the settings screen. */
    fun setPattern(pattern: PaperPattern) {
        if (drawing.pattern == pattern) return
        drawing.pattern = pattern
        paperPattern = pattern
        notifyDrawingChanged()
    }

    /** Thin outline marking where the drawable area ends. */
    private val framePaint = Paint().apply {
        color = LIGHT_FRAME_COLOR
        style = Paint.Style.STROKE
        strokeWidth = dp(FRAME_WIDTH_DP)
        isAntiAlias = true
    }

    private val paperRect = RectF()

    /** Reused source/destination rect for the clipped layer blit in [onDraw]. */
    private val visibleSource = Rect()

    /** Reused scratch for mapping a document dirty rect into view space. */
    private val dirtyMapped = RectF()

    /** Reused scratch for the canvas clip queried in [onDraw]. */
    private val clipScratch = Rect()

    /**
     * Maps document pixels to view pixels: the document is a fixed
     * [Drawing.width] x [Drawing.height] regardless of how large the view is,
     * so it must be scaled to fit and centred.
     *
     * Applied at exactly two boundaries, the way Paintroid's `Perspective`
     * does it: on the Canvas in [onDraw], and — as its inverse — on incoming
     * touch coordinates. Everything in between works in document space.
     *
     * Getting only one half right is worse than getting neither: wet strokes
     * would be drawn in view space while the dried result lands in document
     * space, so the stroke visibly jumps at the moment the pen lifts.
     */
    private val documentToView = Matrix()
    private val viewToDocument = Matrix()

    /**
     * Fit-to-screen plus the user's pinch zoom; see [Viewport].
     *
     * The matrices above are rebuilt from this on every change, so there is
     * exactly one description of where the document sits and no way for the
     * drawing path and the touch path to disagree about it.
     */
    private val viewport = Viewport()

    /** Two-finger pinch state; see [handleViewportGesture]. */
    private val pinch = PinchTracker()

    /** True while two fingers are zooming rather than drawing. */
    private var viewportGestureActive = false

    /** True between the start and the end of a drawing gesture. */
    private var drawingGestureActive = false

    /** Reports zoom changes so the top bar can show the level and a reset. */
    var onViewportChanged: ((zoomPercent: Int, transformed: Boolean) -> Unit)? = null

    /**
     * Reports whether a drawing gesture is in progress, so the rail can move
     * out of the way and give the stroke the whole screen.
     */
    var onDrawingGestureChanged: ((active: Boolean) -> Unit)? = null

    /** Full-screen drawing: a pointer held still calls [onHold] instead of drawing. */
    var isFullScreen: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            updateTransform(width, height) // the backdrop margin goes, see there
        }

    /** Fires, in view coordinates, when a pointer was held still in full screen. */
    var onHold: ((viewX: Float, viewY: Float) -> Unit)? = null

    /**
     * Set once a pen was seen. From then on only the pen can call the palette: a
     * resting hand is a finger held still, and it would open it all the time.
     */
    private var penSeen = false
    private var holdX = 0f
    private var holdY = 0f
    private var holdSlop = 0f
    private val hold = Runnable {
        if (!gesture.isActive) return@Runnable
        commitPendingShape() // a placed shape being moved is work, not a stray mark
        discardActiveGesture()
        onHold?.invoke(holdX, holdY)
    }

    /**
     * True when the tool rail leaves the layout during a stroke, which makes
     * this view wider mid-stroke than it was before. A new document is then
     * sized for the wider case (see [onSizeChanged]). When the rail stays put
     * the view never changes width, and the document is sized to the view.
     */
    var menusResizeCanvas: Boolean = false

    /**
     * Fires while a bucket fill is running, so the screen can say so.
     *
     * A whole-canvas fill measures 1020 ms on the target tablet, and every
     * touch during it is dropped on the floor (see the early return in
     * onTouchEvent). Silence for a second reads as a freeze to a child, whose
     * response is to tap harder — which also does nothing.
     */
    var onFillInFlightChanged: ((active: Boolean) -> Unit)? = null

    /** Ink stroke currently owned by [gesture], when the latched mode is brush. */
    private data class StrokeContext(
        val drawing: Drawing,
        val history: History,
        val transform: Matrix,
        val generation: Long,
    )

    private var documentGeneration = 0L
    private val gesture = GestureSession()
    private val gestureViewToDocument = Matrix()
    private var gestureEraserSize = 0f

    init {
        setWillNotDraw(false)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(hold)
        // A view-sized bitmap (about 16 MB on the tablet) is not worth keeping for
        // a view nobody can see; it is rebuilt on the next zoom.
        sharpJob?.cancel()
        sharpLine?.recycle()
        sharpLine = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && !drawingSizedToView) {
            // Size a new document to the WIDEST this view will ever be, at the
            // height it actually has.
            //
            // Both halves matter, and getting either wrong leaves dead bands:
            //
            // - **Width** must come from the display, not the view. The tool
            //   rail is a sibling in the layout and slides away for the
            //   duration of a stroke, so the view is 252 px narrower than the
            //   screen at first layout. Baking that in makes paper that
            //   fit-to-view can never widen again, because the height already
            //   fills — the picture "cut off left and right".
            //
            // - **Height** must come from the VIEW, not the display. The top
            //   bar takes 165 px, so a document 1600 px tall on a 1435 px-tall
            //   viewport is fitted at 0.9 and its width shrinks with it,
            //   reintroducing the very bands the width fix removed.
            //
            // Together they make the document exactly the shape of the area it
            // is drawn into, so the fit scale is 1 and no band exists at all.
            drawing = Drawing.createKidMode(
                WindowSize.paperWidthPx(w, availableWidth(), menusResizeCanvas), h, newDrawingPaper, newDrawingPattern,
            )
            drawingSizedToView = true
        }
        updateTransform(w, h)
    }

    /**
     * The width this view can occupy once transient chrome is out of the way.
     *
     * Read from the window rather than the view: the rail is a sibling in the
     * layout, so while it is visible this view is simply smaller, and the
     * document must not inherit that temporary size.
     *
     * The *window* is the measure, not the display. The app no longer opts out
     * of the resizability restriction (issue #67), so it can run in split
     * screen, where the display is the whole tablet and the app has a third of
     * it. Paper sized for the display would leave dead bands at the sides.
     */
    private fun availableWidth(): Int = WindowSize.widthPx(resources)

    /**
     * Rebuilds the fit baseline for this view and document size, then rebuilds
     * the matrices from it.
     */
    private fun updateTransform(viewWidth: Int, viewHeight: Int) {
        if (viewWidth <= 0 || viewHeight <= 0) return
        viewport.setSizes(viewWidth, viewHeight, drawing.width, drawing.height, if (isFullScreen) 0f else dp(paperMarginDp))
        applyViewport()
    }

    /**
     * Rebuilds [documentToView] and its inverse from [viewport].
     *
     * The single place either matrix is written. Zoom, pan, reset, a rotation
     * and a document swap all funnel through here, so none of them can leave
     * the drawing path and the touch path describing different geometry — the
     * failure mode called out in [documentToView]'s own KDoc.
     */
    private fun applyViewport() {
        val t = viewport.transform
        documentToView.reset()
        documentToView.postScale(t.scale, t.scale)
        documentToView.postTranslate(t.offsetX, t.offsetY)

        if (!documentToView.invert(viewToDocument)) {
            // Only possible with a zero scale, which Viewport's own bounds and
            // CanvasTransform's require() both prevent.
            viewToDocument.reset()
        }
        onViewportChanged?.invoke(viewport.zoomPercent, viewport.isTransformed)
        scheduleSharp()

        // The wet stroke is collected and drawn in VIEW space, under the pen, and
        // converted to document space once, at dry time, in recordAndDry.
        // Converting it earlier as well would apply the transform twice and put
        // the stroke far from the pen.
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(if (isDarkMode) DARK_BACKDROP_COLOR else LIGHT_BACKDROP_COLOR)
        canvas.save()
        canvas.concat(documentToView)

        // Opaque paper first. Layers are transparent, so without this the
        // drawable area has no visible boundary at all and a child cannot tell
        // where the paper ends — the reported "cut off at the edges".
        paperRect.set(0f, 0f, drawing.width.toFloat(), drawing.height.toFloat())
        canvas.drawRect(paperRect, paperPaint)
        if (paperPattern != PaperPattern.NONE) drawRule(canvas)

        // Draw only the part of each layer the Canvas will actually keep.
        //
        // `drawBitmap(bitmap, 0f, 0f, paint)` hands the renderer the WHOLE
        // layer. At the Lenovo's document size that is 2308x1600 ARGB_8888 —
        // about 15 MB — twice over, for PAINT and LINE, whether one pixel
        // changed or all of them.
        //
        // This matters far more now than it did under androidx.ink. Ink drew
        // the live stroke on its own front-buffered surface, so onDraw ran only
        // a handful of times per stroke; the wet stroke now goes through here,
        // so this runs on EVERY frame of every stroke. The dirty rectangles
        // passed to invalidate() in handleBrushEvent are what keep the blit
        // proportional to the stroke rather than to the screen.
        //
        // canvas.getClipBounds(), NOT the View's own `clipBounds` property:
        // the View property describes an optional clip set on the view and is
        // null unless one was assigned, which threw an NPE on the first frame.
        // The Canvas method fills the rect with the region the renderer will
        // actually keep and reports false when that is empty. The clip is in
        // DOCUMENT space here, because the canvas already has documentToView
        // concatenated.
        val hasClip = canvas.getClipBounds(clipScratch)

        // While the rubber is down, the artwork goes on its own offscreen
        // layer so the preview's DST_OUT clears the drawing and nothing else.
        // Without the layer it would punch through the paper and the frame too
        // — and on a canvas with no alpha to erase, DST_OUT paints BLACK, which
        // is exactly what a first attempt at this produced.
        for (layer in drawing.layers) {
            if (!layer.visible) continue
            layerPaint.alpha = (layer.opacity * 255).toInt()

            // Zoomed in, the lines come from the stroke log rendered at screen
            // resolution, drawn in VIEW space (undoing the document transform
            // for this one bitmap). A single drawBitmap, like any other layer.
            if (layer.role == LayerRole.LINE) {
                val sharp = sharpLine
                if (sharp != null && sharpIsCurrent()) {
                    canvas.save()
                    canvas.concat(viewToDocument)
                    canvas.drawBitmap(sharp, 0f, 0f, layerPaint)
                    canvas.restore()
                    continue
                }
            }

            if (hasClip && clampToLayer(clipScratch, layer, visibleSource)) {
                canvas.drawBitmap(layer.bitmap, visibleSource, visibleSource, layerPaint)
            } else {
                canvas.drawBitmap(layer.bitmap, 0f, 0f, layerPaint)
            }
        }

        // The rubber's live track, in document space so it composites under the
        // same transform as the layers. It paints the paper colour rather than
        // clearing, which cannot degrade into a black stroke; see
        // [EraserPreview.paperColour].
        eraserPreview.drawInto(canvas)

        canvas.restore()

        // The live stroke, in VIEW space and on top of everything.
        //
        // Deliberately outside the documentToView transform: it is collected in
        // view coordinates and converted once, at dry time. Transforming it
        // here as well would apply the mapping twice and put the line far from
        // the pen — the bug that the ink path documented and this inherits the
        // lesson from.
        wetStroke.drawInto(canvas)
        mirrorStroke.drawInto(canvas)
        vectorShape.drawInto(canvas)
        canvas.save()
        canvas.concat(documentToView)

        // Visible page edge, the way Paintroid outlines its canvas
        // (DrawingSurface.drawBackground). Marks the boundary explicitly rather
        // than leaving the user to discover it by drawing into dead space.
        canvas.drawRect(paperRect, framePaint)
        if (symmetryEnabled && tool == ToolKind.BRUSH) {
            // The line the picture is mirrored across, so a child can see where
            // the other half will appear. Drawn in document space like the
            // frame, with its width kept constant on screen.
            axisPaint.strokeWidth = dp(2f) / viewport.transform.scale
            axisPaint.color = framePaint.color
            val x = drawing.width / 2f
            canvas.drawLine(x, 0f, x, drawing.height.toFloat(), axisPaint)
        }
        canvas.restore()
    }

    /**
     * Repaints only [documentRect], or everything when it is null.
     *
     * The rectangle arrives in DOCUMENT space and has to be mapped through
     * [documentToView] before [invalidate] will accept it: the view is not
     * necessarily 1:1 with the document, and invalidating the document
     * coordinates directly would repaint the wrong strip of screen.
     *
     * Padded by two pixels after mapping, because the transform can place an
     * edge mid-pixel and the frame outline is stroked, not filled.
     */
    private fun invalidateDocumentRect(documentRect: Rect?) {
        if (documentRect == null || documentRect.isEmpty) {
            invalidate()
            return
        }
        dirtyMapped.set(documentRect)
        documentToView.mapRect(dirtyMapped)
        invalidate(
            (dirtyMapped.left - 2).toInt(),
            (dirtyMapped.top - 2).toInt(),
            (dirtyMapped.right + 2).toInt() + 1,
            (dirtyMapped.bottom + 2).toInt() + 1,
        )
    }

    /**
     * Narrows [clip] to the part of [layer] that exists, into [out].
     *
     * Returns false when the clip covers the layer anyway, or is degenerate, or
     * misses it entirely — in those cases the caller draws the layer whole,
     * which is both correct and no slower than the clipped path would be.
     *
     * One pixel of slack on each side: the clip arrives from a transformed
     * canvas, so its edges can land mid-pixel, and rounding inward would leave
     * a hairline of stale content along the edge of the redrawn area.
     */
    private fun clampToLayer(clip: Rect, layer: Layer, out: Rect): Boolean {
        if (clip.isEmpty) return false
        out.set(
            (clip.left - 1).coerceAtLeast(0),
            (clip.top - 1).coerceAtLeast(0),
            (clip.right + 1).coerceAtMost(layer.width),
            (clip.bottom + 1).coerceAtMost(layer.height),
        )
        if (out.isEmpty) return false
        // Covering the whole layer: the plain call avoids the extra rect maths
        // for no benefit.
        return !(out.left == 0 && out.top == 0 &&
            out.right == layer.width && out.bottom == layer.height)
    }

    /**
     * Hover, so the guard knows the pen is in range before it touches.
     *
     * The active stylus on the target tablet reports hover enter and exit
     * reliably — 50 and 67 events in two measured scenarios — which is what
     * makes "a finger while the pen is near is a palm" answerable at all. A
     * device that reports no hover simply never sets the flag, and the size
     * rule carries the whole load there.
     */
    override fun onHoverEvent(event: MotionEvent): Boolean {
        inputRouter.onStylusHover(event)
        if (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) penSeen = true
        return super.onHoverEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        // Anything but a move ends the wait, before every early return below.
        if (action != MotionEvent.ACTION_MOVE) removeCallbacks(hold)
        if (fillInFlight) return true

        val actionIndex = event.actionIndex

        // The guard sees every sample, including those of a gesture already
        // under way: a hand that settles past the threshold mid-stroke has to
        // be caught then, not only when it first touched down. If the pointer
        // driving the current gesture turns out to be a palm, the gesture is
        // cancelled, which discards the wet stroke without drying it — no mark,
        // no undo entry.
        if (gesture.isActive && inputRouter.shouldIgnore(event, actionIndex)) {
            if (gesture.ownsPointer(event, actionIndex)) {
                cancelGesture(event)
            }
            return true
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            inputRouter.onPointerUp(event, actionIndex)
        }

        // Two fingers zoom and pan; anything else draws. Checked before the
        // drawing path so a second finger takes the gesture over rather than
        // being mistaken for a stroke.
        if (handleViewportGesture(event)) return true

        // Batched samples count too: a quick stroke can end where it began.
        if (action == MotionEvent.ACTION_MOVE) {
            fun left(x: Float, y: Float) = kotlin.math.hypot(x - holdX, y - holdY) > holdSlop
            if (left(event.x, event.y) ||
                (0 until event.historySize).any { left(event.getHistoricalX(it), event.getHistoricalY(it)) }
            ) {
                removeCallbacks(hold)
            }
        }

        if (action == MotionEvent.ACTION_DOWN) {
            if (inputRouter.shouldIgnore(event, actionIndex)) return false

            // Ask the input system to stop batching for the duration of the
            // gesture, and latch both its mode and owning pointer now. The
            // rail can change [tool] while the pointer is down, and pointer
            // indices can change when another pointer joins or leaves.
            requestUnbufferedDispatch(event)

            val pointerId = event.getPointerId(actionIndex)
            val kind = inputRouter.samplesFrom(event, actionIndex).last().kind
            gesture.begin(tool, kind, pointerId)
            val isPen = kind == PointerKind.STYLUS || kind == PointerKind.ERASER
            if (isPen) penSeen = true
            if (isFullScreen && (isPen || !penSeen)) {
                holdX = event.x
                holdY = event.y
                // Tighter for the pen, so a small detail drawn slowly stays a drawing.
                holdSlop = if (isPen) dp(4f) else ViewConfiguration.get(context).scaledTouchSlop.toFloat()
                postDelayed(hold, HOLD_MS)
            }
            gestureViewToDocument.set(viewToDocument)
            gestureEraserSize = brushSize * gestureViewToDocument.mapRadius(1f)
            // The rail hides for the duration, handing the stroke the whole
            // screen. A bucket tap latches a gesture too, and hiding the rail
            // for the instant of a tap would only make it flicker.
            if (gesture.mode != ToolKind.BUCKET && gesture.mode != ToolKind.EYEDROPPER &&
                gesture.mode != ToolKind.RECOLOUR && gesture.mode != ToolKind.TEXT
            ) {
                reportDrawingGesture(true)
            }
        } else if (!gesture.isActive) {
            // A pointer that remains after the owner lifted must not start a
            // second gesture: it has no ACTION_DOWN of its own.
            return true
        }

        // Cancellation must be handled before any tool-specific branch. In
        // particular, a bucket event must not hide the cancellation of an
        // eraser that was active when the OS withdrew the gesture.
        if (inputRouter.isCanceled(event, actionIndex)) {
            if (gesture.isOwnerEnd(event)) cancelGesture(event)
            return true
        }

        when (gesture.mode) {
            ToolKind.BUCKET -> handleBucketEvent(event)
            ToolKind.EYEDROPPER -> handleEyedropperEvent(event)
            ToolKind.RECOLOUR -> handleRecolourEvent(event)
            ToolKind.ERASER -> handleEraserEvent(event)
            ToolKind.BRUSH -> handleBrushEvent(event)
            ToolKind.LINE, ToolKind.RECTANGLE, ToolKind.CIRCLE, ToolKind.TRIANGLE -> handleShapeEvent(event)
            ToolKind.TEXT -> handleTextEvent(event)
            null -> Unit
        }
        return true
    }

    /**
     * Runs the two-finger zoom, and reports whether it consumed the event.
     *
     * ## Why two fingers, and why the stroke is thrown away
     *
     * The stylus reports as `TOOL_TYPE_STYLUS` on its own device node, so pen
     * and finger are already distinguishable — but a child does not always have
     * the pen, and one finger has to keep drawing. Two fingers is therefore the
     * zoom, which is the tablet convention anyway.
     *
     * When the second finger lands there is usually a wet stroke in progress
     * from the first. It is **cancelled, not dried**: the child meant to zoom,
     * and drying would leave a stray mark on the paper every single time they
     * did. Cancelling is the same path a palm rejection takes, so it already
     * leaves no history entry.
     *
     * ## Why the fill needs nothing here
     *
     * [FillConfig] is calibrated in DOCUMENT pixels and must not shift with
     * zoom. It does not: [fillAt] converts through [viewToDocument] and hands
     * [BucketTool] document coordinates with [CanvasTransform.IDENTITY], so the
     * bucket never sees the view scale at all. `ViewportTest` pins this.
     */
    private fun handleViewportGesture(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (!zoomEnabled) return false
                if (event.pointerCount < 2 || viewportGestureActive) return viewportGestureActive
                // Abandon whatever the first finger was drawing. The child is
                // zooming, and a dried stroke here is an unwanted mark.
                discardActiveGesture()

                viewportGestureActive = true
                pinch.begin(
                    idA = event.getPointerId(0),
                    ax = event.getX(0),
                    ay = event.getY(0),
                    idB = event.getPointerId(1),
                    bx = event.getX(1),
                    by = event.getY(1),
                )
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!viewportGestureActive) return false
                val (a, b) = pinch.pointerIds ?: return true
                val ia = event.findPointerIndex(a)
                val ib = event.findPointerIndex(b)
                // A tracked finger has gone; wait for its UP to end the gesture
                // rather than re-anchoring onto whatever else is on the glass.
                if (ia < 0 || ib < 0) return true

                val step = pinch.update(
                    event.getX(ia), event.getY(ia),
                    event.getX(ib), event.getY(ib),
                ) ?: return true

                viewport.pinch(
                    scaleFactor = step.scaleFactor,
                    focusX = step.focusX,
                    focusY = step.focusY,
                    panX = step.panX,
                    panY = step.panY,
                )
                applyViewport()
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (!viewportGestureActive) return false
                val lifted = event.getPointerId(event.actionIndex)
                val (a, b) = pinch.pointerIds ?: return true
                // Only the loss of a TRACKED finger ends the zoom. A resting
                // palm lifting must not.
                if (lifted == a || lifted == b) endViewportGesture()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!viewportGestureActive) return false
                endViewportGesture()
                return true
            }
        }
        return viewportGestureActive
    }

    /**
     * Ends the zoom and swallows the fingers still on the glass.
     *
     * [GestureSession] is left cleared on purpose, so the remaining finger
     * cannot begin a stroke without an ACTION_DOWN of its own — the same rule
     * that already stops a second pointer from starting a second gesture.
     */
    private fun endViewportGesture() {
        viewportGestureActive = false
        pinch.clear()
    }

    /** Throws away a wet stroke or rubber track without recording anything. */
    private fun discardActiveGesture() {
        wetStroke.reset()
        mirrorStroke.reset()
        isTranslatingShape = false
        vectorShape.reset()
        eraserPreview.reset()
        eraserDiscard()
        erasing = false
        gesture.clear()
        reportDrawingGesture(false)
        invalidate()
    }

    /** Tells the UI whether a stroke is in progress, on change only. */
    private fun reportDrawingGesture(active: Boolean) {
        if (drawingGestureActive == active) return
        drawingGestureActive = active
        onDrawingGestureChanged?.invoke(active)
    }

    /** Resets the view to fit the whole drawing on screen. */
    fun resetZoom() {
        viewport.reset()
        applyViewport()
        invalidate()
    }

    /** Like the bucket, the eyedropper acts once, when the owning pointer lifts. */
    private fun handleEyedropperEvent(event: MotionEvent) {
        if (!gesture.isOwnerEnd(event)) return
        val ownerIndex = gesture.ownerIndex(event)
        if (ownerIndex < 0) return

        sampleColourAt(event.getX(ownerIndex), event.getY(ownerIndex))
        gesture.clear()
        reportDrawingGesture(false)
    }

    private fun handleRecolourEvent(event: MotionEvent) {
        if (!gesture.isOwnerEnd(event)) return
        val ownerIndex = gesture.ownerIndex(event)
        if (ownerIndex < 0) return

        recolourAt(event.getX(ownerIndex), event.getY(ownerIndex))
        gesture.clear()
        reportDrawingGesture(false)
    }

    /**
     * Swaps the colour under a tap for the one currently selected.
     *
     * Runs off the main thread and behind [documentOperations] for the same
     * reason a fill does: it rewrites a whole layer, and erase, undo and stroke
     * drying must not observe it half applied. It reuses the fill's
     * in-flight flag so the two cannot run at once over the same pixels.
     */
    private fun recolourAt(viewX: Float, viewY: Float) {
        if (fillInFlight) return
        val point = floatArrayOf(viewX, viewY)
        viewToDocument.mapPoints(point)
        val docX = point[0].toInt()
        val docY = point[1].toInt()
        fillInFlight = true
        fillWorkRunning = true
        viewScope.launch {
            try {
                val result = documentOperations.run {
                    recolourTool.applyAt(
                        drawing = drawing,
                        docX = docX,
                        docY = docY,
                        replacementArgb = brushColor,
                        history = history,
                        log = drawing.strokeLog,
                    )
                }
                if (result is RecolourResult.Recoloured) {
                    invalidate()
                    notifyDrawingChanged()
                }
                onRecolourResult?.invoke(result)
            } finally {
                fillInFlight = false
                fillWorkRunning = false
            }
        }
    }

    /**
     * Reads the colour a person sees at a point given in VIEW coordinates.
     *
     * Composites paper and every visible layer the way [onDraw] stacks them, via
     * [ColourSampler], so a tap on an outline picks the outline's colour rather
     * than the paper behind it. A tap outside the paper does nothing.
     */
    private fun sampleColourAt(viewX: Float, viewY: Float) {
        val point = floatArrayOf(viewX, viewY)
        viewToDocument.mapPoints(point)
        val x = point[0].toInt()
        val y = point[1].toInt()
        if (point[0] < 0f || point[1] < 0f || x >= drawing.width || y >= drawing.height) return

        val layers = drawing.layers.map { layer ->
            SampledLayer(layer.bitmap.getPixel(x, y), layer.opacity, layer.visible)
        }
        onColourSampled?.invoke(ColourSampler.sample(drawing.paper, layers))
    }

    /**
     * Where the child tapped to start (or move) a word. Reported on lift, like
     * the bucket and the eyedropper, in VIEW coordinates: the typing field is a
     * Compose overlay positioned in the same space, so what is seen while typing
     * is where the word lands.
     */
    var onTextTap: ((viewX: Float, viewY: Float) -> Unit)? = null

    private fun handleTextEvent(event: MotionEvent) {
        if (!gesture.isOwnerEnd(event)) return
        val ownerIndex = gesture.ownerIndex(event)
        if (ownerIndex < 0) return

        onTextTap?.invoke(event.getX(ownerIndex), event.getY(ownerIndex))
        gesture.clear()
        reportDrawingGesture(false)
    }

    /**
     * Draws [text] into the picture with its left baseline at the VIEW point
     * ([viewX], [viewY]), [sizeDp] tall on screen.
     *
     * The view-to-document conversion goes through [viewToDocument], the matrix
     * every other tool uses, so the word lands where the field was. The size is
     * converted the same way, so a zoomed-in word is drawn at the size it was
     * seen at. Held behind [documentOperations] like a fill, so undo, erase and
     * drying cannot observe it half-applied.
     */
    fun commitText(text: String, viewX: Float, viewY: Float, sizeDp: Float, colourArgb: Int) {
        if (text.isBlank()) return
        val point = floatArrayOf(viewX, viewY)
        viewToDocument.mapPoints(point)
        val docSize = sizeDp * resources.displayMetrics.density * viewToDocument.mapRadius(1f)
        val target = drawing
        val generation = documentGeneration
        viewScope.launch {
            documentOperations.run {
                if (generation != documentGeneration) return@run
                val touched = TextTool.applyAt(target, point[0], point[1], text, docSize, colourArgb, history)
                if (touched != null) {
                    invalidateDocumentRect(touched)
                    notifyDrawingChanged()
                }
            }
        }
    }

    private fun handleBucketEvent(event: MotionEvent) {
        if (!gesture.isOwnerEnd(event)) return
        val ownerIndex = gesture.ownerIndex(event)
        if (ownerIndex < 0) return

        fillAt(event.getX(ownerIndex), event.getY(ownerIndex))
        gesture.clear()
        reportDrawingGesture(false)
    }

    /**
     * Collects the live stroke as a [WetStroke] and dries it on lift.
     *
     * androidx.ink used to own this: `inkView.startStroke` / `addToStroke` /
     * `finishStroke`, with a predicted MotionEvent fed in alongside. It was
     * replaced because it visibly trailed the pen on this tablet. Measured with
     * the same synthetic swipe through both apps:
     *
     *     Fossify Paint   364 frames, 0 % janky, 5 ms median
     *     PenPop (ink)      7 frames, 43 % janky, 22 ms median
     *
     * Ink was not dropping input — the stylus delivered 268 Hz and ink rendered
     * 265 Hz of it — so the loss was inside its front-buffered compositing,
     * which an app cannot reach. See [WetStroke] for the full record.
     */
    private fun handleBrushEvent(event: MotionEvent) {
        val ownerIndex = gesture.ownerIndex(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (ownerIndex < 0) return
                // Latch the transform and the document the stroke belongs to,
                // so a gallery switch mid-stroke cannot dry it onto the wrong
                // drawing. Same reason the ink path latched them.
                strokeTransform.set(gestureViewToDocument)
                strokeDrawing = drawing
                strokeGeneration = documentGeneration

                // The grain of pencil and charcoal is anchored to the paper: the
                // live stroke is drawn in view space, so it needs the transform.
                grainSnapshot.set(documentToView)
                wetStroke.grainToView = grainSnapshot
                wetStroke.colour = brushColor
                wetStroke.width = brushSize
                wetStroke.brushType = brushType
                wetStroke.opacity = brushOpacity
                wetStroke.straightLine = straightLine
                wetStroke.pressureEnabled = pressureEnabled
                wetStroke.chunked = true
                val pressure = event.getPressure(ownerIndex)
                wetStroke.start(event.getX(ownerIndex), event.getY(ownerIndex), pressure)
                if (symmetryEnabled) {
                    val axis = floatArrayOf(drawing.width / 2f, 0f)
                    documentToView.mapPoints(axis)
                    mirrorAxisX = axis[0]
                    mirrorStroke.grainToView = grainSnapshot
                    mirrorStroke.colour = brushColor
                    mirrorStroke.width = brushSize
                    mirrorStroke.brushType = brushType
                    mirrorStroke.opacity = brushOpacity
                    mirrorStroke.straightLine = straightLine
                    mirrorStroke.pressureEnabled = pressureEnabled
                    mirrorStroke.stabilizationLevel = wetStroke.stabilizationLevel
                    mirrorStroke.chunked = true
                    mirrorStroke.start(mirrorX(event.getX(ownerIndex)), event.getY(ownerIndex), pressure)
                    invalidate(mirrorStroke.takeDirty())
                }
                predictorOrNull()?.record(event)
                invalidate(wetStroke.takeDirty())
            }
            MotionEvent.ACTION_MOVE -> {
                if (ownerIndex < 0 || wetStroke.isEmpty) return
                // Every batched sample, not just the current position. The
                // digitiser reports faster than the display refreshes — 268 Hz
                // against 90 Hz here — so reading only event.x/y would discard
                // most of a fast stroke and leave it visibly polygonal.
                for (h in 0 until event.historySize) {
                    val hp = event.getHistoricalPressure(ownerIndex, h)
                    wetStroke.moveTo(
                        event.getHistoricalX(ownerIndex, h),
                        event.getHistoricalY(ownerIndex, h),
                        hp,
                    )
                    if (!mirrorStroke.isEmpty) {
                        mirrorStroke.moveTo(mirrorX(event.getHistoricalX(ownerIndex, h)), event.getHistoricalY(ownerIndex, h), hp)
                    }
                }
                val pressure = event.getPressure(ownerIndex)
                wetStroke.moveTo(event.getX(ownerIndex), event.getY(ownerIndex), pressure)
                if (!mirrorStroke.isEmpty) {
                    mirrorStroke.moveTo(mirrorX(event.getX(ownerIndex)), event.getY(ownerIndex), pressure)
                }

                // Draw the tip where the pen is about to be. The prediction
                // is never committed; a wrong guess is gone next frame.
                val predicting = predictorOrNull()
                predicting?.record(event)
                val ahead = predicting?.predict()
                if (ahead != null) {
                    val last = ahead.pointerCount - 1
                    if (last >= 0) {
                        wetStroke.predictTo(ahead.getX(last), ahead.getY(last), ahead.getPressure(last))
                        if (!mirrorStroke.isEmpty) {
                            mirrorStroke.predictTo(mirrorX(ahead.getX(last)), ahead.getY(last), ahead.getPressure(last))
                        }
                    } else {
                        wetStroke.clearPrediction()
                        mirrorStroke.clearPrediction()
                    }
                } else {
                    wetStroke.clearPrediction()
                    mirrorStroke.clearPrediction()
                }

                // Repaint only what changed: the newly committed segments and
                // the tail, old position and new. Not the whole stroke — that
                // cost grew with its length.
                invalidate(wetStroke.takeDirty())
                if (!mirrorStroke.isEmpty) invalidate(mirrorStroke.takeDirty())
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (!gesture.isOwnerEnd(event)) return
                wetStroke.clearPrediction()
                mirrorStroke.clearPrediction()
                predictor?.record(event)
                if (ownerIndex >= 0 && !wetStroke.isEmpty) {
                    val pressure = event.getPressure(ownerIndex)
                    wetStroke.finish(event.getX(ownerIndex), event.getY(ownerIndex), pressure)
                    if (!mirrorStroke.isEmpty) {
                        mirrorStroke.finish(mirrorX(event.getX(ownerIndex)), event.getY(ownerIndex), pressure)
                    }
                }
                // Repaint where the predicted tip was, or a stub of it stays on
                // screen after the pen has lifted somewhere else.
                invalidate(wetStroke.takeDirty())
                if (!mirrorStroke.isEmpty) invalidate(mirrorStroke.takeDirty())
                dryWetStroke()
                gesture.clear()
                reportDrawingGesture(false)
            }
        }
    }

    private var isTranslatingShape = false
    private var shapeDragLastX = 0f
    private var shapeDragLastY = 0f

    /**
     * Commits and dries any shape currently in the interactive placement phase.
     * Returns true if a shape was committed, false if none was pending.
     */
    fun commitPendingShape(): Boolean {
        if (!vectorShape.isEmpty && vectorShape.isPlacing) {
            dryVectorShape()
            return true
        }
        return false
    }

    private fun handleShapeEvent(event: MotionEvent) {
        val ownerIndex = gesture.ownerIndex(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (ownerIndex < 0) return
                val downX = event.getX(ownerIndex)
                val downY = event.getY(ownerIndex)

                if (vectorShape.isPlacing) {
                    if (vectorShape.hitTestConfirm(downX, downY)) {
                        commitPendingShape()
                        gesture.clear()
                        reportDrawingGesture(false)
                        return
                    }
                    if (vectorShape.hitTestDiscard(downX, downY)) {
                        val dirty = Rect(vectorShape.bounds())
                        vectorShape.reset()
                        invalidate(dirty)
                        gesture.clear()
                        reportDrawingGesture(false)
                        return
                    }
                    if (vectorShape.hitTest(downX, downY, dp(16f))) {
                        isTranslatingShape = true
                        shapeDragLastX = downX
                        shapeDragLastY = downY
                        reportDrawingGesture(true)
                        return
                    }
                    // Outside tap: commit the existing placing shape before starting the next one.
                    commitPendingShape()
                }

                strokeTransform.set(gestureViewToDocument)
                strokeDrawing = drawing
                strokeGeneration = documentGeneration

                grainSnapshot.set(documentToView)
                vectorShape.grainToView = grainSnapshot
                vectorShape.shapeType = when (gesture.mode) {
                    ToolKind.LINE -> ShapeType.LINE
                    ToolKind.RECTANGLE -> ShapeType.RECTANGLE
                    ToolKind.CIRCLE -> ShapeType.CIRCLE
                    ToolKind.TRIANGLE -> ShapeType.TRIANGLE
                    else -> ShapeType.LINE
                }
                vectorShape.snappingEnabled = snappingEnabled
                // Points of what is already drawn, in view pixels, fixed for this
                // gesture; the radius is in dp so zoom does not change what "near" is.
                vectorShape.pointSnapEnabled = pointSnappingEnabled
                vectorShape.pointRadius = dp(POINT_SNAP_RADIUS_DP)
                vectorShape.pointTargets = if (pointSnappingEnabled) {
                    sharedVisibleTargets()
                } else {
                    SnapTargets.NONE
                }
                vectorShape.buttonRadius = dp(24f)
                vectorShape.viewWidth = width.toFloat()
                vectorShape.viewHeight = height.toFloat()
                vectorShape.colour = brushColor
                vectorShape.width = brushSize
                vectorShape.brushType = brushType
                vectorShape.opacity = brushOpacity
                vectorShape.start(downX, downY)
                invalidate(vectorShape.bounds())
            }
            MotionEvent.ACTION_MOVE -> {
                if (ownerIndex < 0) return
                val curX = event.getX(ownerIndex)
                val curY = event.getY(ownerIndex)
                if (isTranslatingShape) {
                    val dx = curX - shapeDragLastX
                    val dy = curY - shapeDragLastY
                    shapeDragLastX = curX
                    shapeDragLastY = curY
                    val dirty = Rect(vectorShape.bounds())
                    vectorShape.translate(dx, dy)
                    dirty.union(vectorShape.bounds())
                    invalidate(dirty)
                    return
                }
                if (vectorShape.isEmpty) return
                val dirtyBefore = Rect(vectorShape.bounds())
                vectorShape.moveTo(curX, curY)
                dirtyBefore.union(vectorShape.bounds())
                invalidate(dirtyBefore)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (!gesture.isOwnerEnd(event)) return
                if (isTranslatingShape) {
                    isTranslatingShape = false
                    gesture.clear()
                    reportDrawingGesture(false)
                    return
                }
                if (ownerIndex >= 0 && !vectorShape.isEmpty) {
                    vectorShape.moveTo(event.getX(ownerIndex), event.getY(ownerIndex))
                }
                val resolved = vectorShape.resolvedGeometry()
                val minDiag = dp(8f)
                val isSufficient = resolved != null && (
                    abs(resolved.x1 - resolved.x0) >= minDiag ||
                    abs(resolved.y1 - resolved.y0) >= minDiag
                )
                if (isSufficient) {
                    vectorShape.isPlacing = true
                    invalidate(vectorShape.bounds())
                } else {
                    val bounds = Rect(vectorShape.bounds())
                    vectorShape.reset()
                    invalidate(bounds)
                }
                gesture.clear()
                reportDrawingGesture(false)
            }
        }
    }

    private fun dryVectorShape() {
        if (vectorShape.isEmpty) {
            vectorShape.reset()
            return
        }
        val target = strokeDrawing ?: drawing
        val generation = strokeGeneration
        val path = Path(vectorShape.pathForDrying())
        val colour = vectorShape.colour
        val strokeWidth = vectorShape.width
        val currentBrushType = vectorShape.brushType
        val currentOpacity = vectorShape.opacity
        val transform = Matrix(strokeTransform)
        // Before reset(): the shape with snapping resolved, which is what gets
        // recorded — not the raw pointer, whose snapping thresholds are in pixels.
        val resolvedShape = vectorShape.resolvedGeometry()
        val chosenLayer = activeLayer
        vectorShape.reset()
        invalidate()

        viewScope.launch {
            documentOperations.run {
                if (generation != documentGeneration) return@run
                val layer = dryTarget(target, chosenLayer)
                // The stroke log describes the LINE layer and nothing else.
                val logged = layer.role == LayerRole.LINE
                val touched = withContext(Dispatchers.Default) {
                    val entry = resolvedShape?.takeIf { logged }?.let {
                        StrokeRecording.shape(
                            it, transform, colour, strokeWidth, currentOpacity, currentBrushType,
                        )
                    }
                    drier.dryPath(
                        viewPath = path,
                        layer = layer,
                        transform = transform,
                        colour = colour,
                        width = strokeWidth,
                        history = history,
                        brushType = currentBrushType,
                        opacity = currentOpacity,
                        log = target.strokeLog.takeIf { logged },
                        logEntry = entry,
                    )
                }
                invalidateDocumentRect(touched)
                notifyDrawingChanged()
            }
        }
    }

    /**
     * Rasterises the finished stroke into the LINE layer and records one undo
     * step, then clears the wet path.
     *
     * The document keeps pixel layers even though the live stroke is now a
     * vector path: the bucket fill is the reason this app exists and it fills
     * pixel regions, so PAINT and LINE stay exactly as they were.
     */
    private fun dryWetStroke() {
        if (wetStroke.isEmpty) {
            wetStroke.reset()
            mirrorStroke.reset()
            return
        }
        val target = strokeDrawing ?: drawing
        val generation = strokeGeneration
        val transform = Matrix(strokeTransform)
        // The mirror image, when there is one, dries in the same step as the
        // stroke it mirrors: one line drawn, one Back to take it away.
        val jobs = listOfNotNull(captureDryJob(wetStroke), captureDryJob(mirrorStroke))
        val chosenLayer = activeLayer
        eraserPreview.reset()
        invalidate()

        viewScope.launch {
            documentOperations.run {
                if (generation != documentGeneration) return@run
                val layer = dryTarget(target, chosenLayer)
                // The stroke log describes the LINE layer and nothing else.
                val logged = layer.role == LayerRole.LINE
                val touched = withContext(Dispatchers.Default) {
                    var union: Rect? = null
                    history.grouped {
                        for (job in jobs) {
                            val entry = job.recordedPoints?.takeIf { logged }?.let {
                                StrokeRecording.freehand(
                                    it, transform, job.colour, job.width, job.opacity,
                                    job.brushType, job.pressureWasOn,
                                )
                            }
                            val rect = drier.dryPath(
                                viewPath = job.path,
                                layer = layer,
                                transform = transform,
                                colour = job.colour,
                                width = job.width,
                                history = history,
                                brushType = job.brushType,
                                opacity = job.opacity,
                                segments = job.segments,
                                log = target.strokeLog.takeIf { logged },
                                logEntry = entry,
                            )
                            if (rect != null) {
                                union = union?.also { it.union(rect) } ?: Rect(rect)
                            }
                        }
                    }
                    union
                }
                invalidateDocumentRect(touched)
                notifyDrawingChanged()
            }
        }
    }

    /** Everything a finished wet stroke needs to be dried, captured before it is reset. */
    private class DryJob(
        val path: Path,
        val segments: List<RenderSegment>,
        val colour: Int,
        val width: Float,
        val brushType: BrushType,
        val opacity: Float,
        val recordedPoints: List<StrokePoint>?,
        val pressureWasOn: Boolean,
    )

    /** Snapshots [stroke] and resets it; null if it holds nothing. */
    private fun captureDryJob(stroke: WetStroke): DryJob? {
        if (stroke.isEmpty) {
            stroke.reset()
            return null
        }
        val job = DryJob(
            path = Path(stroke.pathForDrying()),
            segments = stroke.buildRenderSegments(),
            colour = stroke.colour,
            width = stroke.width,
            brushType = stroke.brushType,
            opacity = stroke.opacity,
            // Taken before reset(): the points the stroke actually used. `straightLine`
            // draws a different shape from its two ends and is not wired to anything
            // in the app; it is not recorded rather than recorded wrongly.
            recordedPoints = if (stroke.straightLine) null else stroke.pointsSnapshot(),
            pressureWasOn = stroke.pressureEnabled,
        )
        stroke.reset()
        return job
    }

    private fun cancelGesture(event: MotionEvent) {
        // Discard the wet stroke without drying it. The OS withdrew the
        // gesture — a palm landed, or the window lost focus — so the stroke
        // must leave no mark and no undo entry.
        wetStroke.reset()
        mirrorStroke.reset()
        isTranslatingShape = false
        vectorShape.reset()
        eraserPreview.reset()
        invalidate()
        eraserDiscard()
        erasing = false
        gesture.clear()
        reportDrawingGesture(false)
    }

    /**
     * Fills at a point given in VIEW coordinates.
     *
     * The view-to-document conversion happens here, through the same
     * [viewToDocument] matrix that dried strokes use, so a tap and a stroke
     * agree on where a pixel is. [BucketTool] is therefore handed
     * [CanvasTransform.IDENTITY] and document coordinates — introducing a
     * second transform for the bucket alone is exactly how the two paths would
     * drift apart.
     *
     * A fill on a full-screen canvas is far too slow for the main thread, so it
     * runs on [Dispatchers.Default]. The [documentOperations] gate is held
     * across that background work and the history write, so erase, undo and
     * stroke drying cannot observe a half-applied fill.
     */
    private fun fillAt(viewX: Float, viewY: Float) {
        if (fillInFlight) return
        val point = floatArrayOf(viewX, viewY)
        viewToDocument.mapPoints(point)
        fillInFlight = true
        fillWorkRunning = true
        viewScope.launch {
            var waitingForConfirmation = false
            try {
                val result = documentOperations.run {
                    withContext(Dispatchers.Default) {
                        bucketTool.applyAt(
                            drawing = drawing,
                            transform = CanvasTransform.IDENTITY,
                            screenX = point[0],
                            screenY = point[1],
                            colorArgb = brushColor,
                            history = history,
                        )
                    }
                }
                if (result is FillResult.NeedsConfirmation) {
                    val handler = onFillNeedsConfirmation
                    if (handler != null) {
                        pendingFillConfirmation = result
                        pendingFillGeneration = documentGeneration
                        waitingForConfirmation = true
                        // fillInFlight stays true so no second fill starts, but
                        // the work has stopped: it is the user's turn now.
                        // Showing "busy" over a dialog that asks them a question
                        // is a spinner outliving its own task.
                        fillWorkRunning = false
                        handler(result)
                    }
                } else {
                    invalidate()
                    if (result is FillResult.Filled) {
                        notifyDrawingChanged()
                        if (result.pixelsChanged.toFloat() / (drawing.width * drawing.height) > 0.35f) {
                            onLargeFillApplied?.invoke()
                        }
                    }
                }
            } catch (error: Throwable) {
                // A failed fill has no confirmation to wait for: drop the
                // pending state so the finally below releases the gate too.
                pendingFillConfirmation = null
                pendingFillGeneration = -1L
                waitingForConfirmation = false
                throw error
            } finally {
                if (!waitingForConfirmation) {
                    fillInFlight = false
                    fillWorkRunning = false
                }
            }
        }
    }

    /**
     * Collects an eraser gesture and applies it on lift.
     *
     * The eraser bypasses [WetStroke] entirely, the way the bucket does, because
     * a wet stroke composites source-over and therefore cannot take anything
     * away no matter what colour it is given. The gesture is
     * accumulated as a plain [Path] in DOCUMENT coordinates and handed to
     * [EraserTool] on ACTION_UP.
     *
     * The mode and owning pointer are latched by [gesture] at ACTION_DOWN.
     * Points are converted as they arrive rather than at the end, so the path
     * is already in the space the layer bitmaps use — the same single-conversion
     * discipline [fillAt] and [recordAndDry] follow. A path built in view
     * coordinates and mapped afterwards would erase in the wrong place under
     * any non-identity transform.
     *
     * There is deliberately no wet preview: the erasure appears when the pen
     * lifts. Previewing it would mean maintaining a second, temporary
     * destination-out compositing path purely for feedback, and the eraser's
     * result is immediate and local enough that the child sees it happen. If it
     * turns out to read as lag on the tablets, that is the thing to add next.
     */
    private fun handleEraserEvent(event: MotionEvent) {
        val ownerIndex = gesture.ownerIndex(event)
        if (ownerIndex < 0) return

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                erasing = true
                val (x, y) = toDocument(event.getX(ownerIndex), event.getY(ownerIndex))
                eraserBegin(x, y)

                // Live feedback, in VIEW space. Without it the screen does not
                // change until the pen lifts: measured 2 rendered frames for an
                // erase against 364 for a brush stroke, which is why the eraser
                // read as laggy long after its cost had been fixed.
                // Document space, matching eraserPath, so onDraw can composite
                // it under the same transform as the layers.
                eraserPreview.paperColour = paperColour
                eraserPreview.rulePainter = if (paperPattern != PaperPattern.NONE) { c -> drawRule(c) } else null
                eraserPreview.width = brushSize * gestureViewToDocument.mapRadius(1f)
                eraserPreview.start(x, y)
                invalidate(eraserPreview.bounds())
            }
            MotionEvent.ACTION_MOVE -> {
                if (!erasing) return
                // Every historical sample, not just the current position: the
                // digitiser batches points between frames, and using only
                // event.x/y drops most of a fast stroke and leaves gaps in it.
                for (h in 0 until event.historySize) {
                    val (hx, hy) = toDocument(
                        event.getHistoricalX(ownerIndex, h),
                        event.getHistoricalY(ownerIndex, h),
                    )
                    eraserExtend(hx, hy)
                }
                val (x, y) = toDocument(event.getX(ownerIndex), event.getY(ownerIndex))
                eraserExtend(x, y)

                val dirtyBefore = Rect(eraserPreview.bounds())
                for (h in 0 until event.historySize) {
                    val (hx2, hy2) = toDocument(
                        event.getHistoricalX(ownerIndex, h),
                        event.getHistoricalY(ownerIndex, h),
                    )
                    eraserPreview.moveTo(hx2, hy2)
                }
                eraserPreview.moveTo(x, y)
                dirtyBefore.union(eraserPreview.bounds())
                invalidateDocumentRect(dirtyBefore)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (!gesture.isOwnerEnd(event) || !erasing) return
                val (x, y) = toDocument(event.getX(ownerIndex), event.getY(ownerIndex))
                eraserExtend(x, y)
                erasing = false

                val completedPath = Path().apply { set(eraserPath) }
                val completedSize = gestureEraserSize
                val completedPoints = eraserPoints.toArray()
                eraserDiscard()
                gesture.clear()
                reportDrawingGesture(false)
                viewScope.launch {
                    try {
                        documentOperations.run {
                            // Deliberately NOT moved to Dispatchers.Default.
                            //
                            // That was tried on 2026-08-21 and made the eraser
                            // WORSE on the device. Two reasons, both real:
                            //
                            // 1. EraserTool is not thread-safe. It reuses
                            //    `bounds`, `strokeOutline`, `coverage`, `clip`
                            //    and `widthPaint` across calls, which is safe
                            //    only while every call is serialized on one
                            //    thread. Running it on a pool breaks that.
                            // 2. The dispatch itself costs a hop right after
                            //    the pen lifts, which is exactly the moment the
                            //    erasure should appear.
                            //
                            // Coverage is 2 ms since RegionIterator replaced
                            // the per-pixel Region.contains() loop, so there is
                            // little left to move off the UI thread anyway.
                            eraserTool.size = completedSize
                            val touched = eraserTool.erase(
                                drawing, completedPath, history,
                                log = drawing.strokeLog,
                                logEntry = StrokeRecording.erase(completedPoints, completedSize),
                            )
                            // Drop the preview only once the real erasure is in
                            // the bitmaps, so the track never blinks away and
                            // reappears between the two.
                            eraserPreview.reset()
                            invalidateDocumentRect(touched)
                            invalidate()
                            notifyDrawingChanged()
                        }
                    } catch (t: Throwable) {
                        // Never swallow: an erase that fails must be visible in
                        // logcat rather than looking like an eraser that simply
                        // does nothing — which is exactly how issue #5 hid.
                        Log.e(TAG, "erase failed", t)
                        throw t
                    }
                }
            }
        }
    }

    /** Maps a VIEW point to DOCUMENT space through the gesture's latched matrix. */
    private fun toDocument(viewX: Float, viewY: Float): Pair<Float, Float> {
        eraserPoint[0] = viewX
        eraserPoint[1] = viewY
        gestureViewToDocument.mapPoints(eraserPoint)
        return eraserPoint[0] to eraserPoint[1]
    }



    fun undo() {
        if (vectorShape.isPlacing) {
            val dirty = Rect(vectorShape.bounds())
            vectorShape.reset()
            invalidate(dirty)
            return
        }
        if (fillInFlight) return
        viewScope.launch {
            documentOperations.run {
                if (history.undo()) {
                    invalidate()
                    notifyDrawingChanged()
                }
            }
        }
    }

    fun redo() {
        if (fillInFlight) return
        viewScope.launch {
            documentOperations.run {
                if (history.redo()) {
                    invalidate()
                    notifyDrawingChanged()
                }
            }
        }
    }

    /** Commits a pending runaway-fill confirmation through the operation gate. */
    fun confirmFill(result: FillResult.NeedsConfirmation) {
        viewScope.launch {
            documentOperations.run {
                if (pendingFillConfirmation !== result) {
                    return@run
                }
                if (pendingFillGeneration != documentGeneration) {
                    pendingFillConfirmation = null
                    pendingFillGeneration = -1L
                    fillInFlight = false
                    fillWorkRunning = false
                    return@run
                }
                try {
                    result.apply()
                    invalidate()
                    notifyDrawingChanged()
                    onLargeFillApplied?.invoke()
                } finally {
                    pendingFillConfirmation = null
                    pendingFillGeneration = -1L
                    fillInFlight = false
                    fillWorkRunning = false
                }
            }
        }
    }

    /** Discards a pending runaway-fill confirmation without mutating the document. */
    fun cancelFillConfirmation(result: FillResult.NeedsConfirmation) {
        if (pendingFillConfirmation === result) {
            pendingFillConfirmation = null
            pendingFillGeneration = -1L
            fillInFlight = false
            fillWorkRunning = false
        }
    }

    /** True when a document-changing action can be accepted without losing work. */
    fun canChangeDocument(): Boolean =
        !fillInFlight && !erasing && !gesture.isActive && wetStroke.isEmpty && (vectorShape.isEmpty || vectorShape.isPlacing)

    /**
     * Clears the editable drawing layers (PAINT, LINE, USER) while keeping any
     * background reference template and preserving undo history.
     */
    fun clearCanvas(): Boolean {
        commitPendingShape()
        if (!canChangeDocument()) return false
        documentGeneration++
        viewScope.launch {
            documentOperations.run {
                val edits = mutableListOf<UndoableEdit>()
                for (layer in drawing.layers.filter { it.isEditable }) {
                    val before = history.captureRegion(layer, 0, 0, drawing.width, drawing.height)
                    val after = IntArray(drawing.width * drawing.height)
                    layer.bitmap.eraseColor(Color.TRANSPARENT)
                    edits += HistoryEntries.create(
                        layer = layer,
                        x = 0,
                        y = 0,
                        width = drawing.width,
                        height = drawing.height,
                        before = before,
                        after = after,
                    )
                }
                val savedLog = drawing.strokeLog.entries
                if (savedLog.isNotEmpty()) {
                    drawing.strokeLog.clear()
                    edits += StrokeLogClearEdit(drawing.strokeLog, savedLog)
                }
                if (edits.isNotEmpty()) {
                    history.record(CompoundEdit(edits))
                }
                sharpJob?.cancel()
                sharpJob = null
                sharpLine?.recycle()
                sharpLine = null
                invalidate()
                notifyDrawingChanged()
            }
        }
        return true
    }

    /** Serialized variant used by the gallery loader before exposing a new ID. */
    suspend fun replaceDrawingAndWait(value: Drawing): Boolean {
        if (!canChangeDocument()) return false
        documentGeneration++
        documentOperations.run {
            drawing = value
            history.clear()
        }
        return true
    }

    /**
     * Imports a reference image onto the non-editable background layer.
     * Tracing and drawing happens on the PAINT and LINE layers above it.
     */
    fun importReferenceImage(
        bitmap: android.graphics.Bitmap,
        fitMode: ReferenceFitMode = ReferenceFitMode.FIT_CENTER,
        opacity: Float = 0.5f,
        name: String = "Vorlage",
    ) {
        val target = drawing
        val rendered = ReferenceImageHelper.renderToCanvasSize(
            source = bitmap,
            targetWidth = target.width,
            targetHeight = target.height,
            fitMode = fitMode,
        )
        target.setBackgroundReference(rendered, name, opacity)
        invalidate()
        notifyDrawingChanged()
    }

    /**
     * Removes the background reference layer from the drawing.
     */
    fun removeReferenceImage(): Boolean {
        val removed = drawing.removeBackgroundReference()
        if (removed) {
            invalidate()
            notifyDrawingChanged()
        }
        return removed
    }

    /**
     * Sets the opacity of the background reference layer (0f..1f).
     */
    fun setReferenceOpacity(opacity: Float) {
        drawing.backgroundLayer()?.let { layer ->
            layer.opacity = opacity.coerceIn(0f, 1f)
            invalidate()
            notifyDrawingChanged()
        }
    }

    /**
     * Toggles or sets the visibility of the background reference layer.
     */
    fun setReferenceVisible(visible: Boolean) {
        drawing.backgroundLayer()?.let { layer ->
            layer.visible = visible
            invalidate()
            notifyDrawingChanged()
        }
    }

    // --- pro-mode layers (issue #37) ---
    //
    // Each operation refuses while a stroke or fill is in flight, because the
    // drying work reads the layer list on another thread, and each repaints and
    // reports the change so the autosave picks it up.

    /** Adds a user layer and makes it the one strokes go to. Null at the cap or while busy. */
    fun addUserLayer(name: String): Layer? {
        if (!canChangeDocument()) return null
        val layer = drawing.addUserLayer(name) ?: return null
        activeLayer = layer
        invalidate()
        notifyDrawingChanged()
        return layer
    }

    /**
     * Deletes a user layer. History is cleared: its entries address layers by
     * reference, and Back would otherwise write into a layer that is gone.
     */
    fun removeUserLayer(layer: Layer): Boolean {
        if (!canChangeDocument() || !drawing.removeUserLayer(layer)) return false
        if (activeLayer === layer) activeLayer = null
        history.clear()
        invalidate()
        notifyDrawingChanged()
        return true
    }

    fun moveUserLayer(layer: Layer, up: Boolean): Boolean {
        if (!canChangeDocument() || !drawing.moveUserLayer(layer, up)) return false
        invalidate()
        notifyDrawingChanged()
        return true
    }

    fun setLayerVisible(layer: Layer, visible: Boolean) {
        if (layer.visible == visible) return
        layer.visible = visible
        invalidate()
        notifyDrawingChanged()
    }

    fun setLayerOpacity(layer: Layer, opacity: Float) {
        layer.opacity = opacity.coerceIn(0f, 1f)
        invalidate()
        notifyDrawingChanged()
    }

    /** Returns true if a background reference layer is currently present. */
    fun hasReferenceImage(): Boolean = drawing.hasLayer(LayerRole.BACKGROUND)

    /** Returns the current opacity of the background reference layer. */
    fun getReferenceOpacity(): Float = drawing.backgroundLayer()?.opacity ?: 0.5f

    /** Returns true if the background reference layer is visible. */
    fun isReferenceVisible(): Boolean = drawing.backgroundLayer()?.visible ?: true

    private companion object {
        /**
         * Backdrop kept around the paper so a stroke can start and end off the
         * page (issue #42). Wide enough for a child's fingertip, narrow enough
         * to cost the paper only a few percent.
         */
        const val PAPER_MARGIN_DP = 20f

        /** How near a shape's start or end has to come to a point to catch on it. */
        const val POINT_SNAP_RADIUS_DP = 22f

        /** How far from a stored point to look for the ink that proves the shape is still there. */
        const val INK_REACH_PX = 3

        /** Alpha above which a LINE pixel counts as ink; the fill's fence uses the same idea. */
        const val INK_ALPHA = 24

        /** Zoom (relative to the fitted view) from which the lines are rendered sharp. */
        const val SHARP_MIN_ZOOM = 1.5f

        /** How long the view has to be still before the sharp render starts. */
        const val SHARP_DEBOUNCE_MS = 150L

        /** Opaque paper so the drawable area is visible. */
        const val PAPER_COLOR = 0xFFFFFFFF.toInt()

        /** Canvas backdrop colors behind the paper sheet. */
        const val DARK_BACKDROP_COLOR = 0xFF121620.toInt()
        const val LIGHT_BACKDROP_COLOR = 0xFFEFF3F8.toInt()

        /** Page edge marker — present but not distracting. */
        const val DARK_FRAME_COLOR = 0xFF475569.toInt()
        const val LIGHT_FRAME_COLOR = 0xFFBBBBBB.toInt()

        /**
         * Sizes in dp, resolved against the real display density in [dp].
         *
         * Raw pixel constants were calibrated on a single 320 dpi tablet and
         * render at a different physical size everywhere else.
         */
        const val FRAME_WIDTH_DP = 1.5f
        const val BRUSH_SIZE_DP = 6f

        /** Diagnostic latency logging; disable for release. */
        /**
         * Forces ink's HWUI render path instead of the front-buffered one.
         *
         * Left FALSE: the front-buffer path is the faster of the two here.
         *
         * Measured on the Lenovo by counting, frame by frame in a screen
         * recording, how many consecutive frames pass with no new ink. The
         * front-buffer path stalls for at most 8 frames; forcing HWUI made that
         * 27. SurfaceFlinger's "second surface at 0.06 fps" reading looked like
         * a smoking gun and was not one — the front-buffer path allocates two
         * surfaces and only alternates onto the second under load.
         */
        /**
         * How long ink waits before handing a finished stroke cohort to HWUI.
         *
         * Ink renders wet ink into two alternating SurfaceControl buffers.
         * When a cohort finishes it sets an internal "awaiting handoff" flag,
         * and while that flag is set its render thread's `onDraw` returns
         * WITHOUT DRAWING — the wet stroke simply stops advancing. The flag is
         * cleared by a hardcoded 500 ms timeout in
         * `CanvasInProgressStrokesRenderHelperV33`, whose own comment reasons
         * in 60 Hz vsync periods ("about 16-80ms"). This tablet runs at 90 Hz.
         * Upstream has a TODO to replace that timeout with a real transaction
         * fence.
         *
         * The default is 0 ms, which reads like "no delay" and means the
         * opposite: a handoff is attempted after EVERY completed cohort, so
         * the pause is paid as often as possible.
         *
         * Measured on the Lenovo by logging gaps between consecutively
         * rendered samples, five strokes per run:
         *
         * | debounce | gaps | largest gap |
         * | -------- | ---- | ----------- |
         * | 0 ms     | 4    | 72 ms       |
         * | 250 ms   | 4    | 57 ms       |
         *
         * A real improvement in gap SIZE, and honestly not a cure: the count
         * is unchanged. A single uninterrupted six-second stroke shows **zero**
         * gaps at either setting, which locates the pause between strokes — at
         * the handoff — rather than during drawing.
         *
         * See docs/measurements/2026-08-21-stroke-stall.md.
         */
        const val HANDOFF_DEBOUNCE_MS = 250L

        const val HIGH_LATENCY_RENDER = false

        /**
         * Ink's per-event latency logging.
         *
         * Tied to the build type rather than left on: it logs on every single
         * pointer sample, which is pure noise and needless work in a release
         * build. It stays available in debug because it is the instrument that
         * separates real latency from brush feel.
         */
        val LOG_LATENCY = BuildConfig.DEBUG
        const val TAG = "DrawingView"
        const val LATENCY_TAG = "InkLatency"

        /** Only used before the view has been measured; replaced in onSizeChanged. */
        const val FALLBACK_W = 1024
        const val FALLBACK_H = 768
    }

}

/** How long a pointer rests before the full-screen palette opens. */
internal const val HOLD_MS = 600L
