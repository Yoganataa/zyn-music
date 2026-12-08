# Release

Zyn ships from GitHub Releases. The `github` flavor includes the in-app updater;
the `fdroid` flavor does not.

## Repository settings

Name: `zyn-music` under `Yoganataa`. Suggested description: "Lightweight
anonymous YouTube Music player for low-RAM Android phones." Suggested topics:
`android`, `kotlin`, `jetpack-compose`, `music-player`, `youtube-music`,
`innertube`, `media3`, `offline-music`, `low-end`.

The repository URL, `UPDATE_REPO`, README links, SECURITY advisory links, and
the issue-template links must all use `zyn-music`.

Checklist before the first push:

- Description and the topics above are set.
- Issues are enabled with blank issues off; Discussions are enabled, otherwise
  the links in `SUPPORT.md` and the issue chooser return 404.
- A social preview image (1280×640) is uploaded in repository settings.
- The four keystore secrets exist: `RELEASE_KEYSTORE_BASE64`,
  `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`.
- GitHub detects the license as GPL-3.0.

## Before tagging

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add the matching `## [x.y.z]` section to `CHANGELOG.md`; no date or compare
   links. 0.1.0 used only `### Added`. The workflow reads the notes from that
   heading, so keep it exactly `## [x.y.z]` with the release version.
3. Confirm `UPDATE_REPO` points at the real repository
   (`Yoganataa/zyn-music`). A wrong name makes the updater fail quietly.
4. Run the gates from `docs/TESTING.md`, the device smoke checklist, and
   `bash scripts/check-docs.sh`.
5. Refresh the README screenshots when the UI changed. They are WebP, 720×1280,
   and taken in the English UI on the target device.
6. Build the signed APK:

   ```bash
   ./gradlew assembleGithubRelease
   ```

   Signing needs `keystore.properties` in the repo root (never committed) with
   `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Without it the
   release APK is unsigned and the workflow will not use it.
7. Verify the signature:

   ```bash
   "$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --print-certs \
     app/build/outputs/apk/github/release/app-github-release.apk
   ```

8. Check the tag matches `versionName` before pushing it. A mismatch fails the
   workflow.

## Tag and publish

```bash
git tag -a v0.1.1 -m "Zyn 0.1.1"
git push origin v0.1.1
```

Pushing the tag runs `.github/workflows/release.yml`:

- decodes the keystore from `RELEASE_KEYSTORE_BASE64`;
- writes `keystore.properties` from `RELEASE_KEYSTORE_PASSWORD`,
  `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`;
- runs `testGithubDebugUnitTest assembleGithubRelease`;
- fails if the tag does not equal `v` + `versionName`;
- uploads `zyn-music.apk` and `version.json` to the GitHub release;
- writes release notes from the matching `CHANGELOG.md` section.

Use the same keystore as the previous releases. A different key makes the
updater reject the APK because the signing certificate no longer matches.

`version.json` contains `versionCode`, `versionName`, `apk`, `sha256`, and
`notes`. The updater reads it from
`https://github.com/<UPDATE_REPO>/releases/latest/download/version.json`; a 404
is treated as "already up to date", so the app is quiet before the first release.

## Verify the release

1. Open the release page and confirm `zyn-music.apk`, `version.json`, and the notes.
2. `version.json` has a 64-character lowercase `sha256` and a `versionCode`
   greater than the installed build.
3. Install the asset on the Redmi 4A and check the in-app "Periksa" button.
4. For a real update path, install the previous `versionCode`, publish the new
   release, then confirm the silent check raises the badge and snackbar and that
   the manual check offers the download. Installation still requires the user to
   confirm the system installer.
5. `fdroid` builds must have `HAS_UPDATER = false`; they never check GitHub.
6. Open the README on a phone and a desktop browser. Confirm the screenshots,
   Docs links, Support links, and issue chooser work.

If the workflow fails, fix the cause and push a new tag; do not move or delete a
tag that other people may have received. Never commit the keystore, passwords,
APKs, or `version.json` generated locally.
