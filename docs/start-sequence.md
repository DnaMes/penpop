# The start sequence

## What it does now

Every step fades in and out; the numbers are in `LaunchPlan`, the playback in
`SplashActivity`. Decided 2026-10-08 (issue #55).

| t (s) | What | How |
|---|---|---|
| 0 | the system's own splash: an empty window in the backdrop colour | `values-v31/themes.xml` (Android 12+); `windowBackground` before |
| **first start of an installation only** | | `AppPreferences.erdlabsIntroShown`, set when the intro starts; survives "reset settings" |
| 0 to 0.8 | erdlabs mark fades in | `LaunchPlan.ERDLABS`; `R.drawable.erdlabs_mark`, from `the label's brand master (not part of this repository)` |
| to 2.2 | held | |
| to 3.0 | erdlabs fades out (3.0 s is the erdlabs phase, the label's brand rules, section 7) | |
| **every start** (t counted from here) | | |
| 0 to 0.4 | PenPop logo fades in, growing from 90 % | `LaunchPlan.PENPOP` (1.4 s product phase) |
| to 1.0 | held | |
| 1.0 to 1.4 | PenPop fades out; the drawing screen starts here and fades in over it, the two cross-dissolve | `ActivityOptions.makeCustomAnimation` |

The clock starts at the first drawn frame (`Choreographer`), not when the views
are built, so a slow tablet still sees the whole sequence (the label's brand rules, section 7). The
whole first-start sequence is 4.4 s at most, the ceiling in the label's brand rules, section 7.

A tap anywhere skips the whole sequence, not just the current step. With the
system's animation scale at 0 ("remove animations") nothing plays and the erdlabs
intro is not used up. The sequence is silent. `LaunchPlanTest` pins the plan and
the timings, `SplashOnDeviceTest` pins first start, later start and the tap.

## The version

Shown only in Settings > About PenPop (`AboutDialog`), read from
`BuildConfig.VERSION_NAME`. Not on the drawing screen, not on the splash;
`LaunchPlanTest` fails if any other file reads it. Debug builds get the short
commit hash appended (`versionNameSuffix` in `app/build.gradle.kts`), release
builds show the version alone.

## What was wrong (reported in testing, confirmed 2026-10-05)

"First the PenPop logo, then erdlabs, then PenPop again." Confirmed frame by frame
(`docs/measurements/2026-10-05-start-sequence-before.png`, recorded with
`screenrecord` on an API 33 instance):

1. On **Android 12 and later** the system shows a splash screen *before* the first
   activity: the launcher icon on the window colour. Nothing in the project
   configured it, so it showed the PenPop icon. That is the first PenPop.
2. `SplashActivity` then faded erdlabs in and out.
3. Then it faded PenPop in and cut to the app. That is the second PenPop, and the
   missing fade-out.

The fix for 1 is not to remove the system splash (it cannot be removed) but to make
it empty: our backdrop colour and a transparent icon. After
(`docs/measurements/2026-10-05-start-sequence-after.png`): empty backdrop, erdlabs,
PenPop, app.

Also fixed on the way: both logos shipped as 224 and 300 px PNGs in a single density
bucket, so on a 2560 px tablet they were scaled up several times. They are now one
1024 px file each in `drawable-nodpi`, shown at a size taken from the screen.

## The logos

* **erdlabs**: `app/src/main/res/drawable-nodpi/erdlabs_mark.png`, from the label's
  brand master (not part of this repository, real transparency), scaled to fit by
  `scripts/build-logo.py`; the mark is not recoloured.
* **PenPop**: a new hand-drawn vector, `art-source/brand/penpop_logo.svg`, replacing
  the earlier generated icon with its pale tile. Crisp at any
  size, no tile, and one source for the splash, the launcher icon (round, square,
  adaptive) and the one-colour themed icon.

`python3 scripts/build-logo.py` regenerates every PNG from those masters;
`--check` reports drift.

## Measurements

The six screenshots under `docs/measurements/2026-10-08-launch-*.png` were recorded
for issue #55 with a 2.8 s erdlabs phase (not re-recorded after the change to
3.0 s). They show the sequence and the About version line, and are not a timing record.
The timings above come from `LaunchPlan`, not from those frames.

## Re-recording it

```sh
adb -s <emulator> shell screenrecord --time-limit 9 --size 960x540 /sdcard/start.mp4 &
adb -s <emulator> shell am start -n com.erdlabs.penpop/.SplashActivity
adb -s <emulator> pull /sdcard/start.mp4 && ffmpeg -i start.mp4 -vf fps=5 f%02d.png
```
