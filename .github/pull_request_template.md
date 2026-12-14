## Why

<!-- What was broken or missing, and why is this the fix? The diff shows the rest. -->

Closes #

## Evidence

<!-- The commands you ran and what they printed. Test counts as numbers.
     A screenshot for anything a person sees. -->

- [ ] `./gradlew :app:testDebugUnitTest`: result:
- [ ] `./gradlew :app:connectedDebugAndroidTest` on a device or emulator (or "not run", with the reason):
- [ ] `./gradlew verifyRoborazziDebug` (if the UI changed)

## Checklist

- [ ] Every new user-visible string is in `values/strings.xml` and `values-de/strings.xml`.
- [ ] Documentation that describes the changed behaviour is updated (README, CHANGELOG, others).
- [ ] No new permission, or the README justifies it in one sentence.
- [ ] No secret, signing key, device serial or personal detail in the diff.
- [ ] The title follows Conventional Commits (`feat:`, `fix:`, `chore:`, `docs:`, `test:`, `refactor:`).
