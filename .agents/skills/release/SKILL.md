---
name: release
description: Use when preparing, tagging, or verifying a Zyn GitHub release, including the signed APK, version.json, and the in-app updater path.
---

# Release Zyn

Read `docs/RELEASE.md` for the full procedure. This is the checklist.

## Before the tag

1. `versionCode` and `versionName` bumped in `app/build.gradle.kts`.
2. `CHANGELOG.md` has `## [x.y.z]` with the same version. Keep the Keep a
   Changelog subsections; no date or compare links. 0.1.0 used only `### Added`.
3. `UPDATE_REPO` points at the real repository (`Yoganataa/zyn-music`). A
   wrong repo makes the updater fail quietly.
4. Gates from `docs/TESTING.md` pass and the device smoke check is done.
5. `./gradlew assembleGithubRelease` produces a signed APK. Without
   `keystore.properties` it is unsigned.
6. `apksigner verify --print-certs` shows the expected certificate.
7. The tag equals `v` + `versionName`.

## Publish

The user pushes the tag; do not push or rewrite tags on their behalf.

```bash
git tag -a v0.1.1 -m "Zyn 0.1.1"
git push origin v0.1.1
```

The workflow reads these repository secrets: `RELEASE_KEYSTORE_BASE64`,
`RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. It
fails before building if the keystore secret is empty. Use the same keystore as
earlier releases; a different key makes the updater reject the APK.

It uploads `zyn-music.apk` and `version.json` and writes the notes from the matching
changelog section.

## After

1. Confirm the release has both assets and readable notes.
2. `version.json` has `versionCode` above the installed build, the asset name,
   and a lowercase 64-character `sha256`.
3. Install the asset on the Redmi 4A; "Periksa" in Settings finds it.
4. For a real update path, install the previous `versionCode`, publish the new
   release, and confirm the silent check raises the badge and snackbar. The
   installer still needs the user's confirmation.
5. The `fdroid` flavor keeps `HAS_UPDATER = false`.

Never commit the keystore, passwords, APKs, or a locally generated
`version.json`. Do not delete or move a tag that was already published; ship a
new tag instead.
