# Assets

Third-party and generated assets in this project, with their origin and licence.
Rows below `## Pulled from erdlabs/shared` are appended by
the label's `scripts/pull-assets.sh` (in the erdlabs repository, not here) — everything else is recorded by hand.

## Layout

`art-source/` holds masters and generator output. **None of it is bundled** — it
exists so a shipped asset can be rebuilt. Everything the app actually ships lives
under `app/src/main/res/`, across five density buckets.

| Directory | What | Shipped |
|---|---|---|
| `art-source/icons/` | The 10 tool icons at source resolution | no — `res/drawable-*/` ships them |
| `art-source/assets/` | Generated icon sheets and bucket-icon takes | no |
| `art-source/brand/` | erdlabs logo, the PenPop mark as vector source (`penpop_logo.svg`) | no |

`art-source/icons/` matches `res/drawable-*/` name for name, so promoting a
revised icon is a copy plus a resize, with no rename step to get wrong.

## Origin

| Asset | Origin | Licence | Attribution required |
|---|---|---|---|
| `art-source/icons/ic_*.png` (10) | ChatGPT (GPT Image), generated 2026-08-21, cut from `sheet_toolbar_icons_v3.png` | OpenAI terms assign output to the user; released under the project's GPL-3.0-or-later | no |
| `art-source/assets/sheet_toolbar_icons_*.png` (4) | ChatGPT (GPT Image) and Gemini, generated 2026-08-21 | as above | no |
| `art-source/assets/ic_bucket_*.png` (4) | ChatGPT and Gemini, generated 2026-08-21 | as above | no |
| `art-source/brand/erdlabs_logo.png` | erdlabs brand asset, from the label's `brand/` directory | GPL-3.0-or-later, copyright retained | no |
| `art-source/brand/penpop_logo.svg` | **Hand-drawn vector**, written for this project (Claude, 2026-10-05). No third-party artwork, no generator output; every shape is in the file | GPL-3.0-or-later, copyright retained | no |
| `app/src/main/res/drawable-nodpi/penpop_logo.png`, `mipmap-*/ic_launcher*.png` | Rendered from `penpop_logo.svg` by `scripts/build-logo.py` (`--check` reports drift) | as the SVG | no |
| `app/src/main/res/drawable-nodpi/erdlabs_mark.png` | The label's `brand/logo/mark_master.png`, scaled to fit by `scripts/build-logo.py`; the mark is not recoloured | GPL-3.0-or-later, copyright retained | no |
| `art-source/store/store_icon_512.png` | PenPop launcher mark on the shared backdrop at 512×512 for Play Store upload, from `scripts/build-logo.py` | as the SVG | no |
| `app/src/test/screenshots/*/*.png` (56) | Roborazzi screenshot baselines recorded by `app/src/test/kotlin/com/erdlabs/penpop/screenshots/ScreenshotScenarios.kt` from PenPop's own Compose UI, in `de` and `en`, at 640x360 and 1280x800 | GPL-3.0-or-later, copyright retained | no |
| `app/src/test/resources/golden/legacy-drawing.svg` | Golden fixture written by PenPop's own vector exporter (commit 69d2109) and read by `VectorSvgExportTest.kt` | GPL-3.0-or-later, copyright retained | no |
| `docs/measurements/*.png`, `docs/measurements/*.svg` (28) | Screenshots and one exported SVG captured from PenPop itself, for the measurement notes in `docs/measurements/` | GPL-3.0-or-later, copyright retained | no |
| `docs/manual/*.png` (19, all but 18) | Screenshots of PenPop 0.9.0 itself for the manuals and the README, captured 2026-12-14 on an Android 13 emulator at 1920x1200, system bars cropped, scaled to 1280 px, metadata stripped | GPL-3.0-or-later, copyright retained | no |
| `docs/manual/18-full-screen.png` | Screenshot of PenPop itself, captured 2026-12-30 on an Android 16 emulator at 2560x1600, scaled to 1280 px, metadata stripped | GPL-3.0-or-later, copyright retained | no |
| `docs/images/icon.png` | Copy of PenPop's launcher icon (`mipmap-xxxhdpi/ic_launcher.png`), rendered from `penpop_logo.svg` | as the SVG | no |
| `docs/images/social-preview.png` | Composed with ImageMagick from the launcher icon and a manual screenshot on a plain background, 1280x640 | GPL-3.0-or-later, copyright retained | no |
| `app/src/main/res/drawable/` vector icons: ic_brush_charcoal, ic_brush_fountain_pen, ic_brush_pencil, ic_clear, ic_export, ic_light_mode, ic_lock, ic_lock_open, ic_more, ic_reference_image, ic_screen_rotation, ic_shape_circle, ic_shape_line, ic_shape_rectangle, ic_shape_triangle, ic_snap, ic_tune, ic_visibility | Taken from or drawn after [Google Material Icons](https://github.com/google/material-design-icons) (path data on Material's 24-unit grid, some adapted) | Apache-2.0, © Google; licence text in `LICENSES/Apache-2.0.txt` | no (Apache-2.0 asks for the licence text, not an on-screen credit) |
| `app/src/main/res/drawable/` vector icons: ic_brush_paintbrush, ic_dark_mode, ic_eyedropper, ic_fit_screen, ic_layers, ic_point_snap, ic_recolour, ic_share_out, ic_symmetry, ic_template, ic_text, splash_empty | Drawn for PenPop; each file says so or explains its shape in a comment | GPL-3.0-or-later, copyright retained | no |
| Other files under `app/src/main/res/**` | Derived from the rows above, or plain resource values (strings, colours, themes) | GPL-3.0-or-later | no |

## Integrity

Every PNG in the repository (186 files, 128 under `app/src`) was header-checked on
2026-12-14 and all are healthy (`89 50 4E 47`); CI repeats the check on `app/src/main/res`. Two other projects in the label shipped assets destroyed by a
text-mode conversion, invisible to `git diff` — the check is in
the label's `docs/ASSET-WORKFLOW.md` §2 and is worth rerunning after any bulk copy or
scaffold import.

## Permissions

This project declares no permissions. The built APK carries one entry the app
does not request itself, the signature-level
`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` that `androidx.core` merges in (see
README, Permissions). Verify against the built APK rather than
`AndroidManifest.xml` — see the label's `docs/ASSET-WORKFLOW.md` §7.

## Pulled from erdlabs/shared

Nothing yet. the label's `shared/` currently holds no material this project uses.
