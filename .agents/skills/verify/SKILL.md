---
name: verify
description: Use when finishing a change in Zyn and before saying it is done. Runs the required gates and the low-end device smoke check, and collects evidence.
---

# Verify a change

Read `docs/TESTING.md` for the full checklist and `AGENTS.md` for the commands.
Report only what actually ran.

## 1. Gates

From the repo root:

```bash
./gradlew testGithubDebugUnitTest
./gradlew lintGithubDebug
./gradlew detekt
bash scripts/audit.sh
```

All four must pass. The audit exits non-zero only for a tracked secret; still
read its other sections for new size, catch, TODO, or brand findings.

## 2. Choose the device work

- Docs-only: the gates are enough. State that no device check applies.
- UI, motion, playback, queue, offline, or update: install the debug APK and run
  the subset of the smoke checklist that the change touches, plus cold start and
  one track play.
- Room: verify the migration on the device with the existing database, not a
  fresh install. Query the affected table with `run-as`.
- Release-only: install `app-github-release.apk` after uninstalling the debug
  build (`adb uninstall me.yoganata.zyn` first; the keys differ).

## 3. Evidence

Keep these in the final report:

- the commands run and their pass/fail;
- the device model, Android version, and APK variant;
- what was tapped and what appeared (screen, snackbar, DB row, log line);
- any path that could not be verified and why.

A green build is not a substitute for the device check when the change is
visible. Do not claim a visual result from a screenshot you did not look at.

## 4. Failure policy

Fix with real evidence, up to three attempts. Then stop and report the failing
test or crash with the full output. Do not bypass with `-x`, delete tests, lower
`compileSdk`, or disable a linter.
