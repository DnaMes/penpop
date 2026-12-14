# Adaptive layout: portrait and multi-window (issue #67)

**Date:** 2026-11-17
**Device:** emulator `<emulator-host>:5572` (redroid, Android 13 / API 33, 1080x1920, 420 dpi,
smallest width 411 dp), debug build of this branch. No `wm size` or `wm density` override was used;
the screenshots are real captures (`adb exec-out screencap -p`) of the platform's own window sizes.

| Screenshot | What it shows |
|---|---|
| `2026-11-17-adaptive-layout-portrait-emulator-api33.png` | Portrait, the device's natural orientation, which the old `sensorLandscape` lock forbade (411 dp wide). One-column rail with ten quick colours and the "more colours" button, the paper fills the width, the brush-size pill stops short of the rail so the rail's last control stays reachable, the top bar's control group scrolls (the export button is cut at the group's edge) while lock and settings stay at the far end. |
| `2026-11-17-adaptive-layout-landscape-emulator-api33.png` | The same build rotated to landscape (`user_rotation 1`): the two-by-three tool grid, six quick colours and the full top bar as before. |
| `2026-11-17-adaptive-layout-multiwindow-360dp-api33.png` | Real multi-window task of 945 px (about 360 dp) next to the launcher, with the drawing created after the resize (`pm clear`, resize, then "Profi"), so the paper size comes from `availableWidth()` in that window: paper left margin 52 px, right margin 52 px to the rail, no dead band. One-column rail, ten colours, "more colours" visible, size pill clear of the rail. |
| `2026-11-17-adaptive-layout-multiwindow-360dp-dialog-api33.png` | The mode dialog ("Wer malt heute?") in the same window: the cancel button keeps its width and the checkbox label wraps instead (before the fix "Abbrechen" wrapped letter by letter). |
| `2026-11-17-adaptive-layout-splash-multiwindow-360dp-api33.png` | Splash in the same window, on a first start; the mark is sized from the window (0.58 of 945 px), not the 1080 px display. |
| `2026-11-17-adaptive-layout-splash-multiwindow-220dp-api33.png` | Splash after a resize *during* the splash to 577 px (about 220 dp): the mark shrank to the new window, which is what `onConfigurationChanged` / `resizeMark` do. |
| `2026-11-17-adaptive-layout-multiwindow-220dp-api33.png` | The narrowest window the platform allows for this activity (577 px, about 220 dp), a limit shot: rail, paper and top bar still work, but the size pill is squeezed to a few dp and the mode dialog breaks words. Not a supported width, see Limits. |
| `2026-11-17-adaptive-layout-open-drawing-1-full-1080px-api33.png` | An already open drawing, window 1080 px (411 dp) wide: five strokes (two blue lines along the left and top edge, a black diagonal, a red vertical, a short red slanted line, a short blue horizontal), asymmetric on purpose so a shift or crop shows. See "Resizing an open drawing". |
| `2026-11-17-adaptive-layout-open-drawing-2-resized-945px-api33.png` | The same open drawing after `am task resize` to 945 px (about 360 dp): every stroke is there, the paper shrank to fit the narrower window and sits lower, centred in the free height. |
| `2026-11-17-adaptive-layout-open-drawing-3-resized-577px-api33.png` | After a further resize to 577 px (about 220 dp, the platform limit): all strokes still there on a smaller paper. The size pill is squeezed, the known limit below. |
| `2026-11-17-adaptive-layout-open-drawing-4-back-1080px-api33.png` | Back at 1080 px: pixel-identical to the first state (a pixel diff of the two PNGs has an empty bounding box). |

## How the multi-window state was produced

`am start --windowingMode 6 -n com.erdlabs.penpop/.SplashActivity` puts the task in
`multi-window` mode, but the redroid image has no SystemUI split divider, so the task kept the
full-screen bounds. The bounds were then set with the platform's own task command,
`am task resize <task> 0 0 945 1920` (and `... 577 1920`). The activity receives a genuine
configuration change (`w`/`h` in dp shrink, `mWindowingMode=multi-window`), which is the same
signal a split-screen divider produces; this is not a resized display.

## Resizing an open drawing (issue #91)

Method: debug build of this branch, `am start --windowingMode 6 -n com.erdlabs.penpop/.SplashActivity`
after `pm clear` (the app opens straight into a blank drawing), strokes drawn with `adb shell input
swipe`, then `am task resize <task> 0 0 945 1920`, `... 577 1920` and `... 1080 1920` with a
screenshot after each (3 s wait). Task, drawing and process were never restarted between the shots.

Result: **nothing is lost or misplaced.** All five strokes are present in every state, in the same
place relative to the paper. The paper scales with the window (the whole drawing stays visible and
is centred in the free height, no cropping, no scrolling), and returning to 1080 px restores the
first screenshot exactly (identical pixels). The size pill and the top bar are the only parts that
visibly change, as in the earlier shots.

Observation, not a finding: in this run the first two swipes after launch (a horizontal line
along the top and a vertical one along the left edge) left no stroke, while the same two lines
drawn a few seconds later did; the paper's top edge had moved from 266 px to 293 px between
launch and that point because the status bar appeared. The cause was not isolated and it did not
recur during the resize steps, so it is recorded here as unexplained, not as an app defect.

The rotate-setting check from the same issue (display size instead of window size) cannot be
observed on this API 33 instance: the setting is only hidden from Android 16, so the branch is
covered by `OrientationPolicyTest` (including a 411 dp window on an 800 dp display) and NOT
VERIFIED on a device.

## Limits

- The emulator is API 33. Android 16's rule that ignores orientation and resizability on a 600 dp
  display cannot be reproduced there, so tablet-sized (sw >= 600 dp) layouts are covered by the
  JVM tests (`RailMetricsTest`, `OrientationPolicyTest`, `WindowSizeTest`) and the Roborazzi
  screenshots only. The earlier API 36 emulator shots were replaced by this evidence.
- `am task resize` stands in for the split divider, which the emulator image lacks. Only a 1-column
  rail was observed in multi-window; a short *and* narrow window (2- or 3-column rail plus the
  size pill) was not captured.
- Below roughly 320 dp the mode dialog's cards break words and the size pill is squeezed; the
  220 dp shot shows it. Not fixed here.
- Roborazzi: the 640x360 Pro top bar changed on purpose (two baselines re-recorded). The old
  layout overflowed the bar by about 12 dp so that lock and settings sat flush at the edge; with
  the padding honoured the dark-mode toggle is clipped at 640 dp and reachable by scrolling.
