# Toolbar, palette and brush size — the evidence

Researched 2026-08-21, before rebuilding the UI. Records what is **cited**,
what is **inferred**, and what could **not** be found, so the next person does
not have to redo it or mistake a guess for a finding.

## What was measured on the device first

`uiautomator dump` on the Lenovo, converted to dp:

| Control                       | Size           | Material minimum |
| ----------------------------- | -------------- | ---------------- |
| Text buttons (Pinsel, Eimer…) | **16 dp tall** | 48 dp            |
| Colour circles                | **39 dp**      | 48 dp            |

**Every control was under the minimum**, the text ones by a factor of three.
The colour circles sat **14 px above the bottom edge**. This matched the
operator's report that thin/thick was "not visible and not reachable" —
there was no size control at all, and the controls that existed were too small.

## Decision 1 — the toolbar moves to the right edge

**The strongest cited constraint in the whole investigation**, from
[Ensure compatibility with gesture navigation](https://developer.android.com/develop/ui/views/touch-and-input/gestures/gesturenav):

> The new system gestures for home and quick switch both involve swipes at the
> bottom of the screen … **Apps can't opt out of these gestures as they can
> with the back gesture.**

Side edges _can_ be excluded via `View.setSystemGestureExclusionRects()`, within
a documented **200 dp vertical budget**
([View reference](https://developer.android.com/reference/android/view/View)).
So the asymmetry is: side-edge conflicts are fixable, the bottom-edge conflict
is not.

Independently, [Build adaptive navigation](https://developer.android.com/develop/adaptive-apps/guides/build-adaptive-navigation):

> In an expanded window, such as a full screen app on a tablet, **a navigation
> rail alongside the app is usually a better choice** since the navigation
> controls are easier to reach while holding the left and right sides of the
> device.

A 2560x1600 landscape tablet is an expanded window. `NavigationSuiteScaffold`
defaults to a rail for exactly this case.

**Note what this argument is NOT.** Neither Material nor Android warns about
palm occlusion at the bottom edge — that was searched for and not found. The
reason to move is gesture conflict plus reach, not occlusion.

Evidence on occlusion is genuinely two-sided:
[Tilting the Tablet](https://dl.acm.org/doi/pdf/10.1145/2702613.2732790) (CHI)
finds a flat tablet — how a child uses one — occludes more than a tilted one,
while patent literature on small handhelds argues _for_ bottom toolbars. No
controlled study compares bottom/top/side placement for tablet drawing, with or
without children.

## Decision 2 — 24 presets plus a continuous HSV mixer

The preset grid remains the fast child-facing path, with a continuous mixer
available from the same full-screen picker for arbitrary colours.

- **Paintroid** (`colorpicker/.../PresetSelectorView.kt`): a 20-colour grid,
  4 per row (`MAXIMUM_COLOR_BUTTONS_IN_COLOR_ROW = 4`), as the **first and
  default tab** of three. HSV and RGB are opt-in behind other tabs.
- **Fossify** (`ColorPickerDialog.kt`, forked from `yukuku/ambilwarna`): an HSV
  saturation/value square plus a hue strip, a hex field capped at 6 characters,
  and a **5-slot recent-colours row**. It has **no preset palette at all** —
  grepping the repo for `palette|predefined|lineColorPicker` returns nothing.

The HSV square and the hex field are precision controls for a literate adult.
The part of Fossify's picker a child can use is the recents row. Paintroid's
grid is the directly reusable model.

**Honest gap:** despite Catrobat's explicit child/education mission, Paintroid
has **no age-differentiated picker** — every user gets the same three tabs. The
only child-oriented choice evidenced is the _ordering_.

## Decision 3 — continuous brush size in dp

**Both reference apps use a continuous slider**, and neither offers presets:

- Paintroid: `SeekBar`, 1–100 (`DefaultBrushToolOptionsView.kt`)
- Fossify: `MySeekBar`, 5–100, bottom-centre over the canvas, hideable via
  `config.showBrushSize`

The implementation now follows both reference apps: a continuous 1–64 dp
slider. The value is kept in dp so the same physical width is used on both
tablets.

**Cited premises:**

- Dragging is the motorically hard gesture class, tapping the easy one —
  [NN/G, Design for Kids Based on Their Stage of Physical Development](https://www.nngroup.com/articles/children-ux-physical-development/)
- Touch targets need ≥1cm×1cm, and for a slider "the overall target size of the
  slider knob (it should be at least 1cm × 1cm)" —
  [NN/G, Touch Targets on Touchscreens](https://www.nngroup.com/articles/touch-target-size/)
- Accuracy and speed improve with age and correlate with finger dexterity —
  [Vatavu, Cramariuc & Schipor 2015](https://dl.acm.org/doi/10.1016/j.ijhcs.2014.10.007),
  89 children aged 3–6

**NOT found, stated plainly:**

- **No study comparing sliders against discrete presets with children 4–8.**
  None. The conclusion is an inference from drag-vs-tap, not a measured result.
- No Google or Apple guidance on children and continuous controls.
- No primary-source documentation of how Kids Doodle, Drawing Desk Kids, Toca
  Boca or Sago Mini expose brush size — those apps are closed-source and were
  not installed and inspected.
- NN/G elsewhere notes colour _sliders_ may beat pickers when many colours are
  needed, so the evidence is not uniformly anti-slider.

The earlier four-preset recommendation was an inference, not a user request.
The operator explicitly requested the slider, so the product decision now wins
over that earlier inference.

## Decision 4 — the rail adapts to the window

The manifest no longer opts out of Android 16's restricted-resizability rule
(`PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY`), because the opt-out is
ignored once the app targets API 37 — required from August 2027 (issue #67).
The rail therefore has to live in windows it was never drawn for.

Two constraints pull in opposite directions:

- **Height** wants as few rows as possible, which means more columns and a
  wider rail. This is why the rail became two columns on a 411 dp screen.
- **Width** wants the paper to keep at least 240 dp, because the rail sits
  next to the canvas and takes the room from it.

`RailMetrics.planFor` weighs them in that order: the roomiest layout that
fits the height *and* leaves the canvas its width wins. A portrait tablet
(800 × 1228 dp) is roomy enough for the one-column rail with all twelve quick
colours. A split-screen window of 360 dp cannot pay for a second column
(114 dp of rail), so the rail stays one column and scrolls instead of taking
the paper.

The arithmetic is unit-tested in `RailMetricsTest`; what Compose actually
occupies is checked on the device in `RailFitsOnDeviceTest`.

## What the reference apps actually lay out

**Fossify** (single `activity_main.xml`, no `layout-land/` variant):
top `MaterialToolbar`, a floating tool cluster at the **top-right** over the
canvas (colour, undo/redo, eraser, bucket, eyedropper), and the stroke slider
**bottom-centre**. It pads for insets explicitly:
`setupEdgeToEdge(padBottomSystem = listOf(mainScrollview, strokeWidthBar))`.

**Paintroid** has a real `layout-land/` variant: 50 dp top bar (undo/redo),
50 dp bottom navigation (Tools / Current tool / Colour / Layers), and a 200 dp
layer drawer anchored to the **right edge**. In landscape the contextual tool
bar moves to `layout_alignParentEnd`.

**Neither implements the navigation rail Google recommends for expanded
windows.** Both predate or ignore that guidance — worth knowing before treating
either as a layout model.
