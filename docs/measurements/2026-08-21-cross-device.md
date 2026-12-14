# Cross-device measurements — 2026-08-21

Two physical tablets, both attached over USB, same debug APK
(`app-debug.apk`, `minSdk 29`, `targetSdk 36`, `compileSdk 37`).

Purpose: establish what actually varies between Android devices, so the app can
be built for "any Android tablet" rather than for the one it was developed on.

## The devices

| | Lenovo TB336FU | Amazon Fire HD 8 |
|---|---|---|
| adb serial | `<tablet-serial>` | `<serial>` |
| Android API | **36** | **29** |
| ROM | stock (TB336FU_EEA) | LineageOS (`lineage_douglas`) |
| Resolution | 1600x2560 | 800x1280 |
| Physical density | 320 dpi | 213 dpi |
| Override density | 272 dpi | — |
| Orientation used | landscape | portrait |

Density ratio between them is **1.5x** (320/213), and the resolution ratio is
**2x** per axis. Any value expressed in raw pixels therefore renders at a
different physical size on each.

## Latency — the low-latency path is API-gated

Measured with `DrawingView.installLatencyLogging()` via
`adb logcat -s InkLatency:D`, using an identical synthetic stroke on both
devices (`adb shell input swipe`, 800ms).

| | Lenovo (API 36) | Fire HD 8 (API 29) |
|---|---|---|
| `inputToView` median | 2.1 ms | ~4 ms |
| `endToEnd` median | **5.7 ms** | **~45 ms** |
| `endToEnd` max | 31.6 ms | 134.5 ms |
| samples | 96 | 62 |

The ~8x difference is expected and explained by the library, not a defect:
`InProgressShapesView` selects `CanvasInProgressStrokesRenderHelperV33` only
when `SDK_INT >= TIRAMISU` (33). The Fire HD 8 at API 29 falls back to
`CanvasInProgressStrokesRenderHelperV21`, the plain-HWUI path with no front
buffer.

**Consequence:** a single latency target cannot be promised across devices. API
33+ devices get the front-buffered path; older ones get HWUI. Both are usable;
they are not equivalent.

### Bearing on issue #1

On the Lenovo the front-buffered pipeline delivers a **5.7 ms median
input-to-pixel** time. That refutes H1 (device front buffer falling back to a
slow path) — 5.7 ms is not slow, and it is far below the ~30 ms threshold the
issue named as the H1/H2 discriminator.

Swapping `pressurePen` for `marker` moved the median from 5.7 ms to 6.0 ms,
i.e. not at all. Brush choice does not change pipeline latency, so if one brush
*feels* better than the other the cause is stroke geometry and taper, not
latency.

Caveat, stated plainly: these are **synthetic finger events** injected by
`adb shell input swipe`, not the active stylus, and no measurement has yet been
paired with the operator's subjective "feels laggy" judgement on a stylus
stroke. The pipeline is proven fast; the stylus path still needs one
operator-in-the-loop run before issue #1 can be closed.

## What renders correctly already

Verified by screenshot on the Fire HD 8 at 800x1280 portrait:

- Paper fills the view exactly; no dead margins.
- Page edge frame visible at the true canvas boundary.
- Stroke lands under the input coordinates.
- Undo/redo controls present and correctly laid out.

`DrawingView.onSizeChanged` creating the document at the view's own size is
therefore genuinely resolution-independent, and it works in both orientations.
This is the part that already generalises.

## What does NOT generalise — raw pixel constants

There is **no density handling anywhere in the codebase**: no `density`,
no `dp` conversion, no `TypedValue.applyDimension`. Every dimension below is a
raw pixel count, tuned by eye on the Lenovo.

| Constant | Location | Value | On Lenovo (320dpi) | On Fire (213dpi) |
|---|---|---|---|---|
| `brushSize` | `DrawingView` | 12 px | 0.95 mm | 1.43 mm |
| `FRAME_WIDTH_PX` | `DrawingView` | 3 px | 0.24 mm | 0.36 mm |
| `gapSize` | `FillConfig.KID_DEFAULT` | 3 px | — | — |
| `dilation` | `FillConfig.KID_DEFAULT` | 2 px | — | — |

The brush and frame are a cosmetic inconsistency: a 50% thicker line on the
Fire, which a child would not notice but which makes the app feel different on
each device.

`gapSize` and `dilation` are the serious ones. They are the calibrated
gap-closing parameters of the bucket fill — the feature the whole project
exists to make reliable. Expressed in pixels, they close a *physically smaller*
gap on a denser screen. A drawing whose outline gaps close correctly on one
tablet may leak on another, which is precisely the failure mode being designed
out.

`FillConfig.tolerance = 127` is **not** affected: it is a colour-channel
distance, not a spatial measure, and 127 remains the exact white-to-mid-grey
delta on any device.

## Recommendation

Express spatial defaults in **dp**, converted to pixels once against the actual
display metrics, rather than hardcoding pixels. `tolerance` stays as it is.
`runawayThreshold` is a fraction and is likewise unaffected.

`minSdk 29` is worth keeping: the app installs, launches and draws correctly on
the API 29 device with no code changes. The older path is slower, not broken.
