# PenPop: guide for contributors and coding agents

PenPop is an Android drawing app (Kotlin, Jetpack Compose) for stylus use, built
primarily for a child. It is part of the erdlabs label. This file is the working
guide for anyone changing the code, human or agent. `CLAUDE.md` and `GEMINI.md`
are symlinks to it. `README.md` is the user-facing description; `HANDOFF.md` is
the current project status. Read the README first.

## Rules that a change must not break

1. **No advertising, tracking or analytics. Ever.** No ad SDK, no analytics, no
   crash reporter that sends data off the device, no attribution. Logging the
   user can export on the device is the alternative. Check permissions in the
   **built APK** (`aapt2 dump permissions <apk>`), never only the source
   manifest: dependencies add permissions through the manifest merger.
2. **Every new permission needs a one-sentence justification in `README.md`**,
   or it does not go in.
3. **German and English, both, in the same change.** No user-visible string is
   written inline. Android strings go in `app/src/main/res/values/strings.xml`
   (English, the template) and `values-de/strings.xml`. A key present in one file
   and missing in the other is a bug; `StringResourceParityTest` checks it.
   Log messages and exception text stay English and stay out of the resources.
4. **GPL-3.0-or-later, copyright retained.** New source files carry the SPDX
   header of the existing files. Never switch the licence to a permissive one.
   Never add an asset whose licence is unknown: record its origin and licence in
   `ASSETS.md` first.
5. **`main` stays buildable.** Work on a branch named `<type>/<issue>-<topic>`
   (`feat/`, `fix/`, `chore/`, `docs/`); the issue number is required. Merge with
   `--no-ff`. Never force-push `main`.
6. **Versions are derived, never typed.** Semantic versioning with three parts.
   `versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`; maintainers bump it with
   the label's script. The version is shown in the running app (Settings > About).
7. **"It compiles" is not done.** A change to something a person sees or uses is
   finished when it builds, the tests pass, it has been run or looked at, and the
   docs that describe it are updated. Report the numbers, not "should work".

## Build

Requirements: JDK 21 and the Android SDK with platform 37 (`compileSdk` in
`app/build.gradle.kts`). Point `JAVA_HOME` at a JDK 21 and `ANDROID_HOME` at the
SDK directory (the one that contains `platforms/`).

```bash
./gradlew :app:assembleDebug                     # debug APK
./gradlew :app:testDebugUnitTest                 # JVM unit tests, no device
./gradlew recordRoborazziDebug                   # write screenshot baselines after an intended UI change
./gradlew verifyRoborazziDebug                   # fail when a screen no longer matches its baseline
```

Release builds need the upload key, supplied through environment variables
(`PENPOP_UPLOAD_STORE_FILE`, `PENPOP_UPLOAD_KEY_ALIAS`, `PENPOP_UPLOAD_STORE_PASSWORD`,
`PENPOP_UPLOAD_KEY_PASSWORD`). The key is never in the repository. Without it the
release build fails with a message saying so. Debug builds need nothing.

## Device tests

Instrumented tests (`app/src/androidTest`) run on an emulator or a device you own.

```bash
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest
```

- Set `ANDROID_SERIAL` whenever more than one device is attached. Without it
  Gradle runs the suite on every device it sees.
- A run reinstalls the app and force-stops it. Never run it on a device a person
  is using.
- A locked screen accepts the install but starts no Compose activity, and every
  UI test then fails with `No compose hierarchies found`. That is a state of the
  device, not a result about the code.

## Checks

```bash
scripts/check.sh                 # unit tests, then device tests on a lone emulator
scripts/check.sh --quick         # unit tests only
scripts/check.sh --serial X      # device tests on device X
```

`scripts/check.sh` picks the device from `--serial`, else `ANDROID_SERIAL`, else
the one attached emulator (`emulator-*`). A physical device is used only when it
is named, because a run reinstalls the app and can erase its drawings. Otherwise
it skips the device stage. A stage that did not run is reported as **skip**, never as a
pass. The exit code is the number of failed stages.

Maintainers also run the label's own preflight checks (permissions in the built
APK, PNG headers, string parity, release gates) before a release. Those scripts
live in the maintainers' label repository and are not part of this one.

## Tests: which kind

- The `fill`, `document/history` and `canvas/CanvasTransform` packages have no
  Android imports and run as plain JVM tests. Keep them that way: the caller
  passes density in, the package does not read `DisplayMetrics`.
- Anything that can differ between the JVM and Android belongs in
  `androidTest`. Two real bugs got past green unit tests this way: Android's
  regex engine is ICU (an unescaped `}` compiles on the JVM and throws on the
  device), and `BitmapFactory` returns immutable bitmaps (`setPixels` throws on
  them unless they are copied with `isMutable = true`).
- Add a test for new non-trivial logic, and for each bug fix, a test that fails
  before the fix.
- Do not weaken a test to make it pass. Find out why it fails.

## Code

- Kotlin, with names in English. Comments may be in English or German; the
  reason a line exists is worth more than what it does.
- Keep numbers that were measured (fill tolerance, gap size, dilation, runaway
  threshold, see `FillConfig`) unless you have measured a replacement. Their
  rationale is in the README.
- Do not add a dependency for a few lines of code.
- Keep the storage contract: a drawing is a directory of separate layer files,
  and a save is crash-safe (temporary file, then rename). Do not flatten layers.

## Pull requests

- Title in Conventional Commits form: `feat:`, `fix:`, `chore:`, `docs:`,
  `test:`, `refactor:`.
- Say what was broken or missing and why this change fixes it. The diff shows the
  rest.
- Evidence: the commands you ran and their results (test counts as numbers), and
  a screenshot for anything a person sees.
- Documentation in the same change: `README.md`, `CHANGELOG.md` (entries written
  for the person using the app) and any file that describes the behaviour you
  changed.
- One logical change per commit.

## For coding agents

- Read the code you change before you change it. Run the tests you touched, and
  say what you did not run.
- Do not commit anything that contains a secret, a signing key, a device serial
  or a personal address. Check `git diff --staged` before committing.
- Do not add a device serial, a host name or a local path to a script or a
  document. Pass them as environment variables or arguments.
- When a device test fails, reproduce it before changing the code, and say what
  the device was.

<!-- product-surfaces:start -->
<!-- generated by erdlabs scripts/check-product-surfaces.py --sync-blocks; edit shared/agents/product-surfaces-block.md -->
## Product surfaces: a change here is a change everywhere (owner rule 2026-12-15)

This product is also described outside this repository. A change a user could notice is finished only when every place
that links to it, describes it or shows it says the same thing, in German and English, each through its own gate and deploy.

- erdlabs.com catalogue: `websites/erdlabs.com/catalogue/games.json` entry `penpop` (version, status, tagline,
  description, platforms, licence, `public`, `home`), media in `catalogue/media/penpop/` with `catalogue/ASSETS.md` rows.
- erdlabs.com product page: `websites/erdlabs.com/site/src/products/penpop/` (`PRODUCT.md`, `i18n.{de,en}.json`, media), live at https://erdlabs.com/penpop/ and https://erdlabs.com/en/penpop/.
- semek.org: `apps/semek-next/src/content/proof.ts` (project or game entry: status, text, link),
  `docs/profile/projects-facts.md`, `apps/semek-next/public/work/` screenshots.
- Search: a new or moved URL gets a Search Console indexing request.

Triggers: release or version bump, a new/renamed/removed feature, mode or platform, new screens or key art, a status or
licence change, going public, becoming playable. The full table and the reasons: `docs/PRODUCT-SURFACES.md` in the
erdlabs label repository. Check before you call the change done:

```sh
python3 "${ERDLABS_REPO:?set ERDLABS_REPO}/scripts/check-product-surfaces.py" --slug penpop
```

Never hard-code this product's current version in site copy ("Version 1.2.3" or a bare "1.2.3" value): pages read it
from the catalogue. A past release that an exhibit came from is written `v1.2.3` ("Aufnahme aus v1.2.3").
<!-- product-surfaces:end -->
