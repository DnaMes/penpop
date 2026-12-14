// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
package com.erdlabs.penpop.probe

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.max

private const val TAG = "StylusProbe"

/**
 * Diagnostic for what this digitiser actually reports. Measured, not assumed.
 *
 * The first run of this probe (docs/measurements/2026-08-20-stylus-probe.md)
 * answered what a pen and a finger look like, and concluded that palm rejection
 * is handled in hardware. That conclusion holds only for the case it tested:
 * a palm resting *while an active stylus is already in contact*. The palm never
 * reached the application layer there.
 *
 * #25 is the case it did not test. A palm resting with the pen **off** the
 * glass, or landing **before** the pen, arrives as an ordinary finger and the
 * app draws with it. This version measures the three things that decide what to
 * build for it:
 *
 * 1. **Does the pen announce itself before touching?** Hover events would make a
 *    proximity gate possible; without them the gate can only be time-based.
 * 2. **How long is the gap between the last stylus sample and a finger DOWN?**
 *    That is the N in "ignore finger input for N ms after the pen". A palm that
 *    lands while drawing should show a small gap; a deliberate finger touch a
 *    large one. If the two overlap, the gate cannot separate them.
 * 3. **Do touch major/minor separate a palm from a fingertip?** The fallback for
 *    the passive pen, which reports as FINGER and is therefore invisible to any
 *    tool-type rule. The earlier run found `size` useless for this; these axes
 *    are a different question and are checked separately.
 *
 * Operating it: pick the scenario with the button, perform it in the black area,
 * then press SUMMARY. The summary goes to the screen and to logcat under
 * "StylusProbe", which is what gets pasted into the measurement document.
 */
class StylusProbeActivity : Activity() {

    private lateinit var output: TextView
    private lateinit var summaryView: TextView
    private lateinit var scenarioButton: Button

    private val scenarios = listOf(
        "1 PALM ONLY - rest hand, pen away from the glass",
        "2 PALM FIRST - rest hand, then bring the pen down",
        "3 PALM + PEN - the case measured in August",
        "4 FINGER - one deliberate fingertip tap, no pen nearby",
        "5 PASSIVE PEN - the pen that has no battery",
    )
    private var scenarioIndex = 0

    private var stats = Stats()

    /** Everything one scenario is supposed to answer. */
    private class Stats {
        var events = 0
        var stylusDowns = 0
        var fingerDowns = 0
        var eraserDowns = 0
        var maxPointers = 0
        var cancels = 0
        var flagCanceled = 0
        var hoverEvents = 0
        var hoverToolTypes = mutableSetOf<String>()

        /** Gap in ms between the last stylus sample and each finger DOWN. */
        val fingerAfterStylusMs = mutableListOf<Long>()

        var fingerTouchMajor = mutableListOf<Float>()
        var stylusTouchMajor = mutableListOf<Float>()
        var fingerPressure = mutableListOf<Float>()
        var stylusPressure = mutableListOf<Float>()
        var touchMajorReported = false
    }

    private var lastStylusSampleAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        scenarioButton = Button(this).apply {
            text = scenarios[scenarioIndex]
            setOnClickListener {
                dumpSummary("scenario switched away from")
                scenarioIndex = (scenarioIndex + 1) % scenarios.size
                text = scenarios[scenarioIndex]
                reset()
            }
        }
        val summaryButton = Button(this).apply {
            text = "SUMMARY (also to logcat)"
            setOnClickListener { dumpSummary("summary requested") }
        }
        val resetButton = Button(this).apply {
            text = "RESET"
            setOnClickListener { reset() }
        }

        summaryView = TextView(this).apply {
            setBackgroundColor(Color.DKGRAY)
            setTextColor(Color.WHITE)
            textSize = 12f
        }

        output = TextView(this).apply {
            setBackgroundColor(Color.BLACK)
            setTextColor(Color.GREEN)
            textSize = 10f
            gravity = Gravity.TOP
            text = "Perform the scenario in this area.\n"
        }
        val scroll = ScrollView(this).apply { addView(output) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Without this the status bar sits on top of the scenario button,
            // which is the one control the operator needs between runs.
            fitsSystemWindows = true
            addView(scenarioButton)
            addView(
                LinearLayout(this@StylusProbeActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(summaryButton)
                    addView(resetButton)
                },
            )
            addView(summaryView)
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)

        // The touch listener sits on the scroll area so the buttons stay usable.
        scroll.setOnTouchListener { _, event -> record(event); true }
        reset()
    }

    /**
     * Hover, where the device reports it. A pen that announces itself before it
     * touches makes a proximity gate possible; one that does not leaves only a
     * time-based one, which is why this is worth knowing before any code.
     */
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER,
            MotionEvent.ACTION_HOVER_MOVE,
            MotionEvent.ACTION_HOVER_EXIT,
            -> {
                stats.hoverEvents++
                stats.hoverToolTypes.add(toolName(event.getToolType(0)))
                if (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) {
                    lastStylusSampleAt = SystemClock.uptimeMillis()
                }
                // Enter and exit only, for the same reason MOVE is not logged:
                // a hovering pen produces a continuous stream of them.
                if (event.actionMasked != MotionEvent.ACTION_HOVER_MOVE) {
                    Log.d(TAG, "HOVER ${MotionEvent.actionToString(event.actionMasked)} ${toolName(event.getToolType(0))}")
                }
                append("HOVER ${MotionEvent.actionToString(event.actionMasked)} ${toolName(event.getToolType(0))}\n")
                refreshSummary()
            }
        }
        return super.onGenericMotionEvent(event)
    }

    private fun toolName(toolType: Int): String = when (toolType) {
        MotionEvent.TOOL_TYPE_FINGER -> "FINGER"
        MotionEvent.TOOL_TYPE_STYLUS -> "STYLUS"
        MotionEvent.TOOL_TYPE_ERASER -> "ERASER"
        MotionEvent.TOOL_TYPE_MOUSE -> "MOUSE"
        else -> "UNKNOWN($toolType)"
    }

    @SuppressLint("SetTextI18n")
    private fun record(event: MotionEvent) {
        val now = SystemClock.uptimeMillis()
        stats.events++
        stats.maxPointers = max(stats.maxPointers, event.pointerCount)
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) stats.cancels++
        if ((event.flags and MotionEvent.FLAG_CANCELED) != 0) stats.flagCanceled++

        val isDown = event.actionMasked == MotionEvent.ACTION_DOWN ||
            event.actionMasked == MotionEvent.ACTION_POINTER_DOWN

        val sb = StringBuilder()
        sb.append(MotionEvent.actionToString(event.actionMasked))
        sb.append(" pointers=${event.pointerCount}")
        if ((event.flags and MotionEvent.FLAG_CANCELED) != 0) sb.append(" FLAG_CANCELED")
        sb.append('\n')

        for (i in 0 until event.pointerCount) {
            val tool = event.getToolType(i)
            val name = toolName(tool)
            val touchMajor = event.getAxisValue(MotionEvent.AXIS_TOUCH_MAJOR, i)
            val touchMinor = event.getAxisValue(MotionEvent.AXIS_TOUCH_MINOR, i)
            if (touchMajor > 0f) stats.touchMajorReported = true

            if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
                lastStylusSampleAt = now
                stats.stylusTouchMajor.add(touchMajor)
                stats.stylusPressure.add(event.getPressure(i))
            } else if (tool == MotionEvent.TOOL_TYPE_FINGER) {
                stats.fingerTouchMajor.add(touchMajor)
                stats.fingerPressure.add(event.getPressure(i))
            }

            // Only the pointer that actually went down this event.
            if (isDown && i == event.actionIndex) {
                when (tool) {
                    MotionEvent.TOOL_TYPE_STYLUS -> stats.stylusDowns++
                    MotionEvent.TOOL_TYPE_ERASER -> stats.eraserDowns++
                    MotionEvent.TOOL_TYPE_FINGER -> {
                        stats.fingerDowns++
                        // The number the recency gate would be built on. Only
                        // meaningful once a stylus has been seen at all.
                        if (lastStylusSampleAt > 0L) {
                            stats.fingerAfterStylusMs.add(now - lastStylusSampleAt)
                        }
                    }
                }
            }

            sb.append(
                "  [%d] id=%d %-7s p=%.3f size=%.3f major=%.1f minor=%.1f tilt=%.2f orient=%.2f\n".format(
                    i,
                    event.getPointerId(i),
                    name,
                    event.getPressure(i),
                    event.getSize(i),
                    touchMajor,
                    touchMinor,
                    event.getAxisValue(MotionEvent.AXIS_TILT, i),
                    event.getAxisValue(MotionEvent.AXIS_ORIENTATION, i),
                )
            )
        }

        val line = sb.toString()
        // MOVE is counted but not logged. Logging every sample put roughly two
        // lines per move into logcat, and logcat drops the oldest lines of a
        // chatty process — which ate the first two scenarios of the 2026-09-25
        // run before they could be read. The screen still shows every event.
        if (event.actionMasked != MotionEvent.ACTION_MOVE) {
            Log.d(TAG, line.trimEnd())
        }
        append(line)
        refreshSummary()
    }

    private fun append(line: String) {
        output.append(line)
        if (output.length() > 20_000) output.text = ""
    }

    @SuppressLint("SetTextI18n")
    private fun refreshSummary() {
        summaryView.text = summaryText()
    }

    private fun summaryText(): String {
        val gaps = stats.fingerAfterStylusMs
        val gapText = if (gaps.isEmpty()) {
            "none"
        } else {
            "min=${gaps.min()} max=${gaps.max()} all=${gaps.joinToString(",")}"
        }
        val fingerMajor = stats.fingerTouchMajor.filter { it > 0f }
        val stylusMajor = stats.stylusTouchMajor.filter { it > 0f }
        fun range(values: List<Float>): String =
            if (values.isEmpty()) "not reported" else "%.1f..%.1f".format(values.min(), values.max())

        return buildString {
            append("${scenarios[scenarioIndex]}\n")
            append("events=${stats.events} maxPointers=${stats.maxPointers} ")
            append("downs: stylus=${stats.stylusDowns} finger=${stats.fingerDowns} eraser=${stats.eraserDowns}\n")
            append("cancel=${stats.cancels} FLAG_CANCELED=${stats.flagCanceled} ")
            append("hover=${stats.hoverEvents} ${stats.hoverToolTypes}\n")
            append("finger DOWN after last stylus sample (ms): $gapText\n")
            append("touchMajor finger=${range(fingerMajor)} stylus=${range(stylusMajor)}\n")
            append("pressure finger=${range(stats.fingerPressure)} stylus=${range(stats.stylusPressure)}")
        }
    }

    private fun dumpSummary(reason: String) {
        val text = "=== $reason ===\n" + summaryText()
        Log.i(TAG, text)
        append("\n$text\n\n")
    }

    @SuppressLint("SetTextI18n")
    private fun reset() {
        stats = Stats()
        lastStylusSampleAt = 0L
        output.text = "Perform the scenario in this area.\n"
        refreshSummary()
    }
}
