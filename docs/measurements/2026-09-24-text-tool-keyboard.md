# Text tool: the keyboard on two Android versions

**Date:** 2026-09-24
**Method:** the tablet (Lenovo TB336FU, API 36) and emulator `:5571`
(redroid, API 33), the same build, `windowSoftInputMode="adjustNothing"` so the
system never resizes the canvas, tap low in the picture, type a word.

The canvas must be *translated* above the keyboard, never resized: `DrawingView`
builds its document to fill the view, so a resize would rescale the picture.

| API | `WindowInsets.ime` reports a height? | Field lifted above the keyboard? |
|---|---|---|
| 36 (tablet) | yes | yes — canvas and field move up together, the size and confirm bar stays put |
| 33 (emulator) | **no**, stays 0 | no — the field stays where it was tapped and can sit behind the keyboard |

`enableEdgeToEdge()` on API 33 does make the insets arrive, but it draws the
window behind the navigation bar and squeezes the tool rail to a sliver
(measured on an emulator), so it was **not adopted**.

Consequence: on Android 14 and older a word typed in the lower part of the
picture is not visible while typing. The bar with the size, cancel and confirm
buttons is outside the moved layer and stays reachable, so nothing is lost; the
word appears where it was tapped once confirmed. The target device (API 36)
is not affected.

## Position check

Pixel comparison of the typing field against the committed word (emulator, medium
size): left edge 300 vs 301 px, top 345 vs 346 px, right edge 538 vs 538 px.
The word lands within a pixel or two of where it was typed.

---

## Follow-up, 2026-09-25: the height is measured instead

The conclusion above — that API 33 simply does not report the keyboard — still
holds, and the app no longer depends on it being reported.

`WindowInsets.ime` is asked first and used wherever it answers. Where it returns
0, `rememberMeasuredKeyboardHeight` measures instead: a zero-width `PopupWindow`
with `adjustResize` is resized by the keyboard even though the activity's own
window, at `adjustNothing`, is not. The difference between that popup's visible
frame and the **activity's** window height is the keyboard.

Measuring against the *popup's* own root returns 0 — that is the window being
resized — which cost one round trip on the device before it was obvious.

Measured on emulator `:5571`, API 33, window 1080 px tall:

| State | Probe's visible bottom | Keyboard height |
|---|---|---|
| No keyboard | 1080 | 0 |
| Keyboard open | 496 | **584** |

### Position check, repeated

The original check compared the typing field against the committed word and
found them within a pixel or two. It had an easy job: on API 33 nothing lifted,
so nothing could move. With the canvas now translated by 325 px while typing,
the question is instead whether the lift changes where a word lands. It does
not — the committed word's bounding box sits at the same offset from the tap
whether or not the canvas was lifted:

| Tap | Committed word box | Offset from tap |
|---|---|---|
| (600, 760), canvas lifted 325 px | (607, 685)–(890, 760) | (+7, −75) |
| (600, 350), no lift needed | (607, 275)–(890, 350) | (+7, −75) |

### Still true

`enableEdgeToEdge()` remains rejected: it makes the insets arrive on API 33 and
squeezes the tool rail on the way. The measured probe costs one invisible window
and no layout change at all.

