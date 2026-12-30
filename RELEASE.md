# Release checklist: PenPop

Current version and open items: [HANDOFF.md](HANDOFF.md). Changes for each
version: [CHANGELOG.md](CHANGELOG.md).

A release is a tagged build, published on the GitHub releases page as a signed
APK with its SHA-256. No store release is planned at present.

Application ID `com.erdlabs.penpop`, `minSdk` 29, `targetSdk` 36, `compileSdk` 37.

## Versioning

- Semantic Versioning with three parts. Before the first public release the
  project stays at `0.x.y`.
- `versionName` is in `app/build.gradle.kts`. `versionCode` is derived,
  `MAJOR * 10000 + MINOR * 100 + PATCH`, and is never typed by hand. The
  maintainers bump both with their own script.
- Move the `Unreleased` section of `CHANGELOG.md` under the new version and date.
  Write its entries for the person using the app; the store text, when there is
  one, is taken from them.

## Signing

Release builds are signed with an upload key that lives outside the repository.
`./gradlew :app:assembleRelease` fails with a message when the key is missing.
Pass the key through the environment, so that no password sits in a file or on a
command line:

```sh
export PENPOP_UPLOAD_STORE_FILE=/path/outside/the/repository/penpop-upload.jks
export PENPOP_UPLOAD_KEY_ALIAS=penpop-upload
read -rs -p "Upload key password: " PENPOP_UPLOAD_STORE_PASSWORD; export PENPOP_UPLOAD_STORE_PASSWORD
export PENPOP_UPLOAD_KEY_PASSWORD="$PENPOP_UPLOAD_STORE_PASSWORD"
```

Check the signer of the built APK. It must show the upload certificate, not the
debug certificate:

```sh
bt="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)"
"$bt/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Android refuses an update signed with a different key, and uninstalling removes
the drawings (backup is off). Keep the same key for every release.

## Checklist

Copy this list into a new "Release X.Y.Z" section below, tick an item only with
the output of its command in hand, and put the output in the release notes. CI
refuses a `v*` tag while any box in this file is unticked.

- Unit tests: `./gradlew :app:testDebugUnitTest` reports 0 failures.
- Device tests: `scripts/check.sh --serial emulator-5554` on an emulator or a device
      you own reports `ok` for the device stage. A skipped stage is not a pass.
- Screenshot baselines: `./gradlew :app:verifyRoborazziDebug` passes, or each
      change was recorded on purpose.
- Release APK built: `./gradlew :app:assembleRelease`.
- Permissions read from the built APK:
      `aapt2 dump permissions app/build/outputs/apk/release/app-release.apk` lists
      only `com.erdlabs.penpop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- The manifest of the built APK is not debuggable, has `allowBackup="false"`,
      and exports only the launcher activity and AndroidX's
      `ProfileInstallReceiver`:
      `aapt2 dump xmltree app/build/outputs/apk/release/app-release.apk --file AndroidManifest.xml`.
- Every PNG in the repository starts with `89 50 4e 47`:
      `git ls-files '*.png' | while read -r f; do head -c 4 "$f" | od -An -tx1; done | sort | uniq -c`
      shows exactly one line, and that line ends in `89 50 4e 47`.
- German and English strings match: `StringResourceParityTest` passes.
- The release APK was installed on a device and started: the start sequence
      runs, and Settings > About shows the version without a commit suffix.
- `README.md`, `CHANGELOG.md`, `PRIVACY.md` and `HANDOFF.md` describe this
      build.
- The annotated tag `vX.Y.Z` matches `versionName` exactly and points at the
      commit that was built, in the public repository `DnaMes/penpop`. Its history
      starts with the 0.9.0 root commit; the pre-0.9.0 history lives in a private
      archive that is never pushed to, tagged from or merged into the public
      repository.
- The GitHub release carries the signed APK, its SHA-256 and the changelog
      entries for the version.

## Release 0.10.0 (2026-12-30)

Built from a fresh clone of this repository at the tagged commit.

- [x] Unit tests: 719 tests, 0 failures (`./gradlew :app:testDebugUnitTest`).
- [x] Device tests: 95 tests, 0 failed on Android 13 emulators (three shards).
- [x] Screenshot baselines: `./gradlew :app:verifyRoborazziDebug` exit 0; the bars were
      re-recorded and the pen palette is new.
- [x] Release APK: versionCode 1000, versionName 0.10.0, signer certificate SHA-256
      `ec65fe2ab22c2cb4760cfb9794b50ea6d3bb583e55a6d89f36300415f65da448`
      (the same upload key as 0.9.2).
- [x] Permissions in the APK: only `com.erdlabs.penpop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- [x] Manifest: not debuggable, `allowBackup=false`, exported components
      `SplashActivity` and `androidx.profileinstaller.ProfileInstallReceiver` only.
- [x] PNG headers: 201 files, all `89 50 4e 47`.
- [x] German and English strings match: `StringResourceParityTest` passes in the unit suite.
- [x] Installed over the published 0.9.2 on an Android 13 emulator: the drawing made in
      0.9.2 is still there, About shows "Version 0.10.0".
- [x] `README.md`, `CHANGELOG.md`, `PRIVACY.md` and `HANDOFF.md` describe 0.10.0.
- [x] Annotated tag `v0.10.0` on the commit that was built.
- [x] The GitHub release carries the signed APK, `SHA256SUMS`, the licence texts and
      the changelog entries for 0.10.0.

## Release 0.9.1 (2026-12-14)

Fixes from the release QA of 0.9.0. Built from a fresh clone of this repository at
the tagged commit.

- [x] Unit tests: 714 tests, 0 failures (`./gradlew :app:testDebugUnitTest`).
- [x] Device tests: 92 tests, 0 failed, 5 skipped on an Android 13 emulator.
- [x] Screenshot baselines: `./gradlew :app:verifyRoborazziDebug` exit 0; the mode
      dialog baselines were re-recorded for its corrected text.
- [x] Release APK built from the clean clone: versionCode 901, versionName 0.9.1,
      signer certificate SHA-256 `ec65fe2ab22c2cb4760cfb9794b50ea6d3bb583e55a6d89f36300415f65da448`
      (the same upload key as 0.9.0).
- [x] Permissions in the APK: only `com.erdlabs.penpop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- [x] Manifest: not debuggable, `allowBackup=false`.
- [x] PNG headers: 197 files, all `89 50 4e 47`.
- [x] German and English strings match: `StringResourceParityTest` passes in the unit suite.
- [x] Installed over 0.9.0 on an Android 13 emulator and started: the workspace
      chooser shows the corrected Pro text, the package reports versionName 0.9.1.
- [x] `README.md`, `CHANGELOG.md`, `PRIVACY.md` and `HANDOFF.md` describe 0.9.1.
- [x] Annotated tag `v0.9.1` on the commit that was built.
- [x] The GitHub release carries the signed APK, `SHA256SUMS`, the licence texts and
      the changelog entries for 0.9.1.

## Release 0.9.0 (2026-12-14)

Built from a fresh clone of this repository at the tagged commit.

- [x] Unit tests: 708 tests, 0 failures (`scripts/check.sh` on the 0.9.0 tree);
      CI `verify` green on GitHub-hosted runners.
- [x] Device tests: 95 tests, 0 failed, 5 skipped on an Android 13 emulator, and
      95 finished, 0 failed on the CI API 34 emulator.
- [x] Screenshot baselines: `./gradlew :app:verifyRoborazziDebug` exit 0.
- [x] Release APK built from the clean clone: versionCode 900, versionName 0.9.0,
      signer certificate SHA-256 `ec65fe2ab22c2cb4760cfb9794b50ea6d3bb583e55a6d89f36300415f65da448`
      (the same upload key as 0.8.x).
- [x] Permissions in the APK: only `com.erdlabs.penpop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- [x] Manifest: not debuggable, `allowBackup=false`, exported components
      `SplashActivity` and `androidx.profileinstaller.ProfileInstallReceiver` only.
- [x] PNG headers: 182 files, all `89 50 4e 47`.
- [x] German and English strings match: `StringResourceParityTest` passes in the unit suite.
- [x] Installed on an Android 13 emulator and started: the start sequence runs, the
      workspace chooser appears, About shows "Version 0.9.0".
- [x] `README.md`, `CHANGELOG.md`, `PRIVACY.md` and `HANDOFF.md` describe 0.9.0.
- [x] Annotated tag `v0.9.0` on the commit that was built, in the public repository.
- [x] The GitHub release carries the signed APK, `SHA256SUMS`, the licence texts and
      the changelog entries for 0.9.0.

## Known limits that do not block a release

- Palm rejection with a child's real grip is not yet tested.
- The adaptive layout has not been checked on a physical Android 16 device.
