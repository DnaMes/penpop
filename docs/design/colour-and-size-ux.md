# Colour and brush size — from hidden dialogs to always-visible controls

Written 2026-08-21, with the commit that gave the colour strip, the width
slider, the save button and the About dialog a permanent home on screen.
Complements `docs/design/toolbar-ux.md`, which records why the tools live in a
side rail; this note records why the colour and size controls stopped hiding
behind icons, and why the one bottom-edge overlay in the app is acceptable when
a bottom **bar** is not. The two notes are one line of reasoning and should be
read together.

## The problem — the controls existed, and nobody could find them

The colour mixer, the width slider and saving all existed from the very first
version. Each sat behind an **unlabelled icon** that opened a full-screen
dialog. The mixer was three labelled HSV sliders; the width was a 1–64 dp
slider with its own full screen; save was a third unlabelled icon waiting
behind a dialog too.

The reported symptom was therefore that the app had **no colour palette, no
width control, and no way to save**. Not "these are awkward to use" — a total
absence. The full-screen dialogs erased the existence of the features they
held:

> **A control the user cannot see is a control the app does not have.**

That principle is the whole design change. Visibility comes first; precision
and completeness come second and only when they do not cost visibility.

## The model — Fossify Paint

The user asked for Fossify Paint's arrangement by name, and the rebuild follows
it. What Fossify actually does, as recorded in `docs/design/toolbar-ux.md`:

- **`ColorPickerDialog`** (forked from `yukuku/ambilwarna`): an HSV
  saturation/value square plus a vertical hue strip, a hex field capped at 6
  characters, and a 5-slot recent-colours row. It has **no preset palette at
  all** — grepping the Fossify repo for `palette|predefined|lineColorPicker`
  returns nothing.
- **Brush size**: `MySeekBar`, range 5–100, at `layout_alignParentBottom` —
  a floating bar across the bottom of the drawing surface, never in a panel.
  The bar is 150 dp wide (`stroke_width_bar`) with a 40 dp preview dot
  (`stroke_width_preview`) directly above it, scaled by `progress / 100` with
  a 0.03 floor so the smallest width never vanishes.

Two properties matter here. The width control sits **directly on the drawing
screen**, not behind a tap; and the colour UI splits the common case (recents
row) from the rare case (full mixer). Both also float over the artwork rather
than reflowing the canvas.

## What PenPop actually did

- **Twelve quick swatches, always visible in the rail.** `ColourStrip` takes
  `Palette.COLOURS.take(12)` — the saturated primaries a child reaches for —
  and renders them in **3 columns, 4 rows**, a `Farbe` label above. The twelve
  are the fast path and are never behind a dialog.
- **The HSV picker behind "Mehr".** The `Mehr` button (palette icon plus the
  word "Mehr", spoken as "Mehr Farben") opens the full mixer: the
  saturation/value square with a draggable cursor, the vertical hue bar, the
  editable hex field (6 hex digits, uppercased, alpha pinned to `0xFF`), and a
  before/after pair — "Vorher" on the left, "Nachher" on the right — so a small
  adjustment is judged against what it replaces. The mixer inherits the
  rail's current colour as its start point and commits only on "Übernehmen".
  This is now the **only** part of the colour UI behind a dialog, and it is
  there on purpose: the rare case earns the extra tap, the common case does
  not.
- **The width slider at the bottom of the canvas**, with the preview dot
  above it in the **current brush colour**, scaled from the `BrushSize` dp
  range. This is the slider's **third placement**, and the first two failures
  are on record in `SizePicker`'s KDoc: a full-screen dialog hid it so
  completely that the app was reported as having no width control at all, and
  the side rail then made the rail tall enough to scroll, so the slider fell
  below the fold again. The bottom overlay is the answer to both.
- **Save and About, visible.** `Speichern` flushes the autosave on demand and
  shows a self-clearing "Gespeichert"; `Über` (an "i" tile) opens the About
  dialog — app name, the ERDLABS attribution, the version from
  `BuildConfig.VERSION_NAME`, the GPL-3.0-or-later notice, and the
  no-ads/no-tracking statement. The About dialog exists because GPL-3.0-or-later
  obliges the app to say what licence it is under somewhere a user can find it.

A related fix landed in the same change: switching drawings used to revert the
brush colour and width, because the `AndroidView` factory applies them once
while the view is reused across documents. The load path now re-applies them,
so the state the child just set survives a gallery round-trip.

## The touch-target trade

`Dimens.RAIL_SWATCH` is **40 dp**, deliberately below `MIN_TOUCH` (48 dp,
Material's floor). That is not an oversight and it is not free. The numbers
that forced it:

| Control                 | Value       | Against the floor                                               |
| ----------------------- | ----------- | --------------------------------------------------------------- |
| Rail swatch             | 40 dp       | below Material's 48 dp                                          |
| Twelve at 48 dp         | 12 × 48 dp  | pushes the width slider below the fold of a 1600 px-tall tablet |
| Error cost, mis-tap     | one tap     | select neighbour colour → undo with one more tap                |
| Error cost, unreachable | no recovery | "the slider does not exist" again                               |

Twelve swatches at the full 48 dp would squeeze the width slider off the
bottom of the Lenovo — recreating, in a milder form, the exact "where is the
slider" problem the rail was rebuilt to solve. The `GAP` gutter between
swatches (12 dp, half between neighbours) makes the effective target larger
than the circle itself. The decisive argument is recoverability: a mis-tap
picks a neighbouring colour, which is instantly visible and undone with one
more tap; a control that cannot be reached at all has **no recovery**. Nothing
destructive is allowed near this trade — anything genuinely destructive stays
at `Dimens.TOOL_BUTTON` (64 dp).

## Why a bottom overlay is acceptable when a bottom bar is not

`docs/design/toolbar-ux.md` moves the tools into the right-edge rail because
an app **cannot opt out** of the system home and quick-switch gestures at the
bottom edge, while side-edge conflicts can be excluded. That is the correct
argument for its actual subject: a **bar of small tap targets** competing with
a swipe-up for the same edge.

The width slider is not that. It is a drag, not a target; it sits **above the
inset** (`SizePicker` pads for `systemBars` plus 16 dp of breathing room), so
it does not claim the gesture zone; and a mis-triggered navigation gesture on
it **costs nothing** — the stroke width simply does not change. A mis-tap on a
tool button, by contrast, commits an action. The asymmetry is between costs:
an errant swipe that wins over the slider is harmless, an errant tap that
wins over a button is an operation.

So the app's single bottom-edge overlay is a drag surface with a self-healing
failure mode, and the toolbar-ux.md bottom-edge argument is untouched by it.

## What this note does not claim

- No evidence that a 40 dp swatch is as hittable as 48 dp. The floor decision
  is an error-**economy** argument (recover it in one tap), not a hit-test
  claim.
- No new child-focused source. The slider-is-a-grid gesture basis is the
  NN/G and Vatavu citations already recorded in `toolbar-ux.md`, not re-derived
  here; Fossify wins on the product-decision grounds the operator stated, not
  on primary evidence.
- PenPop's preview-dot floor is **not** Fossify's. Fossify scales a fixed
  40 dp dot by `progress / 100` with a 0.03 floor; PenPop scales its
  `SIZE_PREVIEW` (44 dp) box by a `MIN_PREVIEW_SCALE` of 0.12 so even the
  minimum width stays clearly visible. Same idea, different number — recorded
  so nobody later "improves" one to match the other.
- No verdict that HSV sliders were wrong forever; they were wrong for this
  user population. The same bug class (hidden behind a tap) still persists in
  the `Mehr` dialog — moderated but not eliminated, because it now holds only
  the rare case.
