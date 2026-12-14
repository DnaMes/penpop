# Frame budget on the Lenovo, and what sharp zoom looks like (2026-10-05)

Device: Lenovo TB336FU, 90 Hz, 2560x1600 landscape, Android 16. Owner-approved use
of the tablet for this session. `dumpsys gfxinfo` after a fixed `adb shell input
swipe` diagonal (300,400 → 2000,1300). The app was installed with `install -r`
(data kept); the test strokes were removed with Undo and the canvas compared
pixel-equal to the screenshot taken before.

## Mirror drawing (#32), build `df8c834`

| Case | Frames | Median | p95 | Janky | Janky (legacy) |
|---|---|---|---|---|---|
| mirror off, 1.5 s, x3 | 260-278 | 8 ms | 10-13 ms | 0-0.38 % | 0.7-2.3 % |
| mirror on, 1.5 s, x3 | 270-276 | 8 ms | 10-12 ms | 0-0.37 % | 0-1.5 % |
| mirror on, 6 s | 1078 | 8 ms | - | 0.09 % | 0.19 % |

The issue's limit is median 8 ms and legacy jank 0.2 %. Mirroring is no worse than
not mirroring; the 6 s case sits at the limit's own figures.

## Sharp zoom (#23 phase 4)

`docs/measurements/2026-10-05-sharp-zoom-before-after.png`: the same stroke edge,
zoomed in on an emulator (redroid, API 33), at 8x magnification of the
screenshot. Left: the layer bitmap scaled up, before (stepped and soft). Right:
the stroke log replayed at screen resolution, after.

What the code does per frame: one more nullable check for the LINE layer, and one
`drawBitmap` of a view-sized bitmap when a sharp render is current. The replay
itself runs 150 ms after the view stops moving, off the main thread, and is
abandoned as soon as a newer job replaces it.

**Not measured on the tablet with this build.** The tablet was locked by the
system when the lock-mode test unpinned it, and multi-touch cannot be synthesised
from the shell on it (`ZoomOnDeviceTest` explains why), so the zoomed-in frame
time needs a person to pinch. The 1x numbers above are unaffected by the change
beyond the nullable check.

## Paper grain on pencil and charcoal (#24)

Same tablet, same swipe (300,400 → 2000,1300), measured one after the other with
PenPop in front and the other session's app stopped (an earlier attempt was
discarded: another session's game came to the front mid-run). 90 Hz, so a frame
has 11.1 ms. Median ms / legacy jank % for 1.5 s, 1.5 s, 6 s; p99 where it matters.

| Build | Pencil | Charcoal | Pen (reference) |
|---|---|---|---|
| before the grain (`cc4a178`) | 10 / 10 / 9 ms; 4.5 / 3.1 / 0.6 % | 8 / 8 / 8 ms; 0.7 / 1.5 / 0 %; p99 14-18 | |
| grain also on the live tail (A) | 10 / 10 / 10 ms; 3.8 / 5.2 / 1.3 % | 8 / 9 / 9 ms; 2.2 / 2.3 / 0.6 %; **p99 40 / 42 / 15** | 7-8 ms; 0-1.5 % |
| grain only when frozen and dried (B) | 12 / 9 / 9 ms; 10.4 / 5.4 / 0.6 % | 8 / 8 / 8 ms; 1.5 / 1.5 / 0.4 %; p99 15 / 18 / 13 | 7 ms; 0-0.7 % |

Findings, stated as what the numbers show:

- **Pencil costs about 10 ms at the median with or without the grain**, against
  7-8 ms for the pen. That is its existing blur mask and corner effect, not the
  grain; it is above the 8 ms the issue set for the pen and is a separate thing
  to look at (the first 1.5 s run of B at 12 ms is warm-up, the others match).
- **On charcoal, the grain on the live tail produced frame spikes** (p99 40-42 ms
  against 14-18 ms). Drawing the tail plain (B) removes them and costs nothing
  measurable elsewhere, so B is the shipped behaviour (`Grain.liveTail = false`).

### Pencil without the blur (#24), measured the same way

The pencil's extra cost was the blur mask filter, not the grain. Three builds,
pencil only, adb swipe 1.5 s x3 and 6 s, one after the other; "M again" repeats the
first build at the end as a noise check.

| Build | median (1.5 s x3, 6 s) | p90 | legacy jank |
|---|---|---|---|
| M: blur + corner effect (before) | 9 / 9 / 9, 9 ms | 13-15 ms | 3.9 / 1.5 / 7.3 %, 1.5 % |
| M again | 10 / 9 / 9, 9 ms | 13-14 ms | 3.0 / 5.4 / 4.4 %, 0.9 % |
| P1: no blur, corner effect kept (**shipped**) | 8 / 8 / 8, 8 ms | 9-10 ms | 2.4 / 1.5 / 0.8 %, **0 %** |
| P2: no blur, no corner effect | 8 / 7 / 7, 7 ms | 9-10 ms | 2.2 / 0.8 / 1.5 %, 0.2 % |

P1 brings the pencil to the pen's 8 ms; the corner effect is kept because it costs
about half a millisecond and gives the line its shape.

### Zoomed in, drawing (#23)

`FrameBudgetOnDeviceTest` (run with `am instrument`, never Gradle's connected
task) zooms inside the app's own process and reads `dumpsys gfxinfo` back. The
harness costs frames of its own (every event is a `runOnMainSync`), so its absolute
numbers are higher than the adb swipes above and only comparisons inside it mean
anything. Real jank ("Janky frames", not the legacy count) was 0-0.03 % in every
run. The second-stroke-during-the-render case, with the sharp render on and off,
each twice, varied more between rounds (5-26 % legacy) than between on and off:
no cost can be attributed to the sharp render.

Images: `2026-10-05-grain-1x-and-zoomed.png` (left 1x, right 8x zoomed with sharp
lines; pencil on top, charcoal below, each shaded twice).
