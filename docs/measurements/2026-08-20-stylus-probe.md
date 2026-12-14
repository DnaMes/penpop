# Stylus probe results — 2026-08-20

Device: Lenovo TB336FU, Android 16 (API 36), 1600×2560, density 320 (override 272)
Probe: `com.erdlabs.penpop.probe.StylusProbeActivity` (commit `ecff4ef`)
Method: four isolated runs, one input type per run, confirmed by the operator
between runs. An initial combined run was discarded as ambiguous — its gesture
boundaries could not be attributed to specific input devices with confidence.

Raw logs (scratchpad, not committed):
`run1-passive-tip.log`, `run2-passive-thick.log`, `run3-active-stylus.log`, `run4-palm.log`

## Results

| Input | Tool type | Pressure | Tilt | Orientation | Samples |
|---|---|---|---|---|---|
| Passive pen, fine tip | `FINGER` | constant 1.000 | 0.000 | 0.000 | 814 |
| Passive pen, thick end | `FINGER` | constant 1.000 | 0.000 | 0.000 | 628 |
| Active stylus | `STYLUS` | **365 distinct, 0.268–1.000** | **138 distinct** | **145 distinct** | 810 |
| Palm + active stylus together | `STYLUS` only | 0.268–1.000 | varies | varies | 561 |

`TOOL_TYPE_ERASER` was **never observed** — not from either end of the passive
pen, and not from the active stylus.

`FLAG_CANCELED` and `ACTION_CANCEL`: **zero occurrences across all four runs.**

Historical sample batching (combined first run): sizes 0–4, mean 2.47 per event.

## Findings

### 1. The passive pen is electrically a finger, both ends alike

Fine tip and thick end produce **identical** signatures: tool type `FINGER`,
pressure pinned at 1.000, and the same `size` value set (0.004–0.020, five
discrete steps) with the same maximum. The digitiser cannot distinguish the two
ends — the thick end is only mechanically larger, not electrically different.

**Flip-to-erase is impossible with this pen.** Not difficult — impossible. No
software can recover a distinction the hardware never reports. The `size` axis
was checked as a possible fallback discriminator and rejected: both ends span
the identical range.

### 2. The active stylus reports full pressure, tilt, and orientation

365 distinct pressure values over 0.268–1.000 is ample resolution for
pressure-driven stroke width. Tilt and orientation are also live, though the
design does not currently use them.

The lower bound of 0.268 rather than ~0 means light contact already registers
meaningful pressure; the usable dynamic range should be normalised from the
observed floor rather than from 0.

### 3. Palm rejection is handled in hardware — nothing to build

> **Superseded in part, 2026-09-25.** This holds for the case measured here,
> palm *together with* an active stylus in contact. With the pen out of range a
> resting palm does reach the app as `FINGER` and is drawn with; with the palm
> landing first, likewise. See `2026-09-25-palm-probe.md`, which also shows that
> contact size separates a palm from a fingertip on this device.

With the palm resting on the screen and the active stylus drawing
simultaneously, the app received **only stylus events**: 561 samples, all
`STYLUS`, maximum simultaneous pointers = 1, and a clean
`ACTION_DOWN` → 559 × `ACTION_MOVE` → `ACTION_UP` sequence. The palm never
reached the application layer at all.

The digitiser suppresses palm contact before Android dispatches it. No
`FLAG_CANCELED` retraction was needed because nothing spurious was ever
delivered.

**Caveat:** this holds for the *active* stylus, where the digitiser can tell pen
from skin. The passive pen registers as a finger, so palm and pen are
indistinguishable and hardware rejection cannot apply. A child drawing with the
passive pen must not rest their hand on the screen.

## Decisions this forces

- **Pressure → stroke width: ENABLED**, active stylus only. Normalise from the
  observed floor (~0.27), not from 0. Kid mode keeps the toggle to disable it,
  as specified — children often saturate pressure.
- **Flip-to-erase via `TOOL_TYPE_ERASER`: NOT AVAILABLE.** The eraser stays a
  toolbar button. `InputRouter` still maps `TOOL_TYPE_ERASER` → `PointerKind.ERASER`
  (it costs nothing and works if a capable pen is ever added), but no feature
  may depend on it.
- **Palm rejection: rely on the hardware, plus the stylus-only toggle.** Do not
  build software palm heuristics. `InputRouter` must still honour `ACTION_CANCEL`
  and `FLAG_CANCELED` — they were absent here but are cheap correctness insurance
  and other devices do emit them.
- **The stylus-only toggle matters more than expected.** It is the *only*
  protection when the passive pen is in use, since that pen and a palm are both
  `FINGER`. Recommend defaulting it OFF (so the passive pen works at all) but
  surfacing it prominently.
- **Historical sample expansion confirmed necessary:** a mean of 2.47 batched
  samples per event means naive current-position-only reading would discard
  roughly 70% of the input and produce visibly polygonal strokes.

## Open item

The active stylus reports no eraser end and no button was observed in the log.
If the stylus does have a barrel button, it was either not pressed during run 3
or it does not surface as `TOOL_TYPE_ERASER` / a `BUTTON_STYLUS_PRIMARY` flag.
Not pursued — the eraser button covers the need.
