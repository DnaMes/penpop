# Project status: PenPop

Read this first, then `AGENTS.md` (rules and commands) and `CHANGELOG.md` (what
changed for the person using the app). Issues are on GitHub:
https://github.com/DnaMes/penpop/issues

## Current version

- **0.10.0** (`versionCode` 1000), tagged `v0.10.0`: full screen with a pen palette, thinner
  bars, and no restart when the app comes back (#12, #13). Tracked in #14. It ships as a signed
  APK on the GitHub release page. There is no store release.
- **0.9.2** (`versionCode` 902), tagged `v0.9.2`: the reset race (a paused reset could
  write the open drawing back) and share exports that piled up. Tracked in #10. It ships as a
  signed APK on the GitHub release page. There is no store release.
- **0.9.1** (`versionCode` 901), tagged `v0.9.1`: fixes found by the release QA of
  0.9.0 (issues #3 to #8 of this repository). It ships as a signed APK on the
  GitHub release page. There is no store release.
- **0.9.0** (`versionCode` 900), tagged `v0.9.0`, the first public release.
- The repository was published fresh with 0.9.0. Earlier versions (0.1 to 0.8.1)
  were developed in a private repository that is not published.

## Notes on 0.10.0 (#12 and #13)

- **#12**: the launcher icon could put a second splash and drawing screen over the running app
  (`SplashActivity` now steps aside when it is not the task root); window and font changes no longer
  rebuild the screen; tool, colour, size and full screen are in the saved instance state.
- **#13**: full screen with a palette at the pen (`ui/PenPalette.kt`) replaces the paper lock, and
  both bars are thinner. Nothing important may sit at the top edge: Android tablets draw their
  window handle there and take the touches.
- **Open**: the 600 ms / 4 dp hold (`HOLD_MS` in `DrawingView.kt`) was set on an emulator and needs
  a check with a real pen and a child's hand.

## Issue numbers

References such as `#25` in code comments, tests, `CHANGELOG.md` and the docs that
predate 0.9.0 point to the earlier private tracker, not to issues in this
repository. Issues of this repository are linked by their full URL where it
matters.

## Known open work

- **Palm rejection with a child's grip**. The thresholds were measured
  with an adult hand. It needs a test with a child before it can be called done.
- **Layer delete in pro mode** has no confirmation.
- **Layer names** are stored in German in the drawing's manifest.
- **Gallery** has no delete yet. `Alles löschen` clears the open drawing only,
  and the clear can be undone.
- **Physical Android 16 devices**: the adaptive layout was checked on emulators
  (API 33, and a headless API 36), not yet on a physical Android 16 device.

## Verification of the current state

Run `scripts/check.sh` (see `AGENTS.md`). The unit suite and the device suite
report their own counts; do not copy a count from here without running it.
