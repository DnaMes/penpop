# Palm rejection: the cases 2026-08-20 did not measure

**Date:** 2026-09-25
**Device:** Lenovo TB336FU, API 36, a test tablet, operated by its user
**Probe:** `com.erdlabs.penpop.probe.StylusProbeActivity`, extended for #25
**Method:** five scenarios, one run each, performed by hand; the probe's own
summary read from logcat. Small sample: one run per scenario, one device, one
pair of hands.

The August probe (`2026-08-20-stylus-probe.md`) concluded *"palm rejection is
handled in hardware — nothing to build"*. That conclusion is correct for the
case it tested and does not cover the case the tester reported.

## Results

| Scenario | Tool types seen | Finger DOWNs | Max pointers | Hover | touchMajor (finger) |
|---|---|---|:---:|:---:|---|
| 1 Palm only, pen on the table | **FINGER** | **5** | 2 | 0 | 0.1 … 6.9 |
| 2 Palm first, then the pen | FINGER, then STYLUS | 1 | 1 | 50 (STYLUS) | 0.4 … 0.8 |
| 3 Palm together with the pen | STYLUS only | 0 | 1 | 67 (STYLUS) | — |
| 4 Deliberate fingertip, no pen | FINGER | 6 | 1 | 0 | 0.1 … 0.8 |
| 5 Passive pen + palm | **FINGER** | 4 | 1 | 0 | 0.1 … 0.5 |

`FLAG_CANCELED` and `ACTION_CANCEL`: **zero across all five scenarios**, as in
August. The OS never retracts anything here, so honouring the retraction — which
the app does — protects nothing on this device.

`touchMajor` per palm contact, scenario 1, at touch-down and at lift:

| Contact | at DOWN | at UP |
|---|---|---|
| 1 | 3.0 | 6.9 |
| 2 | 2.2 | 5.4 |
| 3 | 0.1 | 1.7 |
| 4 | 2.7 | 4.2 |
| 5 | 3.0 | 5.4 |

## Findings

### 1. The palm does reach the app, and it is the reported bug

With the pen out of range, a resting hand arrives as an ordinary `FINGER`
pointer — five touch-downs in one short rest, two of them simultaneous. The app
draws with it. That is exactly what the tester reported, and August did not see
it because it only ever tested the palm *while the pen was already in contact*.

### 2. The stylus-recency gate would not have fixed it

Yesterday's plan — ignore `FINGER` for N ms after the last `STYLUS` sample —
fails against both new scenarios:

- In scenario 1 there is no stylus sample at all. The pen is on the table.
- In scenario 2 the palm lands **before** the pen. The probe's own
  "finger DOWN after last stylus sample" reads `none` there, because at that
  moment no stylus had yet been seen.

A gate keyed on "after the pen" only covers the case the hardware already
handles. Do not build it as the primary mechanism.

### 3. Contact size separates a palm from a fingertip on this device

| What | touchMajor observed |
|---|---|
| Palm | up to **6.9**, typically 2.2–3.0 already at touch-down |
| Fingertip | 0.1 … **0.8** |
| Passive pen | 0.1 … **0.5** |

The ranges do not overlap above 0.8, so a threshold between roughly 1.2 and 1.5
separates them on this tablet. Two caveats that decide the implementation:

- **A palm can start small.** Contact 3 above entered at 0.1 and grew to 1.7. A
  test applied only at `ACTION_DOWN` would admit it. The check has to run on
  every sample, and ink drawn before the threshold is crossed has to be taken
  back.
- **The number is device-specific** and the units are not documented as pixels.
  It must be measured per device, not ported. The value here is a ratio of this
  digitiser's own reporting.

### 4. The active stylus hovers; the passive pen does not exist to the digitiser

`ACTION_HOVER_ENTER` / `EXIT` arrive for the active stylus — 50 and 67 hover
events in scenarios 2 and 3 — so "is the pen in range" is answerable without
touching the screen. That is a cheap second signal: while the pen hovers, a
finger is almost certainly a palm.

The passive pen reports as `FINGER` with `touchMajor` 0.1–0.5, inside the
fingertip range. It cannot be told from a fingertip, which confirms August by a
different route. Nothing can protect a passive-pen user but the blunt
stylus-only switch, and that switch would block the pen itself.

## What this says to build

1. **Reject by contact size, continuously.** A pointer whose `touchMajor`
   exceeds the threshold is a palm from that moment on; retract what it drew.
   This is the only mechanism that covers scenario 1, which is the reported bug.
2. **Ignore `FINGER` while the stylus hovers.** Cheap, and it covers the normal
   writing posture before the size check has to decide anything.
3. **Do not build the recency gate.** Finding 2.
4. Keep honouring `FLAG_CANCELED`: it costs nothing and other devices do send it.
