# Contributing to PenPop

Issues and pull requests are welcome. Bug reports with the steps to reproduce,
the Android version and the device are the most useful thing you can send.

## Before you start

- For anything larger than a typo, open an issue first. It says what you want to
  change and why, and it keeps the branch tied to its reason.
- Read [AGENTS.md](AGENTS.md). It holds the rules a change must keep and the
  commands for building and testing.

## The rules a change must keep

- **No advertising, tracking or analytics**, and no crash reporter that sends data
  off the device. This is not negotiable.
- **No new permission** without a one-sentence justification in the README.
- **German and English**, both, in the same change. Strings go in
  `app/src/main/res/values/strings.xml` and `values-de/strings.xml`, never inline.
  Log messages stay in English.
- **GPL-3.0-or-later.** New source files carry the SPDX header of the existing
  files. Assets need a recorded licence in `ASSETS.md`.

## Branches and commits

- Branch names: `<type>/<issue>-<topic>`, for example `fix/57-audiotrack-mode`,
  where type is `feat`, `fix`, `chore` or `docs`.
- Commits follow [Conventional Commits](https://www.conventionalcommits.org/).
  One logical change per commit.
- `main` stays buildable. Do not force-push a branch that others have pulled.

## Tests

```bash
./gradlew :app:testDebugUnitTest   # JVM tests, no device needed
scripts/check.sh                   # unit tests, plus the device suite if a device is available
```

Device tests need an emulator or a device you own; see
[AGENTS.md](AGENTS.md) for `ANDROID_SERIAL` and `scripts/check.sh --serial`. A new
piece of non-trivial logic comes with a test. A bug fix comes with a test that
fails before the fix.

## Pull requests

- Use the title form `fix: ...`, `feat: ...` and so on.
- Say what was broken or missing and why the change is the fix.
- Include the commands you ran and their results. Add a screenshot for anything a
  person sees.
- Update the documentation the change affects, including `CHANGELOG.md`
  (entries are written for the person using the app).

## Licence of contributions

PenPop is free software under GPL-3.0-or-later (see [LICENSE](LICENSE)). By
submitting a contribution you agree that it is licensed under the same terms, and
that you have the right to submit it under them. There is no separate contributor
licence agreement to sign.

## Security

Do not report security problems in an issue. See [SECURITY.md](SECURITY.md).
