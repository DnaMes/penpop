# The top bar across six screen geometries

**Date:** 2026-08-27
**Build:** `feat/7-topbar-and-settings` at the PIN-free state
**Method:** the six emulator instances, each `wm size` / `wm density` overridden to a
different real-world geometry, app data cleared, APK installed, launched, and
photographed. Focus asserted as `penpop/…MainActivity` before every reading.

## Why this was done

The bar was rebuilt from twelve 44 dp controls to nine at 56 dp. Nine controls
plus their gaps come to 552 dp, and `DimensTest` asserts that against a 683 dp
device budget with a 560 dp tripwire. That arithmetic had only ever been checked
on two geometries. This checks the claim where it is most likely to fail.

## What was measured

Dark pixels in the bar's band, counted off a screenshot. A bar that renders but
is painted over — which happened once already, see #9 — reads as zero here,
which is exactly the failure a semantics assertion cannot see.

| Instance | Screen | Density | Usable landscape | Icon pixels | Bar |
|---|---|---|---|---|---|
| 5571 | 1080x1920 | 420 | 731 dp | 3708 | visible |
| 5572 | 2560x1600 | 272 | 1506 dp — the Lenovo | 755 | visible |
| 5573 | 800x1280 | 213 | 962 dp — Fire HD 8 | 451 | visible |
| 5574 | 1200x1920 | 240 | 1280 dp | 592 | visible |
| 5575 | 1600x2560 | 320 | 1280 dp | 1087 | visible |
| 5576 | 720x1280 | 320 | **640 dp — narrowest** | 2478 | visible |

All six render all nine controls. On 5576, at 640 dp, the bar occupies 552 of
the available 640 — 88 dp of margin, the thinnest case tested — and the
screenshot shows the row unclipped with the wordmark correctly dropped.

The pixel counts vary with screen size and are not comparable between rows; only
"well above zero" is meaningful.

## Two traps this run hit again

1. **another app took the foreground on every instance** and the first set of
   readings came from it. They looked plausible — five figures of dark pixels —
   and were worthless. Disabling it (`pm disable-user <other-app>`) and
   re-asserting focus is what produced the table above. This is the third time
   this has happened in this project.
2. **A fixed sleep is not enough.** 5571 was still on the splash screen when
   first photographed and reported zero. Polling `dumpsys window` until
   MainActivity appears is the reliable form; the count was 3708 once it had
   actually started.

`uiautomator dump` also returned trees with no app nodes partway through, so the
counts here come from screenshots rather than the accessibility tree.
