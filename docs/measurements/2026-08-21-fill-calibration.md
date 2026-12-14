# Fill calibration record

Every number in `FillConfig.KID_DEFAULT`, how it was arrived at, and what
happens if it is changed. All four were wrong at some point during development,
and each wrong value produced a specific visible defect.

## `tolerance = 127`

**Not an estimate — the exact channel delta.** White is `0xFFFFFFFF`; the
mid-grey of an antialiased edge is `0xFF808080`. Per channel: `255 - 128 = 127`.

Established by sweeping tolerance 0..160 through `ScanlineFill.fill` against the
`FillFixtures.antialiasedBox` fixture and recording the filled area:

| tolerance | filled pixels | what that is |
|---|---|---|
| 0..126 | 16 | the white interior only |
| **127..160** | **36** | interior + the full mid-grey antialiased ring |

So 127 is the smallest tolerance that bridges the antialiasing ramp, and the
result is stable well past it.

**The plan guessed 48.** At 48 the fill covers the interior and stops at the
grey ring, leaving a white halo around every filled shape — which is one of the
two defects this project exists to remove. The guess was not slightly off; it
was on the wrong side of the only threshold that matters.

**Do not scale this with screen density.** It is a colour distance. The
white-to-grey delta is 127 on a 160 dpi screen and on a 640 dpi screen alike.
A test asserts it stays untouched across densities, because "scale the
constants" is the plausible-looking wrong fix.

## `runawayThreshold = 0.50`

The fraction of canvas area above which a fill is treated as a probable leak
and must be confirmed rather than applied silently.

**Specified as 0.80, lowered to 0.50 after simulation.** Simulated leaks — a
fill escaping through a gap into the page background — frequently landed near
**78%** coverage. That is *under* 0.80, so the guard would not have fired on
exactly the runaways it exists to catch. 0.50 sits clear of the observed leak
band while staying well above any legitimate fill of a drawn region.

A fraction of area, so density-independent.

## `gapSize = 3` and `dilation = 2` (at 320 dpi)

`gapSize` is how wide an opening in the outline the fill may bridge;
`dilation` is how far the finished region grows so colour slides under the
antialiased fringe and leaves no white ring.

Both are **pixel counts**, and both were calibrated by eye on the Lenovo
TB336FU at 320 dpi. That is the part that did not survive contact with a second
device.

### Why they must scale with density

3 px at 320 dpi is 0.238 mm. The same 3 px at 213 dpi is 0.358 mm, and at
640 dpi it is 0.119 mm. Shipping the raw number means the app bridges a
physically different gap on every screen — so a drawing whose outline gaps
close correctly on one tablet can leak on another. Across the two test devices
here the density ratio is 1.5x.

`FillConfig.forDensity(densityDpi)` rescales from the 320 dpi reference and
holds the physical size constant to within half a pixel from 160 to 640 dpi.

**`gapSize` is floored at 1.** Rounding it to 0 does not degrade gap closing —
it switches the feature off entirely, silently, on coarse screens.

### Interaction with test fixtures

`gapSize = 3` with `dilation = 2` needs room to work. On a 16x16 fixture the
restored and halo-dilated region reaches 256 of 256 pixels — 100% of the canvas
— so the runaway guard correctly fires and the fill is never applied. Two
separate test-writing attempts hit this and correctly stopped rather than
weakening the assertion; the fixtures were rescaled to 80x60 instead.

This is worth remembering when adding fill tests: **a failing fill test on a
small fixture is usually the fixture, not the fill.**

## Ordering constraint (not a number, but calibration-critical)

The gap-closed fence must be confined back to the real, undilated outline
**before** stage 4 dilation runs. Applying that restriction afterwards strips
out exactly the pixels stage 4 exists to add, cancelling halo removal
completely — the fill then looks correct in tests that only check containment,
and wrong on screen.

## Verification

Fill behaviour is checked on both tablets by drawing a closed box, filling it,
undoing, and redoing, while **sampling pixels** rather than judging by eye:

| | Lenovo (320 dpi) | Fire HD 8 (213 dpi) |
|---|---|---|
| filled | interior green, outline black, outside white | identical |
| undone | interior white, outline intact | identical |
| redone | interior green, outline black, outside white | identical |

Judging by eye failed twice during development: a fat black brush dot inside a
black outline is indistinguishable from a successful black fill. That is also
why the colour swatches exist — a fill in a colour the outline is not makes the
difference visible at a glance.
