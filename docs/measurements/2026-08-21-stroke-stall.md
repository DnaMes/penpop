# Wet stroke stalls for up to 8 frames — measurement record

**Device:** Lenovo TB336FU (`<tablet-serial>`), 2560x1600, 90 Hz, MediaTek.
**Date:** 2026-08-21.

## Symptom

The wet stroke trails the pen by a constant distance and catches up when the
hand slows. Reported repeatedly as "zieht nach" / "träge".

## Method

`adb shell screenrecord` at native frame rate, then every frame extracted with
`ffmpeg -fps_mode passthrough` (~75 fps). For each consecutive pair of frames,
count the pixels inside the canvas that went from light to dark — that is
**newly drawn ink**. A frame with zero new ink means the stroke did not advance
at all in that frame.

The same `adb shell input swipe 400 400 1600 1200 3000` drives both apps, so the
input is identical.

## Result

| App | Max consecutive frames with NO new ink | Pattern |
| --- | --- | --- |
| Fossify Paint (`org.fossify.paint`) | **0** | `4 7 5 1 9 10 4 1 3 3 2 3 3 2 3 3 2 …` |
| PenPop | **8** | `0 0 0 0 0 0 0 0 … 332 … 1618` |

Fossify advances the stroke on *every* frame, by a small and steady amount.
PenPop freezes for up to 8 frames (~107 ms at 75 fps) and then commits a burst
of 200-1600 pixels at once.

**This rules out the device.** Same tablet, same display refresh rate, same
SoC, same synthetic input, same measurement — one app is smooth and one stalls.

## What this rules out

Everything below was measured and does **not** explain the stall:

| Hypothesis | Measurement | Verdict |
| --- | --- | --- |
| Motion prediction missing | now wired; 128 predictions/stroke, 8 ms ahead, `PREDICTED_ADD` with negative end-to-end | real fix, but stall remains |
| `onDraw` re-uploading layer bitmaps | 0.1 ms, ~4 calls per stroke; wet strokes bypass it | not the cause |
| Slider overlay intercepting input | no measurable change | not the cause (still fixed) |
| Debuggable build overhead | 22 ms vs 23 ms release | not the cause |
| Ink's own latency numbers | `inputToView` 2-5 ms, end-to-end 5-9 ms | **misleading** — measures draw-call completion, not pixels on glass |
| Ink's HWUI path (`useHighLatencyRenderHelper = true`) | stalls got **worse**: 27 frames | reverted |

`dumpsys SurfaceFlinger` shows two `CanvasInProgressStrokesRenderHelperV33`
surfaces; one runs at 120-164 fps while the second sits at 0.06-3.89 fps with
buffer durations over 12 seconds. That looked like the smoking gun and is not
one on its own — forcing the other render path made things worse.

## Where that leaves it

The stall is in `androidx.ink`'s front-buffered rendering, or in how this app
hosts it, and not in the app's own drawing code. Fossify draws with a plain
`Canvas` on an ordinary `View` and is smooth on the same hardware.

Note the input type: the stall is reported by the user primarily with a
**stylus**. All the synthetic measurements above use `TOOL_TYPE_FINGER`, which
may take a different path inside Ink.


## Root cause, found in ink's own source

`androidx.ink` renders wet ink into **two alternating SurfaceControl buffers** —
the two `CanvasInProgressStrokesRenderHelperV33` layers visible in
`dumpsys SurfaceFlinger`. When a stroke cohort finishes:

1. `InProgressStrokesManager.handOffFinishedStrokes()` sets
   `newCohortStartAwaitingHandoff = true`.
2. While that flag is set, the render thread's `onDraw` **returns without
   drawing**. Its own comment: *"there's no point in continuing with draws
   until the call to onStrokeCohortHandoffToHwuiComplete"*. This is literally
   the code path that produces frames with no new ink.
3. The flag is cleared by a **hardcoded 500 ms timeout** in
   `CanvasInProgressStrokesRenderHelperV33`, justified in-source by reasoning
   in **60 Hz** vsync periods ("1-5 vsync periods... about 16-80ms"). This
   tablet runs at **90 Hz**. Upstream carries a TODO to replace the timeout
   with a real `addTransactionCompletedListener` fence.

So the stall is by design in the library, on a timer tuned for a different
refresh rate — not a device fault and not this app's drawing code.

## What the handoff debounce actually buys

`InProgressStrokesView.handoffDebounceTimeMs` defaults to **0 ms**, which reads
like "no delay" and means the opposite: a handoff is attempted after *every*
completed cohort, so the pause is paid as often as possible.

Measured by logging gaps between consecutively rendered samples:

| Test | debounce | gaps | largest gap |
| ---- | -------- | ---- | ----------- |
| five separate strokes | 0 ms | 4 | 72 ms |
| five separate strokes | 250 ms | 4 | **57 ms** |
| one continuous 6 s stroke | 0 ms | **0** | — |
| one continuous 6 s stroke | 250 ms | **0** | — |

Set to 250 ms. It is a real improvement in gap *size* and honestly not a cure:
the gap *count* is unchanged.

**The single-stroke result is the important one.** A six-second uninterrupted
stroke shows zero gaps at either setting. The pause happens *between* strokes,
at the handoff — not while a stroke is being drawn.

That does not match "the line trails the pen during a stroke", so either the
remaining lag has a second cause, or the synthetic `adb input swipe` used here
does not reproduce what a real stylus does. The user reports the lag primarily
with a **stylus**; every measurement in this document used `TOOL_TYPE_FINGER`.

## Tried and rejected: ink 1.1.0-alpha07

Its changelog names a fix in `CanvasInProgressStrokesRenderHelperV33`, the very
class that stalls here, so it looked worth a try. It does not compile against
this app, and the breakages are exactly the levers this file relies on:

- `handoffDebounceTimeMs` is **`internal`** in 1.1.0-alpha07 — the one setting
  that measurably shrank the gap is no longer reachable from outside the library.
- `useHighLatencyRenderHelper` no longer exists.
- `ExperimentalLatencyDataApi` was renamed to `ExperimentalInkLatencyDataApi`,
  which is a trivial fix, unlike the two above.

Tried on a throwaway branch and abandoned; the app stays on **1.0.0**. Worth
re-testing when 1.1.0 stabilises, but only if `handoffDebounceTimeMs` becomes
public again or the underlying 500 ms timeout is replaced by the transaction
fence upstream has a TODO for.

## Still to try

- Google's own reference sample (`github.com/android/cahier`) uses the Compose
  `InProgressStrokes` composable from `ink-authoring-compose`, not
  `InProgressStrokesView` inside an `AndroidView` as this app does. Whether the
  interop path costs anything here is untested.

  `androidx.ink:ink-authoring-compose:1.0.0` **does** exist and resolves. Its
  entry point is a composable, and decompiling it shows the signature takes a
  `Brush`, two matrices, a `Path`, a `TextureBitmapStore` and a finished-strokes
  callback — and **no prediction parameter**: it owns input handling itself.

  So this is not a drop-in swap. It would replace `DrawingView`'s touch
  handling, the gesture-ownership latching, the eraser and bucket routing, and
  the `MotionEventPredictor` wiring added today. Worth doing only if a real
  stylus confirms the interop path is the remaining cause; it is a rewrite of
  the input layer, not a configuration change.
- A measurement driven by a **real stylus** rather than `adb input swipe`.
  Everything in this document used `TOOL_TYPE_FINGER`.


## Synthetic input cannot reproduce the reported lag

Attempted with `adb shell input stylus swipe`, which produces genuine
`TOOL_TYPE_STYLUS` events rather than finger events:

| Source | rendered samples | gaps > 25 ms | time behind the pen (avg / max) |
| ------ | ---------------- | ------------ | ------------------------------- |
| `touchscreen` | 710 | 0 | 2 ms / 28 ms |
| `stylus` | 1060 | 0 | 0 ms / 32 ms |

Measured over 467 and 690 samples respectively, where "time behind" is the
interval from the OS detecting a sample to that sample's draw calls finishing —
the quantity a user perceives as a distance, because the pen keeps moving
during it.

Both sources come out clean. Synthetic swipes move at a perfectly constant
velocity and carry no pressure, tilt or batching, so they do not exercise
whatever the real hardware does. **Every conclusion in this document about the
absence of lag is therefore bounded by that limitation.** The stall counted
from the screen recording is real; the "it measures fine" results are not
evidence that a real stylus is fine.

## The decisive comparison: same tablet, same swipe, both apps

`dumpsys gfxinfo`, reset before each run, `adb shell input swipe 500 500 1800 1200 2000`:

| | Fossify Paint | PenPop |
| --- | --- | --- |
| Total frames rendered | **364** | **7** |
| Janky frames | **0 %** | **43 %** |
| 50th percentile frame | **5 ms** | **22 ms** |
| Slow UI thread | 0 | 1 |
| Slow bitmap uploads | 0 | 1 |

Fossify draws **52x more frames**, none of them janky, at a quarter of the
frame time.

Its canvas is `org.fossify.paint.views.MyCanvas` — an ordinary `View`. It has
**no SurfaceView at all**: `dumpsys SurfaceFlinger --list` shows only the
activity's own layer. PenPop, by contrast, carries three extra ink layers
(the `SurfaceView` plus two `CanvasInProgressStrokesRenderHelperV33` buffers).

## What this settles

The stylus is fine: an active Lenovo pen on `deviceId=4`, `TOOL_TYPE_STYLUS`,
delivering **268 Hz**. Ink renders **265 Hz** of those. Nothing is dropped
between input and ink's draw calls, and ink's own instrumentation reports 2-5 ms
input-to-view.

And yet the app produces 7 frames where Fossify produces 364. So the loss is
after ink's draw call and before the display — inside its front-buffered path —
and no amount of tuning the app's own code reaches it. Every measurement in the
sections above is consistent with this and none of them contradicted it; they
were simply looking in the wrong layer.

The brush was ruled out separately: the user tested the marker nib against the
pressure pen and reported no difference.

## Conclusion

This is not a parameter to tune. `androidx.ink`'s front-buffered rendering is
the wrong architecture for this app on this device, and the apps that are smooth
here do not use it. Fossify achieves 5 ms frames with a plain `View`, a `Path`
and `invalidate()`.

## Closing #3: the stylus measurement (2026-09-24)

`androidx.ink` is gone from the wet path (`WetStroke` draws with
`Canvas.drawPath()`), so the handoff stall above cannot recur. What is left to
rule out is ordinary main-thread frame starvation on a long, fast stroke, which
would look identical to the user.

`scripts/measure-stroke-stall.py` automates the method from *Method* above and
takes a recording made by hand, with the real stylus:

```sh
adb -s <serial> shell screenrecord --time-limit 20 /sdcard/stroke.mp4
# draw one fast, uninterrupted stroke while it records
adb -s <serial> pull /sdcard/stroke.mp4
scripts/measure-stroke-stall.py stroke.mp4 --crop WxH+X+Y   # canvas only
```

Exit code 0 means no run of frames without new ink: **close #3**. Exit 1 means
a stall remains: reopen it as a different bug, with the printed run lengths.
Keep the pen moving; a pause by the hand counts as a stall to the script.

The script itself was checked against two synthetic videos — a smooth line
(longest run 0, exit 0) and the same line with five frozen frames (longest run
5, exit 1). It has **not** yet been run on a real recording.

`ANDROID_SERIAL` rules apply: the tablet is a personal device: ask its user first.
