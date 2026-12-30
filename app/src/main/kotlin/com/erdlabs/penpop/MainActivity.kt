// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import com.erdlabs.penpop.ui.LayersDialog
import com.erdlabs.penpop.ui.LockMode
import com.erdlabs.penpop.ui.SizePickerInline
import com.erdlabs.penpop.ui.rememberMeasuredKeyboardHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.erdlabs.penpop.tools.TextSize
import com.erdlabs.penpop.tools.TextTool
import com.erdlabs.penpop.ui.TextEdit
import com.erdlabs.penpop.ui.TextEntryBar
import com.erdlabs.penpop.ui.TextEntryField
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.erdlabs.penpop.canvas.DrawingView
import com.erdlabs.penpop.document.Drawing
import com.erdlabs.penpop.document.LayerRole
import com.erdlabs.penpop.fill.FillResult
import com.erdlabs.penpop.gallery.GalleryScreen
import com.erdlabs.penpop.persistence.Autosaver
import com.erdlabs.penpop.persistence.CurrentDrawing
import com.erdlabs.penpop.persistence.DrawingStore
import com.erdlabs.penpop.persistence.AppPreferences
import com.erdlabs.penpop.tools.BrushSize
import com.erdlabs.penpop.tools.BrushType
import com.erdlabs.penpop.tools.ColourNamer
import com.erdlabs.penpop.tools.Palette
import com.erdlabs.penpop.tools.Swatch
import com.erdlabs.penpop.tools.ToolKind
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.erdlabs.penpop.ui.AboutDialog
import com.erdlabs.penpop.ui.BrushSettingsDialog
import com.erdlabs.penpop.ui.Dimens
import com.erdlabs.penpop.ui.ColourPicker
import com.erdlabs.penpop.ui.ExportDialog
import com.erdlabs.penpop.ui.ExportNoticeBanner
import com.erdlabs.penpop.ui.exportSavedNotice
import com.erdlabs.penpop.ui.PenPopTheme
import com.erdlabs.penpop.ui.SizePicker
import com.erdlabs.penpop.ui.SettingsScreen
import com.erdlabs.penpop.ui.shareDrawing
import com.erdlabs.penpop.export.DrawingExporter
import com.erdlabs.penpop.export.ExportFormat
import com.erdlabs.penpop.export.ExportOptions
import com.erdlabs.penpop.canvas.reference.ReferenceFitMode
import com.erdlabs.penpop.ui.ReferenceImageDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import com.erdlabs.penpop.ui.ToolRail
import com.erdlabs.penpop.ui.TopBar
import com.erdlabs.penpop.ui.PenPalette
import com.erdlabs.penpop.ui.ModeSelectionDialog
import android.util.Log
import java.io.File


class MainActivity : ComponentActivity() {

    private lateinit var store: DrawingStore
    private lateinit var autosaver: Autosaver
    private lateinit var current: CurrentDrawing
    private lateinit var prefs: AppPreferences
    private var view: DrawingView? = null

    /** Commits a word still being typed; set by the screen, called before any save. */
    private var commitPendingText: (() -> Unit)? = null

    /**
     * The id of the drawing the view really holds, or null until the first load
     * has put a document under an id. Until then the view shows a blank
     * placeholder, and saving it under the stored id would overwrite the
     * child's drawing with nothing (#79).
     */
    @Volatile
    private var pairedId: String? = null

    /** Saves what the view holds, but only once it holds a loaded document. */
    private fun flushPaired() {
        val v = view ?: return
        val id = pairedId ?: return
        autosaver.flushNow(v.drawing, id)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = storeFactory(File(filesDir, DRAWINGS_DIR))
        autosaver = Autosaver(store, lifecycleScope)
        current = CurrentDrawing(this)
        prefs = AppPreferences(this)
        // A fresh start only: a rotation or a resume must never touch the pin.
        if (savedInstanceState == null) LockMode.onColdStart(this, prefs.lockMode)
        hideSystemBars()
        setContent {
            var isDarkMode by remember { mutableStateOf(prefs.isDarkMode) }
            PenPopTheme(darkTheme = isDarkMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PaintScreen(
                        store = store,
                        autosaver = autosaver,
                        current = current,
                        prefs = prefs,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = {
                            val next = !isDarkMode
                            isDarkMode = next
                            prefs.isDarkMode = next
                        },
                        onViewCreated = { view = it },
                        onDocumentPaired = { pairedId = it },
                        registerTextCommit = { commitPendingText = it },
                    )
                }
            }
        }
    }

    /**
     * The status bar made the top bar twice as thick as it is. Asked again on
     * focus because Android 10 drops the request when a dialog opens.
     */
    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /**
     * Last reliable chance to persist: Android may kill the process after
     * `onPause` with no further callback, so waiting out the autosave debounce
     * would lose whatever the child just drew.
     */
    override fun onPause() {
        super.onPause()
        // Before the save below: a word still in the keyboard field is in no
        // bitmap yet, so an autosave without this would lose it.
        commitPendingText?.invoke()
        view?.commitPendingShape()
        flushPaired()
    }

    override fun onStop() {
        super.onStop()
        view?.commitPendingShape()
        flushPaired()
    }

    override fun onDestroy() {
        super.onDestroy()
        autosaver.stop()
    }

    companion object {
        const val DRAWINGS_DIR = "drawings"

        /** Tests replace this to hold or fail a load; production never touches it. */
        internal var storeFactory: (File) -> DrawingStore = { DrawingStore(it) }
    }
}

@Composable
private fun PaintScreen(
    store: DrawingStore,
    autosaver: Autosaver,
    current: CurrentDrawing,
    prefs: AppPreferences,
    isDarkMode: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    onViewCreated: (DrawingView) -> Unit,
    onDocumentPaired: (String?) -> Unit = {},
    registerTextCommit: (() -> Unit) -> Unit = {},
) {
    // Held across recompositions so the drawing and its history survive.
    //
    // This MUST be a remembered holder, not `var view = remember { null }`:
    // that form is a plain local, so the assignment in the AndroidView factory
    // is thrown away on the next recomposition and every `view?.…` below
    // silently no-ops through the safe call. Tool selection, colour, undo and
    // redo all did nothing at all until this was fixed.
    var view by remember { mutableStateOf<DrawingView?>(null) }
    var pendingFill by remember { mutableStateOf<FillResult.NeedsConfirmation?>(null) }
    var showFloodUndoPill by remember { mutableStateOf(false) }
    // Mirrored in state purely so the selected tool button can look selected;
    // the DrawingView remains the authority on which tool is active.
    // Saveable, like the rest of what the child has in hand: Android ends the app
    // in the background when it needs the memory, and plain `remember` came back
    // from that with a black pen (issue #12).
    var selected by rememberSaveable { mutableStateOf(ToolKind.BRUSH) }
    // The eyedropper is a detour: it picks one colour and hands the child back
    // to what they were doing, so a colour picked mid-fill does not leave them
    // holding a tool they did not choose.
    var toolBeforeEyedropper by rememberSaveable { mutableStateOf(ToolKind.BRUSH) }
    val resources = LocalContext.current.resources
    // Only the value is saved: resource ids may change with an app update.
    var colour by rememberSaveable(
        stateSaver = Saver<Swatch, Int>(save = { it.argb }, restore = { swatchOf(it, resources) }),
    ) { mutableStateOf(Palette.DEFAULT) }
    var brushType by rememberSaveable { mutableStateOf(BrushType.PEN) }
    var brushOpacity by rememberSaveable { mutableFloatStateOf(1.0f) }
    var brushSizeDp by rememberSaveable { mutableFloatStateOf(BrushSize.DEFAULT_DP) }
    // Seeded from preferences, not from a literal: the settings screen writes
    // this and a hard-coded default here is what made that switch do nothing.
    var stabilizationLevel by remember { mutableFloatStateOf(prefs.stabilisation) }
    var showColours by remember { mutableStateOf(false) }
    var showBrushSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    // Constrains the next stroke to a straight line. A six-year-old cannot draw
    // a straight edge freehand, and a house without straight walls is the usual
    // reason a drawing gets abandoned.
    var straightLine by rememberSaveable { mutableStateOf(false) }
    // Magnetic snapping for vector shapes (angles 0/45/90° and aspect ratio 1:1).
    // Read from the preferences: it used to start "on" every launch whatever was chosen.
    var snappingEnabled by remember { mutableStateOf(prefs.snappingEnabled) }
    // Shapes catch on the ends and corners of what is drawn (#47).
    var pointSnappingEnabled by remember { mutableStateOf(prefs.pointSnappingEnabled) }
    // Mirrored drawing (#32). Not a preference: every fresh launch starts unmirrored, so a
    // child is never surprised by a second line they did not draw.
    var symmetryEnabled by rememberSaveable { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // Re-read when settings close, so hiding a tool takes effect immediately
    // rather than at the next launch.
    var hiddenTools by remember { mutableStateOf(prefs.hiddenTools) }
    // The rail steps aside while a stroke is in progress, so the paper is the
    // whole screen at the moment it is being drawn on. See the Row below.
    var drawingInProgress by remember { mutableStateOf(false) }

    // Full screen: only paper. The palette opens where the pen is held still.
    var isFullScreen by rememberSaveable { mutableStateOf(false) }
    var paletteAt by remember { mutableStateOf<Offset?>(null) }

    // On a wide screen the brush size slider lives in the top bar, where it
    // covers no paper. On a narrow one the bar has no room, so it floats.
    val windowWidthDp = LocalConfiguration.current.screenWidthDp
    val sizeInTopBar = windowWidthDp >= SIZE_IN_TOP_BAR_MIN_WIDTH_DP

    // The word being typed, if any. It exists only here until it is committed,
    // which is why every path that could lose it goes through commitPendingText.
    var textEdit by remember { mutableStateOf<TextEdit?>(null) }
    var lastTextSize by rememberSaveable { mutableStateOf(TextSize.MEDIUM) }
    var zoomPercent by remember { mutableStateOf(100) }
    var zoomed by remember { mutableStateOf(false) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showReferenceDialog by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var proMode by remember { mutableStateOf(prefs.proMode) }
    var showModeDialog by rememberSaveable { mutableStateOf(prefs.askModeOnStartup) }
    var hasReferenceImage by remember { mutableStateOf(false) }
    var referenceOpacity by remember { mutableFloatStateOf(0.5f) }
    var isReferenceVisible by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var exportNotice by remember { mutableStateOf<String?>(null) }
    var isLoadingDrawing by remember { mutableStateOf(false) }
    var fillRunning by remember { mutableStateOf(false) }
    var showFillIndicator by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val saveFailed by autosaver.saveFailed.collectAsState()

    LaunchedEffect(saveFailed) {
        if (saveFailed) {
            exportNotice = context.getString(R.string.autosave_failed_notice)
        }
    }

    // Delayed on purpose. A whole-canvas fill measures 1020 ms on the target
    // tablet and 361 ms on an emulator, but an ordinary small fill finishes in a
    // blink — showing the overlay instantly would make it flash on every tap,
    // which is its own kind of broken. Anything still running after this long
    // is already perceptibly slow, so the indicator has earned its place.
    LaunchedEffect(fillRunning) {
        if (!fillRunning) {
            showFillIndicator = false
        } else {
            delay(FILL_INDICATOR_DELAY_MS)
            if (fillRunning) showFillIndicator = true
        }
    }
    val scope = rememberCoroutineScope()
    // Reintroduced for the orientation toggle, which now lives in settings
    // rather than the top bar. `LocalActivity` replaces the old hand-rolled
    // `Context.findActivity()` walk that was removed with the bar button.
    val activity = LocalActivity.current
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Whether the platform still carries out an orientation request. On
    // Android 16 a tablet ignores it (see OrientationPolicy), so the setting
    // that asks for one is hidden there instead of being left as a control
    // that does nothing.
    //
    // The check reads the display, not the window: in split screen the window
    // is narrower than the display the platform judges by (#91). The window
    // metrics API is 30+; below that the policy never hides the setting. An
    // unknown density (0) falls back to the configuration's own figure.
    val configuration = LocalConfiguration.current
    val displaySmallestWidthDp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val display = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        OrientationPolicy.smallestSideDp(
            display.width(),
            display.height(),
            configuration.densityDpi,
            fallbackDp = configuration.smallestScreenWidthDp,
        )
    } else {
        configuration.smallestScreenWidthDp
    }
    val orientationHonoured =
        OrientationPolicy.orientationRequestsHonoured(Build.VERSION.SDK_INT, displaySmallestWidthDp)

    // Which drawing is open. Seeded from disk so it survives a process kill:
    // autosave writes to this id, and a wrong one would overwrite a different
    // saved drawing with whatever is on screen.
    var drawingId by remember { mutableStateOf(current.get()) }
    var showGallery by remember { mutableStateOf(false) }

    // The AndroidView factory runs exactly once, so a lambda created there
    // captures the id it saw at that moment and keeps writing to it forever.
    // After switching drawings, autosave would then write the new artwork over
    // the OLD drawing. This box is read at save time instead of capture time.
    //
    // Null until the first load has paired a document with an id: before that
    // the view holds a blank placeholder that must never be saved (#79).
    val liveId = remember { mutableStateOf<String?>(null) }

    // Load whenever the id changes — the initial restore and every gallery
    // switch take the same path.
    //
    // This deliberately runs *after* DrawingView has created its own
    // view-sized drawing in onSizeChanged, and replaces it through the
    // `drawing` setter, which re-runs updateTransform. A saved drawing keeps
    // its own dimensions: rescaling it to the current view would resample the
    // LINE layer, and the soft antialiased edges it would smear are exactly
    // what the fill tolerance is calibrated against. A drawing from a
    // differently shaped screen is therefore letterboxed, not stretched.
    LaunchedEffect(view, drawingId) {
        val target = view ?: return@LaunchedEffect
        isLoadingDrawing = true
        try {
            val stored = store.load(drawingId)
            if (stored == null && store.exists(drawingId)) {
                // Files are there but could not be read. Opening a blank page
                // under this id would let the next save destroy what may still
                // be recoverable, so leave them alone and start a new page.
                exportNotice = context.getString(R.string.drawing_unreadable_notice)
                drawingId = DrawingStore.newId()
                return@LaunchedEffect
            }
            val restored = stored?.let { loaded ->
                // Grow a drawing that was saved on a smaller canvas up to this
                // screen, so it uses the whole width instead of sitting
                // letterboxed with dead bands either side.
                //
                // The concrete case: a drawing saved while the rail still took
                // 252 px is 2308x1600 and reopens on a 2560x1600 screen, where
                // fit-to-view can never widen it because the height already
                // fills. Reported as the picture being "cut off left and
                // right". Existing pixels are copied unscaled; see
                // Drawing.expandedTo for why rescaling is not an option.
                // The same width a new drawing gets (WindowSize.paperWidthPx):
                // the view's own, the window's only when the rail steps aside
                // while drawing. Growing to the display regardless left a blank,
                // unfilled strip on every reopened picture (#5). The HEIGHT is
                // the view's own, because the top bar genuinely is not
                // available. Getting either wrong leaves the drawing fitted
                // below 1:1 and the dead bands come straight back; see
                // DrawingView.onSizeChanged. A picture saved under another
                // layout (the other orientation, or the "hide menus" setting
                // flipped since) still grows to the paper this layout needs,
                // or the view would show dead bands the moment the rail steps
                // aside. That blank paper is the trade-off documented on
                // Drawing.expandedTo, not the fill stopping short of the edge.
                val w = WindowSize.paperWidthPx(
                    target.width, WindowSize.widthPx(target.resources), target.menusResizeCanvas,
                )
                val h = target.height
                if (w > 0 && h > 0) loaded.expandedTo(w, h) else loaded
            }
            val candidate = restored ?: run {
                // Nothing saved under this id: a brand-new drawing. Give the
                // view a blank document at its own size rather than leaving the
                // previous drawing's pixels under a new ID.
                // Full display width, not the view's current width: the rail is
                // a sibling and is showing right now, so the view is narrower
                // than the paper should be. See DrawingView.onSizeChanged.
                val w = WindowSize.paperWidthPx(
                    target.width, WindowSize.widthPx(target.resources), target.menusResizeCanvas,
                ).takeIf { it > 0 } ?: return@LaunchedEffect
                val h = target.height.takeIf { it > 0 } ?: return@LaunchedEffect
                Drawing.createKidMode(w, h, prefs.paperColour.argb, prefs.paperPattern)
            }
            if (target.replaceDrawingAndWait(candidate)) {
                // The pill undoes a fill in the drawing that was open; it means
                // nothing on a new or another picture (#6). Compared by id
                // because the effect restarts whenever its keys change, and a
                // new view for the picture that is already open would otherwise
                // drop a pill that still applies. A large fill does NOT restart
                // it: neither the fill nor the pill is a key (#8, measured on a
                // device). The only same-id restart seen is at startup, once the
                // view exists.
                if (liveId.value != drawingId) showFloodUndoPill = false
                current.set(drawingId)
                liveId.value = drawingId
                onDocumentPaired(drawingId)

                // Re-apply the selected tool, colour and width to the view.
                //
                // The AndroidView factory sets these exactly once, at creation.
                // The DrawingView is then REUSED for every subsequent document,
                // so after a gallery switch it still carries whatever it held
                // last, while Compose state holds what the rail is showing. The
                // two drift apart, and the reported symptom is a new drawing
                // painting in the previous drawing's colour rather than the one
                // that appears selected.
                //
                // Deliberately read outside the LaunchedEffect key list: adding
                // `colour` or `brushSizeDp` as keys would re-run this whole
                // block — and reload the drawing from disk — on every colour tap.
                target.tool = selected
                target.brushColor = colour.argb
                target.brushSize = brushSizeDp * target.resources.displayMetrics.density
                target.brushType = brushType
                target.brushOpacity = brushOpacity
                target.stabilizationLevel = stabilizationLevel
                target.straightLine = straightLine
                target.snappingEnabled = snappingEnabled
                target.pointSnappingEnabled = pointSnappingEnabled
                target.symmetryEnabled = symmetryEnabled
                hasReferenceImage = target.hasReferenceImage()
                referenceOpacity = target.getReferenceOpacity()
                isReferenceVisible = target.isReferenceVisible()
            } else {
                // A gesture or operation was still active. Keep the old ID and
                // document together instead of letting autosave cross the two.
                liveId.value?.let { drawingId = it }
            }
        } finally {
            isLoadingDrawing = false
        }
    }

    // Keep the DrawingView alive while the gallery is shown. A full-screen
    // gallery child below consumes input, while the live canvas remains paired
    // with the old ID until a requested drawing has finished loading.
    // Draws the pending word into the picture and closes the field. Called before
    // anything that changes the document or saves it: a tool change, undo, redo,
    // new, clear, export, the gallery, and the activity pausing.
    val commitPendingText: () -> Unit = {
        textEdit?.let { e ->
            if (e.text.isNotBlank()) view?.commitText(e.text, e.viewX, e.viewY, e.size.dp, colour.argb)
            textEdit = null
        }
    }
    val commitPendingEdits: () -> Unit = {
        commitPendingText()
        view?.commitPendingShape()
    }
    SideEffect { registerTextCommit(commitPendingText) }

    // Shared by the bars and the full-screen palette, so the two cannot drift.
    val undo: () -> Unit = { commitPendingText(); showFloodUndoPill = false; view?.undo() }
    val redo: () -> Unit = { commitPendingEdits(); showFloodUndoPill = false; view?.redo() }
    val pickSize: (Float) -> Unit = { sizeDp ->
        brushSizeDp = sizeDp
        view?.let { v -> v.brushSize = sizeDp * v.resources.displayMetrics.density }
    }
    val pickTool: (ToolKind) -> Unit = { k ->
        if (k != ToolKind.TEXT) commitPendingText()
        if (k == ToolKind.EYEDROPPER && selected != ToolKind.EYEDROPPER) {
            toolBeforeEyedropper = selected
        }
        selected = k
        view?.tool = k
    }
    val pickColour: (Swatch) -> Unit = { picked ->
        colour = picked
        view?.brushColor = picked.argb
    }
    val pickBrush: (BrushType) -> Unit = { type ->
        brushType = type
        view?.let { v ->
            v.brushType = type
            v.tool = ToolKind.BRUSH
        }
        selected = ToolKind.BRUSH
    }
    val toggleSnapping: (Boolean) -> Unit = { on ->
        snappingEnabled = on
        prefs.snappingEnabled = on
        view?.snappingEnabled = on
    }
    val togglePointSnapping: (Boolean) -> Unit = { on ->
        pointSnappingEnabled = on
        prefs.pointSnappingEnabled = on
        view?.pointSnappingEnabled = on
    }
    val toggleSymmetry: (Boolean) -> Unit = { on ->
        symmetryEnabled = on
        view?.symmetryEnabled = on
    }

    val renderTopBar: @Composable () -> Unit = {
        TopBar(
            modifier = Modifier.zIndex(1f),
            extraControls = if (sizeInTopBar) {
                {
                    SizePickerInline(
                        selectedDp = brushSizeDp,
                        colour = colour,
                        opacity = brushOpacity,
                        onPick = pickSize,
                    )
                }
            } else null,
            onUndo = undo,
            onRedo = redo,
            onNew = {
                commitPendingEdits()
                if (view?.canChangeDocument() != false) {
                    view?.let { v -> liveId.value?.let { id -> autosaver.flushNow(v.drawing, id) } }
                    drawingId = DrawingStore.newId()
                }
            },
            onClear = {
                commitPendingEdits()
                if (view?.canChangeDocument() != false) showClearConfirmation = true
            },
            onExport = { commitPendingEdits(); showExportDialog = true },
            onOpenReference = {
                hasReferenceImage = view?.hasReferenceImage() ?: false
                referenceOpacity = view?.getReferenceOpacity() ?: 0.5f
                isReferenceVisible = view?.isReferenceVisible() ?: true
                showReferenceDialog = true
            },
            hasReference = hasReferenceImage,
            onOpenGallery = {
                commitPendingEdits()
                // Flush before leaving: the debounce may still be pending, and
                // the last second of drawing would otherwise be lost.
                if (view?.canChangeDocument() != false) {
                    view?.let { v -> liveId.value?.let { id -> autosaver.flushNow(v.drawing, id) } }
                    showGallery = true
                }
            },
            onOpenLayers = if (proMode) { { commitPendingEdits(); showLayers = true } } else null,
            onOpenSettings = { commitPendingEdits(); showSettings = true },
            hiddenTools = hiddenTools,
            zoomPercent = zoomPercent,
            zoomed = zoomed,
            onResetZoom = { view?.resetZoom() },
            isDarkMode = isDarkMode,
            onToggleDarkMode = onToggleDarkMode,
            onEnterFullScreen = {
                commitPendingEdits()
                isFullScreen = true
            },
        )
    }

    val renderToolRail: @Composable () -> Unit = {
        ToolRail(
            tool = selected,
            colour = colour,
            brushType = brushType,
            snappingEnabled = snappingEnabled,
            pointSnappingEnabled = pointSnappingEnabled,
            symmetryEnabled = symmetryEnabled,
            hiddenTools = hiddenTools,
            onTool = pickTool,
            onToggleSnapping = toggleSnapping,
            onTogglePointSnapping = togglePointSnapping,
            onToggleSymmetry = toggleSymmetry,
            onColour = pickColour,
            onOpenColours = { showColours = true },
            onOpenBrushSettings = { showBrushSettings = true },
            onBrushType = pickBrush,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {

    // Top bar for everything that is not drawing; canvas left, tool rail right.
    //
    // The rail stays on the SIDE for the documented reason: an app cannot opt
    // out of the system home and quick-switch gestures at the bottom edge,
    // while side-edge gestures can be excluded. See docs/design/toolbar-ux.md.
    // It now carries only the tools and the colours — undo, redo, new, clear,
    // save, gallery, share and about moved up into the title strip, which was
    // otherwise wasted space.
    Column(modifier = Modifier.fillMaxSize()) {
        // zIndex, and it is load-bearing.
        //
        // The canvas below is an AndroidView, so it is a real Android View
        // rather than a Compose node. Compose hands those to the host
        // ViewGroup, which draws them after everything Compose drew itself —
        // regardless of sibling order. The bar therefore ended up underneath
        // the canvas and vanished, while still measuring, still positioning at
        // (0,0) with a real size, and still reporting every button to the
        // semantics tree. That is why it read as an empty strip: the controls
        // were there and tappable, just painted over.
        //
        // Lifting the bar above the canvas puts it back. Verified with
        // probe/TopBarProbeActivity, which reproduces the disappearance with a
        // bare AndroidView and shows it fixed by this line.
        AnimatedVisibility(
            visible = !isFullScreen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
            modifier = Modifier.zIndex(1f),
        ) {
            renderTopBar()
        }

        // The canvas takes the width the rail gives up.
        //
        // The rail is *animated away* while a stroke is in progress rather than
        // being overlaid permanently on the canvas. Overlaying was the
        // alternative, and it loses: paper underneath a translucent strip is
        // paper the child can draw on but never see clearly, and a
        // six-year-old will not understand why one edge of the picture is
        // permanently dim. Hiding it only while the pen is down gives the same
        // full-width paper at the moment it is actually being used, and
        // restores every control the instant the pen lifts.
        //
        // It stays on the SIDE rather than the bottom for the reason in
        // docs/design/toolbar-ux.md: an app cannot opt out of the system home
        // and quick-switch gestures at the bottom edge.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // The canvas and the typing overlay share one box, so the overlay's
            // coordinates are the canvas view's own. The inner box is what moves
            // up when the keyboard would cover the word: translated, never
            // resized, because DrawingView builds its document to fill the view
            // and a resize would rescale the picture.
            // The insets are the right answer where they arrive. On Android 14
            // and older they stay 0 for this window — `adjustNothing` means the
            // platform never reports the keyboard — so a measured fallback
            // stands in. See rememberMeasuredKeyboardHeight and
            // docs/measurements/2026-09-24-text-tool-keyboard.md.
            val reportedIme = WindowInsets.ime.getBottom(LocalDensity.current)
            val measuredIme = rememberMeasuredKeyboardHeight()
            val imeBottom = if (reportedIme > 0) reportedIme else measuredIme
            val rootHeight = LocalView.current.rootView.height
            var canvasTopInWindow by remember { mutableStateOf(0f) }
            var canvasWidthPx by remember { mutableStateOf(0) }
            val keyboardShift = textEdit?.let { e ->
                val textBottom = canvasTopInWindow + e.viewY + e.size.dp * LocalDensity.current.density * 0.6f
                val visibleBottom = rootHeight - imeBottom
                if (imeBottom > 0) (textBottom - visibleBottom).coerceAtLeast(0f) else 0f
            } ?: 0f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned {
                        canvasTopInWindow = it.positionInWindow().y
                        canvasWidthPx = it.size.width
                    },
            ) {
            Box(modifier = Modifier.fillMaxSize().graphicsLayer { translationY = -keyboardShift }) {
            AndroidView(
                factory = { context ->
                    DrawingView(context).also {
                        it.tool = selected
                        it.brushColor = colour.argb
                        it.brushSize = brushSizeDp * context.resources.displayMetrics.density
                        it.brushType = brushType
                        it.brushOpacity = brushOpacity
                        it.stabilizationLevel = stabilizationLevel
                        it.straightLine = straightLine
                        it.snappingEnabled = snappingEnabled
                        it.pointSnappingEnabled = pointSnappingEnabled
                        it.symmetryEnabled = symmetryEnabled
                        it.menusResizeCanvas = prefs.hideMenusWhileDrawing
                    it.zoomEnabled = prefs.zoomEnabled
                        it.pressureEnabled = prefs.pressureEnabled
                        it.palmRejection = prefs.palmRejection
                        it.newDrawingPaper = prefs.paperColour.argb
                        it.newDrawingPattern = prefs.paperPattern
                        it.isDarkMode = isDarkMode
                        it.isFullScreen = isFullScreen
                        it.onHold = { x, y -> paletteAt = Offset(x, y) }
                        // Canvas size is set by DrawingView once it knows its own
                        // size, so the document fills the screen exactly. Do not
                        // assign a fixed-size Drawing here: that was the 1600x2560
                        // portrait bug fixed in 0371cae.
                        it.onFillNeedsConfirmation = { r -> pendingFill = r }
                        it.onLargeFillApplied = { showFloodUndoPill = true }
                        it.onTextTap = { x, y ->
                            val editing = textEdit
                            val inside = editing != null && run {
                                val px = editing.size.dp * context.resources.displayMetrics.density
                                val paint = android.graphics.Paint().apply {
                                    typeface = TextTool.typeface(); textSize = px
                                }
                                val w = maxOf(paint.measureText(editing.text), px / 2f)
                                x in editing.viewX..(editing.viewX + w) &&
                                    y in (editing.viewY - TextTool.ascentPx(px))..(editing.viewY + px * 0.3f)
                            }
                            // A tap inside the word keeps editing it; a tap elsewhere
                            // commits it and starts a new word there.
                            if (!inside) {
                                if (editing != null && editing.text.isNotBlank()) {
                                    it.commitText(
                                        editing.text, editing.viewX, editing.viewY,
                                        editing.size.dp, it.brushColor,
                                    )
                                }
                                textEdit = TextEdit(x, y, size = lastTextSize)
                            }
                        }
                        it.onColourSampled = { argb ->
                            // A picked colour that is already on the palette keeps
                            // its swatch, so the rail shows it selected.
                            colour = swatchOf(argb, it.resources)
                            it.brushColor = argb
                            selected = toolBeforeEyedropper
                            it.tool = toolBeforeEyedropper
                        }
                        // Every pixel change schedules a debounced write. Without
                        // this a drawing could be made and never saved.
                        it.onDrawingChanged = {
                            liveId.value?.let { id -> autosaver.schedule(it.drawing, id) }
                        }
                        it.onFillInFlightChanged = { active -> fillRunning = active }
                        it.onDrawingGestureChanged = { active ->
                            drawingInProgress = active
                            if (active) showFloodUndoPill = false
                        }
                        it.onViewportChanged = { percent, transformed ->
                            zoomPercent = percent
                            zoomed = transformed
                        }
                        view = it
                        onViewCreated(it)
                    }
                },
                update = {
                    it.isDarkMode = isDarkMode
                    it.isFullScreen = isFullScreen
                    // Re-read every recomposition: the settings dialog writes
                    // straight to prefs, and closing it recomposes this tree.
                    // Note the guard in DrawingView blocks gesture *starts*
                    // only — a pinch already under way is allowed to finish.
                    it.zoomEnabled = prefs.zoomEnabled
                    it.pressureEnabled = prefs.pressureEnabled
                    it.palmRejection = prefs.palmRejection
                    it.newDrawingPaper = prefs.paperColour.argb
                    it.newDrawingPattern = prefs.paperPattern
                },
                modifier = Modifier.fillMaxSize(),
            )
            textEdit?.let { e ->
                TextEntryField(
                    edit = e,
                    colourArgb = colour.argb,
                    onEdit = { updated -> textEdit = updated; lastTextSize = updated.size },
                    onConfirm = commitPendingText,
                )
            }
            }
            // The bar is outside the translated box: it must stay reachable
            // while the canvas is lifted above the keyboard.
            textEdit?.let { e ->
                TextEntryBar(
                    edit = e,
                    onEdit = { updated -> textEdit = updated; lastTextSize = updated.size },
                    onConfirm = commitPendingText,
                    onCancel = { textEdit = null },
                    // On the side away from the word, so the bar never covers it.
                    modifier = Modifier.align(
                        if (e.viewX < canvasWidthPx / 2f) Alignment.TopEnd else Alignment.TopStart,
                    ),
                )
            }
            if (showFloodUndoPill) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp)
                        .zIndex(20f)
                        .clickable {
                            commitPendingText()
                            view?.undo()
                            showFloodUndoPill = false
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_undo),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = stringResource(R.string.topbar_undo),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
            }
            // `shrinkHorizontally` rather than a fade: the canvas is a sibling
            // in this Row, so the rail's width has to actually leave the layout
            // for the paper to grow into it. A fade would hide the controls and
            // hand back no paper at all.
            AnimatedVisibility(
                visible = !isFullScreen && !(drawingInProgress && prefs.hideMenusWhileDrawing),
                enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
            ) {
                renderToolRail()
            }
        }
    }

    if (isFullScreen) {
        // After a process kill full screen comes back, the system's pin may not.
        LaunchedEffect(Unit) { activity?.let { LockMode.pin(it) } }
        // Back must not leave the picture; it is the second way to the palette.
        BackHandler { paletteAt = if (paletteAt == null) Offset.Zero else null }
        val closePalette = { paletteAt = null }
        PenPalette(
            at = paletteAt,
            onOpen = { paletteAt = it },
            onClose = closePalette,
            tool = selected,
            colour = colour,
            brushType = brushType,
            brushSizeDp = brushSizeDp,
            brushOpacity = brushOpacity,
            snappingEnabled = snappingEnabled,
            pointSnappingEnabled = pointSnappingEnabled,
            symmetryEnabled = symmetryEnabled,
            hiddenTools = hiddenTools,
            onUndo = undo,
            onRedo = redo,
            onSize = pickSize,
            onTool = { pickTool(it); closePalette() },
            onBrushType = { pickBrush(it); closePalette() },
            onColour = { pickColour(it); closePalette() },
            onToggleSnapping = toggleSnapping,
            onTogglePointSnapping = togglePointSnapping,
            onToggleSymmetry = toggleSymmetry,
            onOpenColours = { closePalette(); showColours = true },
            onOpenBrushSettings = { closePalette(); showBrushSettings = true },
            onExit = {
                closePalette()
                isFullScreen = false
                // The setting wants the pin for good; full screen only borrowed it.
                if (!prefs.lockMode) activity?.let { LockMode.unpin(it) }
            },
            modifier = Modifier.zIndex(1f),
        )
    }

    if (showColours) {
        ColourPicker(
            selected = colour,
            onPick = { picked ->
                colour = picked
                view?.brushColor = picked.argb
                showColours = false
            },
            onDismiss = { showColours = false },
        )
    }

    if (showBrushSettings) {
        BrushSettingsDialog(
            currentType = brushType,
            currentSizeDp = brushSizeDp,
            currentOpacity = brushOpacity,
            currentStabilization = stabilizationLevel,
            colour = colour,
            onApply = { type, sizeDp, opacity, stabilization ->
                brushType = type
                brushSizeDp = sizeDp
                brushOpacity = opacity
                stabilizationLevel = stabilization
                prefs.stabilisation = stabilization
                view?.let { v ->
                    v.brushType = type
                    v.brushSize = sizeDp * v.resources.displayMetrics.density
                    v.brushOpacity = opacity
                    v.stabilizationLevel = stabilization
                    v.tool = ToolKind.BRUSH
                }
                selected = ToolKind.BRUSH
                showBrushSettings = false
            },
            onDismiss = { showBrushSettings = false },
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    if (showSettings) {
        SettingsScreen(
            prefs = prefs,
            isDarkMode = isDarkMode,
            onToggleDarkMode = onToggleDarkMode,
            onToggleOrientation = if (orientationHonoured) {
                {
                    activity?.requestedOrientation = if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
            } else null,
            openPattern = view?.drawing?.pattern,
            onPatternChosen = { pattern -> prefs.paperPattern = pattern; view?.setPattern(pattern) },
            onOpenAbout = { showSettings = false; showAbout = true },
            onLockModeOn = { activity?.let { LockMode.pin(it) } },
            onProModeChanged = { on ->
                proMode = on
                // Without the panel there is no way to see which layer strokes
                // go to, so leaving pro mode puts them back on the lines layer.
                if (!on) view?.activeLayer = null
            },
            onChooseMode = { showSettings = false; showModeDialog = true },
            onResetAll = {
                scope.launch {
                    // Nothing may be saved under the old id from here on, and a save
                    // that is running or queued must not write its files back after
                    // they are deleted; the new document is paired again below.
                    liveId.value = null
                    onDocumentPaired(null)
                    autosaver.discardAndRun {
                        store.deleteAll()
                        DrawingExporter.clearExports(context)
                    }
                    prefs.resetToDefaults()
                    drawingId = DrawingStore.newId()
                    showSettings = false
                }
            },
            onDismiss = { showSettings = false; hiddenTools = prefs.hiddenTools },
        )
    }

    if (showModeDialog) {
        ModeSelectionDialog(
            initialProMode = proMode,
            initialAskAlways = prefs.askModeOnStartup,
            onSelectMode = { selectedPro, askAlways ->
                proMode = selectedPro
                prefs.proMode = selectedPro
                prefs.askModeOnStartup = askAlways
                if (!selectedPro) view?.activeLayer = null
                showModeDialog = false
            },
            onDismiss = { showModeDialog = false },
        )
    }

    pendingFill?.let { fill ->
        val percent = (fill.fraction * 100).toInt()
        AlertDialog(
            onDismissRequest = {
                view?.cancelFillConfirmation(fill)
                pendingFill = null
            },
            title = { Text(stringResource(R.string.fill_confirm_title)) },
            text = { Text(stringResource(R.string.fill_confirm_body, percent)) },
            confirmButton = {
                TextButton(onClick = {
                    view?.confirmFill(fill)
                    pendingFill = null
                    showFloodUndoPill = true
                }) { Text(stringResource(R.string.fill_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    view?.cancelFillConfirmation(fill)
                    pendingFill = null
                }) { Text(stringResource(R.string.fill_confirm_no)) }
            },
        )
    }
    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text(stringResource(R.string.clear_confirm_title)) },
            text = { Text(stringResource(R.string.clear_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    if (view?.clearCanvas() != false) {
                        showClearConfirmation = false
                        showFloodUndoPill = false
                    }
                }) { Text(stringResource(R.string.clear_confirm_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (showExportDialog) {
        ExportDialog(
            isExporting = isExporting,
            hasReferenceImage = hasReferenceImage,
            // The drawing on screen, not the setting: exporting a cream
            // picture must not produce a white one because the preference
            // has since been changed.
            paperColour = view?.drawing?.paper ?: prefs.paperColour.argb,
            onExportToGallery = { options ->
                view?.let { v ->
                    scope.launch {
                        isExporting = true
                        try {
                            val result = DrawingExporter.saveToGallery(context, v.drawing, options)
                            exportNotice = exportSavedNotice(context, result)
                            showExportDialog = false
                        } catch (e: Exception) {
                            Log.w("MainActivity", "saving to the gallery failed", e)
                            exportNotice = context.getString(R.string.export_notice_export_failed)
                        } catch (e: OutOfMemoryError) {
                            // A large picture on a small device; not an Exception, so it
                            // would otherwise take the app down instead of showing this.
                            Log.w("MainActivity", "saving to the gallery ran out of memory", e)
                            exportNotice = context.getString(R.string.export_notice_export_failed)
                        } finally {
                            isExporting = false
                        }
                    }
                }
            },
            onShare = { options ->
                view?.let { v ->
                    scope.launch {
                        isExporting = true
                        try {
                            shareDrawing(context, store, v.drawing, options)
                            showExportDialog = false
                        } catch (e: Exception) {
                            Log.w("MainActivity", "sharing failed", e)
                            exportNotice = context.getString(R.string.export_notice_share_failed)
                        } catch (e: OutOfMemoryError) {
                            Log.w("MainActivity", "sharing ran out of memory", e)
                            exportNotice = context.getString(R.string.export_notice_share_failed)
                        } finally {
                            isExporting = false
                        }
                    }
                }
            },
            onDismiss = { showExportDialog = false },
        )
    }

    if (showLayers) {
        view?.let { LayersDialog(it, onDismiss = { showLayers = false }) }
    }

    if (showReferenceDialog) {
        ReferenceImageDialog(
            hasReference = hasReferenceImage,
            currentOpacity = referenceOpacity,
            isReferenceVisible = isReferenceVisible,
            onImportBitmap = { bitmap, fitMode, opacity ->
                view?.importReferenceImage(bitmap, fitMode, opacity)
                hasReferenceImage = true
                referenceOpacity = opacity
                isReferenceVisible = true
            },
            onUpdateOpacity = { opacity ->
                referenceOpacity = opacity
                view?.setReferenceOpacity(opacity)
            },
            onToggleVisibility = { vis ->
                isReferenceVisible = vis
                view?.setReferenceVisible(vis)
            },
            onRemoveReference = {
                view?.removeReferenceImage()
                hasReferenceImage = false
            },
            onDismiss = { showReferenceDialog = false },
        )
    }

    exportNotice?.let { notice ->
        LaunchedEffect(notice) {
            delay(3000L)
            exportNotice = null
        }
        ExportNoticeBanner(notice)
    }

    if (isLoadingDrawing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2f)
                .clickable { },
            contentAlignment = Alignment.Center,
        ) {
            Surface {
                Text(stringResource(R.string.loading_drawing), modifier = Modifier.padding(32.dp))
            }
        }
    }
    if (showFillIndicator) {
        // Swallows taps as well as showing progress: the canvas already drops
        // every touch during a fill, so without this they land in nothing at
        // all and the child hammers the screen.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(4f)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                .clickable { },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.size(128.dp),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(32.dp),
                shadowElevation = 8.dp,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    // No text: the user cannot read one. A turning ring says
                    // "working" and the dimmed canvas says "not yet".
                    CircularProgressIndicator(
                        modifier = Modifier.size(64.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 8.dp,
                    )
                }
            }
        }
    }

    if (showGallery) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f),
        ) {
            GalleryScreen(
                store = store,
                currentId = drawingId,
                onOpen = { id ->
                    if (id == drawingId) {
                        showGallery = false
                    } else if (view?.canChangeDocument() != false) {
                        drawingId = id
                        showGallery = false
                    }
                },
                onNew = {
                    if (view?.canChangeDocument() != false) {
                        drawingId = DrawingStore.newId()
                        showGallery = false
                    }
                },
            )
        }
    }

    // Direct on-canvas floating brush thickness slider
    SizePicker(
        selectedDp = brushSizeDp,
        colour = colour,
        opacity = brushOpacity,
        visible = !sizeInTopBar && !(drawingInProgress && prefs.hideMenusWhileDrawing) && !showGallery && !isFullScreen,
        onPick = pickSize,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 16.dp, bottom = 16.dp)
            // Never wider than the room left of the rail: in a split-screen or
            // portrait phone window it would otherwise cover the rail's last
            // control, which then cannot be reached (issue #67).
            .widthIn(max = windowWidthDp.dp - Dimens.RAIL_WIDTH - 16.dp)
            .zIndex(1f),
    )
    }
}

/** The palette's own swatch for [argb], or one named after the colour. */
private fun swatchOf(argb: Int, resources: Resources): Swatch =
    Palette.COLOURS.firstOrNull { it.argb == argb }
        ?: Swatch(R.string.picker_mixed_colour, argb, ColourNamer.name(argb, resources))

/** Screen width from which the size slider moves into the top bar. */
private const val SIZE_IN_TOP_BAR_MIN_WIDTH_DP = 900

/** How long a fill may run before the screen admits it is busy. */
private const val FILL_INDICATOR_DELAY_MS = 200L
