# What comparable apps have that PenPop lacks

**Date:** 2026-09-24
**Method:** feature pages of Tux Paint, Sketchbook, ibisPaint and Fossify Paint,
gathered by a delegated web search, then checked against PenPop's source by
hand. A feature-led comparison, not a review analysis and not a permission
audit of those apps' Android builds.
**Weakest part:** the complaint sample. Only Drawing Desk (an iOS listing) was
read in any depth, so the pitfalls below are one review sample plus judgement.

Nothing here is a decision. It is a shortlist for the maintainer.

---

## 1. Dropped from the raw survey

The survey listed these as missing. PenPop already has them, so they are not
candidates:

| Survey item | What PenPop has |
|---|---|
| Undo/redo with clear buttons | Undo and redo exist (dirty-region history). |
| Stroke smoothing | `StrokeStabilizer`, adjustable in settings. |
| Shape recognition / straightening | Lines, rectangles and circles with optional angle snapping. |

---

## 2. Verified absent from the source

Searched `app/src/main/kotlin` for each: no eyedropper, no sound playback, no
stamps or stickers, no symmetry drawing, no pattern or gradient fill, no
rainbow or glitter brush, no selection or move, no replay, and no
`startLockTask`. Built-in templates exist but are few: six in `ReferenceTemplates.kt`.

---

## 3. Shortlist, ordered by fit for a six-year-old

Effort is a guess for a raster-layer app: S under a day, M a few days, L more.

| # | Feature | Seen in | Why it suits this app | Effort | Watch out for |
|---|---|---|---|:---:|---|
| 1 | **More colouring pages** | Tux Paint, ibisPaint | Reliable filling is PenPop's reason to exist, and a child needs something to fill. Extends the existing template list. | M | Every page needs provenance in `shared/LICENSES.md` before it ships; generate from `docs/ASSET-PROMPTS.md`, never copy another app's pages. |
| 2 | **Lock mode** | Tux Paint (full screen, config) | Already named as "not built yet" in the README. Keeps a child inside the app. | M | `startLockTask()` on a non-whitelisted app shows a system confirmation and needs no permission. Verify on the tablet, not the emulator. |
| 3 | **Stamps** | Tux Paint, ibisPaint | Recognisable objects with no drawing skill, tap-only like the bucket. | M | Bundled art needs provenance. Stamps go on PAINT, matching the text tool decision (#4). |
| 4 | **Symmetry drawing** | Sketchbook, Tux Paint | Butterflies, faces and flowers from half the effort. | M | Mirrors the wet stroke and the dried stroke; touches `WetStroke` and `StrokeDrier`, so the stall measurement in #3 comes first. |
| 5 | **Eyedropper** | Tux Paint | Reuse a colour already in the picture. | S | Reads the composited pixel, not one layer, or it returns paper colour where a line sits. |
| 6 | **Rainbow brush** | Tux Paint, ibisPaint | Immediate delight; deterministic and offline. | M | Colour changes along the stroke, so it interacts with pressure and opacity in `PressureDynamics`. |
| 7 | **Sound feedback, off by default** | Tux Paint | Confirms a tap for a child who does not read the labels. | S | Adds audio assets, each needing a licence row. Stays local. Parents may not want it, so it defaults off. |
| 8 | **Pattern or gradient fills** | Tux Paint, Sketchbook | Multi-colour regions with one tap. | M | Lowest priority: it writes into the fill path whose calibration is the app's core guarantee. Change nothing there without re-measuring. |
| 9 | **Selection and move** | Sketchbook | Fix placement without redrawing. | L | Raster layers make this expensive; little value for a six-year-old. |
| 10 | **Replay of a drawing** | Tux Paint, Sketchbook | Rewarding to watch. | L | Needs a recorded stroke log, which the raster model does not keep. |

---

## 4. Pitfalls other apps show

- **Paywalls and ads interrupting drawing.** Reported for Drawing Desk. PenPop's
  no-ads rule already rules it out; do not add a "pro" upsell surface either.
- **Too many controls for the child's task.** Krita and ibisPaint are aimed at
  illustrators. Every new feature above needs a place that does not crowd the
  rail, and a setting to hide it, as Formen, Vorlage and Bild sichern already
  have.
- **Smoothing or shape help that changes a stroke unannounced.** Keep it
  optional and visible.
- **Assuming a feature list grants rights to the art.** It does not.

---

## 5. Where I would start

1. Colouring pages: they serve the core feature and need no new mechanics.
2. Eyedropper: small, and it fixes real colour-matching friction.
3. Lock mode: already promised, and the answer depends on a tablet test.
4. Text tool (#4): decisions are made, the plan is next.

Symmetry and stamps come after the text tool, since all three touch
`DrawingView`'s gesture dispatch and should not be built in parallel.
