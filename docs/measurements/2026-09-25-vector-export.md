# Vector export, measured against the replay (#20)

**Date:** 2026-09-25 · **Oracle:** `StrokeRecording.replayToPixels` (Robolectric, real
Skia) against `rsvg-convert` 2.62.3 rendering the exporter's SVG · **Code:**
`export/vector/`, tests `OpacityMeasurementTest`, `VectorLineWriterTest`,
`CapsuleOutlineTest`.

## What was compared

One stroke at a time on a 320×200 (strokes) or 240×160 (shapes) document,
black, width 8: 4 brushes × point spacing {2 px, 14 px} × constant pressure
{0.3, 0.6, 1.0}. Silhouette = IoU of the pixels with alpha > 0. Darkness = mean
|Δalpha| (0–255) over the union of inked pixels, **including the antialiased
fringe and, for pencil/charcoal, the blur halo**, so it overstates the error in
the middle of a stroke.

## Results

| Brush | Silhouette IoU | Darkness Δα (mean of grid, worst) | Colour Δ |
|---|---|---|---|
| PEN | 0.98–1.00 | 10.3 with the overlap rule, 13.0 with the plain mean; worst 17.3 | 0 |
| FOUNTAIN_PEN | 0.98–0.99 | 12.5 / 16.3; worst 20.4 | 0 |
| PENCIL | 0.61–0.67 | ~25; worst 27.2 | 0 |
| CHARCOAL | 0.55–0.59 | ~30; worst 33.3 (36.9 with the plain mean) | 0 |
| Shapes, PEN and FOUNTAIN_PEN | 0.98–1.00 | 0.04–4.7 | 0 |
| Shapes, PENCIL / CHARCOAL | 0.50–0.64 | 19–33 | 0 |

**Opacity rule chosen: the overlap-corrected one** (`StrokeOpacity.overlapCorrected`,
`1 − (1 − a)^k`, `k = 1 + width / segment length`, length-weighted). It beats the
plain mean on average and in dense strokes — the normal way a stylus draws — and
loses slightly on very sparse, fast ones. The raster composites overlapping round
caps, so a single opacity per path is always an estimate; the gap is the numbers
above, worst 20 alpha levels of 255 for the two hard-edged pens.

**Frozen bounds** (they fail if the rule is broken; checked by mutation):
hard-edged brushes IoU ≥ 0.95, Δα ≤ 22, colour ≤ 2; blurred brushes IoU ≥ 0.45–0.5,
Δα ≤ 40. The blurred brushes' alpha > 0 IoU is low **by design**: their raster has a
soft halo, the SVG has a crisp edge. What is frozen for them is "the same place",
not "the same edge".

## What it looks like

`2026-09-25-vector-export-side-by-side.png` — top: the replay (what the tablet
shows), bottom: the exported SVG rendered by rsvg. Pen, fountain pen, a circle, a
rectangle and an erase (the gap at x = 240, drawn after the strokes it cuts and
before the red one that crosses it) agree. Pencil and charcoal are visibly
different: **flat and hard-edged where the raster is soft and grainy**. Beading —
the darker dots at joins where the raster's caps overlap at low pressure — is not
reproduced; the SVG is smoother than the raster. The file itself:
`2026-09-25-vector-export-example.svg` (31 KB for about 300 capsules).

## Size

One 200-point stroke: about 21 KB of SVG. A page of a thousand such strokes is
about 21 MB — large but not pathological; if it ever matters, drop segments
shorter than a fraction of a pixel (not done: the visible difference is nil, the
risk is a gap).

## On the device

`StrokeLogOnDeviceTest.aDrawingMadeOnTheDeviceExportsAsVectorLines` on a emulator
instance (redroid, API 33, real Skia and ICU): the gate answers `VECTOR` for a
drawing made through the real view (pen stroke, rectangle, erase), the SVG has
`<path>`, `<rect>` and `<mask>`, and the platform's XML parser accepts it. The
suite of six passed (6/6). Not measured: the tablet, and a device where the replay
differs from the layer by more than the 5 % trust limit.

## Not verified — needs a person with the device

Opening an exported file in a graphics program and confirming the strokes are
single selectable paths. Inkscape is not installed on this machine, and rsvg/ImageMagick
only prove that the file renders. #20 stays open until that is done.
