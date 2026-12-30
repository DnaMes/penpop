<p align="center">
  <img src="docs/images/icon.png" width="128" alt="PenPop icon">
</p>

<h1 align="center">PenPop</h1>

<p align="center">
  A drawing app for Android tablets and styluses, designed first for young children.
</p>

<p align="center">
  <a href="https://github.com/DnaMes/penpop/actions/workflows/ci.yml"><img alt="CI status" src="https://github.com/DnaMes/penpop/actions/workflows/ci.yml/badge.svg"></a>
  <a href="https://github.com/DnaMes/penpop/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/DnaMes/penpop"></a>
  <a href="LICENSE"><img alt="Licence: GPL-3.0-or-later" src="https://img.shields.io/github/license/DnaMes/penpop"></a>
  <a href="#requirements"><img alt="Android 10 or later" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white"></a>
</p>

PenPop runs fully offline and asks for no permissions.

It exists because bucket fill in comparable open-source apps does not work
reliably on hand-drawn shapes: the colour leaks across the canvas through a
one-pixel gap in the outline, or it stops at the antialiased edge and leaves a
white halo. PenPop treats reliable filling as the core feature.

PenPop is a non-commercial hobby project of the [erdlabs](https://erdlabs.com)
label. It is free software under GPL-3.0-or-later.

![A finished drawing: a house, a sun and a fence, every closed area coloured in](docs/manual/02-overview.png)

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/manual/01-workspace.png" alt="Start dialog: Kids or Pro"><br>Start: Kids or Pro</td>
    <td align="center" width="33%"><img src="docs/manual/05-brush-menu.png" alt="Brush menu with five brushes"><br>Five brushes, with size, opacity and smoothing</td>
    <td align="center" width="33%"><img src="docs/manual/17-mirror.png" alt="A butterfly drawn with mirror drawing"><br>Mirror drawing</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/manual/10-layers.png" alt="Layers dialog in Pro mode"><br>Pro mode: layers</td>
    <td align="center"><img src="docs/manual/11-template.png" alt="Template dialog with 30 tracing templates"><br>30 tracing templates and your own photos</td>
    <td align="center"><img src="docs/manual/16-dark-mode.png" alt="Dark app chrome with white paper"><br>Dark mode; the paper keeps its colour</td>
  </tr>
</table>

Screenshots show the 0.9.0 release build; the interface is shown in English.

## Status

Version 0.9.1 is the current release; 0.9.0 was the first public one. What changed is in
[CHANGELOG.md](CHANGELOG.md), and open items are in [HANDOFF.md](HANDOFF.md).

## Manual

An illustrated manual for parents and children covers the first start, every
tool, saving and the grown-up settings:

- [User manual (English)](docs/MANUAL.md)
- [Anleitung (Deutsch)](docs/MANUAL.de.md)

## Features

- Stylus input with pressure. Five brushes: pen, paintbrush (soft, wet), pencil,
  charcoal and fountain pen. Pencil and charcoal have a paper grain.
- Raster layers. Pro mode adds up to four extra layers that can be hidden,
  faded and reordered.
- Brush, eraser and bucket fill. The bucket fill is the five-stage fill described
  below.
- Straight lines, rectangles, circles and triangles, with snapping to the points
  already drawn.
- Text, undo and redo, and mirror drawing from the brush menu.
- Tracing templates: 30 outline drawings to draw over, and your own photos as a
  reference image.
- Paper colour and pattern per drawing (lines, squares, big squares, dots,
  triangles).
- Twelve quick colour swatches and a full colour mixer; a colour tool that picks
  up a colour or swaps colours in a drawing.
- Optional two-finger zoom, with a sharp re-render once zoomed in.
- Palm rejection that can be switched off.
- Autosave with a multi-drawing gallery. Export and share as PNG or SVG; in SVG
  the lines of a drawing made with the stroke record are vector paths.
- A start question for the workspace, Kids or Pro ("Who is drawing today?"). A
  full-screen mode shows only the paper, with a palette that opens where the pen is
  held still, and a system screen-pinning option in the grown-up settings keeps the
  child in the app.
- Light and dark theme, a settings screen, and an About dialog with the version.
- German and English interface.

## Requirements

- Android 10 (API 29) or later. `minSdk` is 29, `targetSdk` is 36.
- For a build from source: JDK 21 and the Android SDK with platform 37.

## Download and install

Get the newest release from the
[latest release page](https://github.com/DnaMes/penpop/releases/latest). Each release
carries the signed APK, `penpop-<version>.apk`, and a `SHA256SUMS` file. Download both
into the same folder and check the APK before you install it:

```sh
sha256sum -c SHA256SUMS --ignore-missing
```

The command prints `penpop-<version>.apk: OK` when the file is intact.

Then open the APK on the device. Android asks once to allow installs from this
source. Updates keep your drawings as long as the new APK is signed with the same
key as the one installed; a different key means a reinstall, and a reinstall
removes the drawings because backup is off.

## Build from source

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/Android/Sdk      # the directory that contains platforms/

./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.erdlabs.penpop/.SplashActivity
```

`SplashActivity` is the entry point; it hands over to `MainActivity`. It plays
the erdlabs mark once per installation, then the PenPop logo on every start. A
tap skips it, and with system animations off nothing plays. The version is
shown in Settings > About PenPop; debug builds append the short commit hash.
Details: [docs/start-sequence.md](docs/start-sequence.md).

Release builds are signed with an upload key that is never in the repository.
See [CONTRIBUTING.md](CONTRIBUTING.md) and [RELEASE.md](RELEASE.md).

## Tests

```bash
./gradlew :app:testDebugUnitTest                              # JVM tests, no device
ANDROID_SERIAL=<serial> ./gradlew :app:connectedDebugAndroidTest   # on-device tests
scripts/check.sh                                              # both, where a device is available
```

The `fill` and `document/history` packages, and `canvas/CanvasTransform`, have no
Android imports at all, so their tests run as plain JVM tests. Anything that can
differ between the JVM and Android is tested on a device: Android's regex engine
is ICU, and `BitmapFactory` returns immutable bitmaps. Robolectric's bitmaps are
writable, so no unit test can catch the second one.

### Screenshot tests (Roborazzi)

`app/src/test/kotlin/com/erdlabs/penpop/screenshots/` renders each screen on its
own (mode dialog, settings, export dialog, gallery, colour picker, top bar with
the tool rail, About, the failure notices) and compares it with a baseline PNG in
`app/src/test/screenshots/<language>-<size>/`. The screens are German and
English, at 640x360 dp and 1280x800 dp, xhdpi.

```bash
./gradlew recordRoborazziDebug   # write the baselines after an intended UI change
./gradlew verifyRoborazziDebug   # fail when a screen no longer matches its baseline
```

Baselines are rendered on the JVM, so a font or Compose version bump changes
them; review the diff and record again.

## Permissions and privacy

PenPop requests no permissions. The release APK declares no permission of its
own. The only entry that `aapt2 dump permissions` lists is
`com.erdlabs.penpop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which the Android
build adds for the app's own internal broadcast receiver; it grants access to
nothing outside the app and you are never asked to approve it.

Saving to the gallery uses MediaStore's scoped storage, which needs no permission
on Android 10 and later. The app has no network permission, contains no
advertising, analytics or crash reporting, and does not transmit your drawings.

To check this yourself, read the built APK rather than the source manifest,
because dependencies add permissions through the manifest merger:

```sh
aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk
```

The full privacy statement is in [PRIVACY.md](PRIVACY.md).

## Architecture

**Raster layers, not vector paths.** Each layer is an ARGB bitmap. The live
stroke is drawn by `WetStroke` straight into `DrawingView.onDraw` with
`Canvas.drawPath()`; a finished stroke composites into a layer bitmap and the
wet stroke is reset in the same frame. `androidx.ink` was used at first and
removed: its front-buffered renderer paused at every stroke handoff, see
`docs/measurements/2026-08-21-stroke-stall.md`. Reliable filling of hand-drawn
shapes is the core of the app, and a vector model is exactly what makes that
hard.

**Two layers for the kid workspace: `PAINT` below `LINE`.** Colour goes underneath
the outline, so filling cannot damage what was drawn. A test asserts that the
LINE layer is byte-identical after every fill.

**Coordinates convert at exactly two boundaries**: on the `Canvas` in `onDraw`,
and as its inverse on incoming touch coordinates. Everything between works in
document space. Converting at only one of the two would make a stroke jump when
the pen lifts.

### The bucket fill, in five stages

1. **Layer targeting**: read the LINE layer to find walls, write to PAINT.
2. **Alpha-aware tolerance**: `tolerance = 127`, the exact per-channel distance
   between white and a mid-grey antialiased pixel. A tolerance of 1 stops at the
   first pixel of the antialiasing ramp and leaves a halo.
3. **Morphological gap closing**: dilate the fence mask so an opening up to
   `gapSize` wide cannot leak. Confined to the real, undilated outline before
   stage 4.
4. **Region dilation**: grow the filled region under the antialiased fringe so no
   white ring remains. It ignores the fence on purpose; LINE composites on top.
5. **Coordinate conversion**: screen to document pixel before anything is
   touched, so the fill hits the right pixel under zoom and pan.

A fill covering more than `runawayThreshold` of the canvas is treated as a
probable leak and asks for confirmation instead of flooding silently.

## Persistence

One directory per drawing under the app's private storage:
`drawings/<id>/` with `manifest.json`, `PAINT.png` and `LINE.png` (and the user
layers in pro mode).

**The layers are separate files on purpose.** Flattening them into one image
would be less code and would remove the guarantee above: after a reload PAINT
and LINE would be one image, and filling could damage the outline again.

Saving is automatic. Writes are debounced by one second, a periodic save runs
every fifteen seconds while there are unsaved changes, and the app flushes when
it is paused. Each file is written to a temporary name, forced onto storage and
renamed into place, and a save that is cut off is finished on the next load.
A drawing that cannot be read is left untouched and a new page is started with a
notice, so a damaged file is never overwritten.

A restored drawing keeps its own dimensions and is letterboxed rather than
rescaled: resampling would smear the antialiased LINE edges that the fill
tolerance is calibrated against.

Commit and load share one lock, so a manifest from one snapshot is never paired
with layer bitmaps from another.

## Backup

Android backup is off (`allowBackup="false"`, with `dataExtractionRules` that
exclude everything). Drawings are not copied to a cloud account or to a new
device. Export or save to the gallery to keep a picture.

## Calibration

These numbers were measured, not guessed. Do not adjust them casually.

| Parameter          | Value          | Why                                                                                                                                                                                                                                                       |
| ------------------ | -------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `tolerance`        | 127            | Exact channel delta between white and mid-grey antialiasing. Swept 0..160: filled area held at the interior through 126, jumped to interior + full grey ring at 127. The provisional 48 left the ring unfilled.                                          |
| `gapSize`          | 3 px @ 320 dpi | Widest outline opening the fill may bridge.                                                                                                                                                                                                               |
| `dilation`         | 2 px @ 320 dpi | How far colour slides under the line fringe.                                                                                                                                                                                                              |
| `runawayThreshold` | 0.50           | Lowered from 0.80: simulated leaks landed near 78% coverage, under the old threshold, so the guard would not have fired.                                                                                                                                  |

**`gapSize` and `dilation` are spatial and scale with screen density**
(`FillConfig.forDensity`). Unscaled they bridge a physically smaller gap on a
denser screen, so an outline that fills cleanly on one tablet could leak on
another.

**`tolerance` and `runawayThreshold` do not scale.** The first is a colour
distance, the second a fraction of area. Scaling either breaks the calibration.

## Devices

Developed and checked on two deliberately different tablets:

|                       | Lenovo TB336FU   | Amazon Fire HD 8  |
| --------------------- | ---------------- | ----------------- |
| Android API           | 36               | 29 (LineageOS)    |
| Resolution            | 1600x2560        | 800x1280          |
| Density               | 320 dpi          | 213 dpi           |
| input-to-pixel median | 5.7 ms           | ~45 ms            |

The app installs, launches, draws and fills correctly on both. The older device is
slower, not broken, so a single latency figure cannot be promised across devices.
The latency figures were measured under `androidx.ink`, before its removal; they
are kept as a record, not as a current promise. Measurements are in
[docs/measurements/](docs/measurements/).

## Hardware facts worth knowing

Measured on a real tablet, not assumed:

- **The passive two-ended pen reports `TOOL_TYPE_FINGER` from both ends**, with
  pressure pinned at 1.000. Flip-to-erase is impossible on this hardware; the
  eraser is a button.
- **The active stylus** reports 365 distinct pressure values over 0.268 to 1.000,
  plus tilt and orientation. Normalise from the observed floor, not from 0.
- **The digitiser suppresses a palm only while the pen is in contact.**
  `PalmGuard` covers the rest by contact geometry and pen hover. The passive pen
  is indistinguishable from a palm.
- On average 2.47 batched historical samples come with each event. The
  `getHistorical*` expansion is required, or about 70% of the input is dropped.

## Known gaps

**The top bar needs `Modifier.zIndex`, and it is load-bearing.** The canvas is an
`AndroidView`, and Compose hands real Android Views to the host `ViewGroup`, which
draws them after everything Compose drew itself. Without the zIndex the canvas
paints over the bar, which still composes and reports its buttons to the semantics
tree while being invisible. `TopBarVisibleOnDeviceTest` reads pixels rather than
semantics for exactly this reason.

**Palm rejection** is on by default (`AppPreferences.palmRejection`; the setting
is "Aufliegende Hand ignorieren"). `PalmGuard` ignores a contact too large for a
fingertip and any finger shortly after the stylus was in range. A device that
reports neither contact size nor touch major gets no rejection and no false
rejection. How it holds with a child's real grip is not yet tested (issue #25).

**There is no parent PIN.** An earlier one was removed because it hid the zoom
switch from the adults it was meant for more than it kept the child out. Only
"Alles zurücksetzen" in settings destroys drawings, and it asks first.

Current open items: [HANDOFF.md](HANDOFF.md).

## Export

PNG is the flattened picture. SVG keeps the layers; what the **line layer** is
inside it depends on the drawing:

| The drawing | Its lines in the SVG |
|---|---|
| made with the stroke record, nothing recoloured by area | **vector paths**: one path per pen stroke, real `<line>`, `<rect>` and `<ellipse>` for shapes, erasing as masks |
| made before the stroke record existed | a picture |
| a colour was changed by tapping an area, or the record does not match the pixels | a picture |

Fills, text and a template stay pictures in every case. The save message says
which one was written and, for a picture, why. Vector strokes are the shape the
brush draws, in one flat opacity, so pencil and charcoal lose their grainy edge in
the SVG. Design notes: [docs/measurements/2026-09-25-vector-export.md](docs/measurements/2026-09-25-vector-export.md).

## Layout

```
app/src/main/kotlin/com/erdlabs/penpop/
  canvas/       DrawingView, WetStroke, CanvasTransform, StrokeDrier, reference/
  document/     Drawing, Layer, LayerRole, StrokeLog, history/
  export/       DrawingExporter, LineExport; vector/ for the SVG line writer
  fill/         BucketFill, ScanlineFill, Morphology, ColorMatch, FillConfig
  gallery/      GalleryScreen
  input/        InputRouter, PalmGuard, PointerEvent
  tools/        Tool, BrushType, EraserTool, BucketTool, Recolour
  persistence/  DrawingStore, DrawingManifest, Autosaver, AppPreferences
  ui/           ToolRail, TopBar, SettingsScreen, dialogs
app/src/debug/  hardware probe activities, not part of the release build
docs/
  measurements/ device measurements and the images behind them
```

## Languages

The interface is in German and English. Every user-visible string is in
`app/src/main/res/values/strings.xml` (English) and
`values-de/strings.xml` (German); a test fails when a key is in one and not the
other.

## Licence

GPL-3.0-or-later, see [LICENSE](LICENSE).
Copyright (C) 2026 André Semek (erdlabs).

Some toolbar icons are taken from or drawn after Google's Material Icons, which
are under the Apache License 2.0 ([LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt)).
[ASSETS.md](ASSETS.md) lists the origin and licence of every image in the repository.

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for
the rules and [AGENTS.md](AGENTS.md) for the build and test commands.
Security problems: see [SECURITY.md](SECURITY.md).

---

## Deutsche Zusammenfassung

PenPop ist eine Zeichen-App für Android-Tablets mit Stift, gedacht vor allem für
kleine Kinder. Sie arbeitet ohne Netzwerk und fordert keine Berechtigungen an. Die Oberfläche
gibt es auf Deutsch und Englisch.

PenPop ist ein nicht-kommerzielles Hobbyprojekt des erdlabs-Labels und steht unter
der GPL-3.0-or-later. Installation: die APK und `SHA256SUMS` aus dem neuesten Release laden,
mit `sha256sum -c SHA256SUMS --ignore-missing` prüfen und installieren. Anleitung für Eltern
und Kinder: [docs/MANUAL.de.md](docs/MANUAL.de.md). Mitarbeit: siehe [CONTRIBUTING.md](CONTRIBUTING.md).
