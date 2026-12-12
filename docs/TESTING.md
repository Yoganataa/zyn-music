# Testing

Two layers: fast JVM tests for pure logic, and a manual smoke checklist on the
low-end device for anything that touches the UI, playback, Room, downloads, or
the updater.

## JVM tests

```bash
./gradlew testGithubDebugUnitTest
./gradlew testGithubDebugUnitTest --tests me.yoganata.zyn.QueueOpsTest
```

The JVM suite must stay free of Android APIs; add the real `org.json` test
dependency when a parser needs it.

| Area | Suites |
| --- | --- |
| InnerTube, locale, chips | `InnerTubeParserTest`, `ContentLocaleTest`, `HomeChipMapperTest` |
| Queue and playback helpers | `QueueNavigatorTest`, `QueueOpsTest`, `QueueSnapshotCodecTest`, `CrossfadeCurveTest` |
| Personalization and data | `RecommendationEngineTest`, `PersonalHomeCacheTest`, `SongEntitiesTest`, `AppLanguageTest`, `DeviceProfileTest`, `GenreCatalogTest` |
| Lyrics | `LrcParserTest`, `KaraokeTimingTest`, `LyricsDisplayModeTest` |
| Updates | `UpdateCheckerTest`, `UpdatePolicyTest` |
| Formatting | `FormattersTest` |

Rules:

- Test pure logic, not `MainViewModel`. Extract a helper when a test would need
  an Android runtime.
- One behaviour per test, descriptive name, no shared mutable state.
- Cover the failure path: cancellation, empty response, invalid JSON, stale
  cache, 404, corrupt queue snapshot.
- Never delete or skip a test to make a build pass. If a test is wrong, fix the
  test and the behaviour in the same commit.

## Gates

```bash
./gradlew lintGithubDebug
./gradlew detekt
bash scripts/audit.sh
bash scripts/check-docs.sh
```

Detekt 2.x is required for Kotlin 2.4/Gradle 9. Its baseline is in
`config/detekt/baseline.xml`; new findings fail the build. Regenerate the
baseline only after checking each new finding is acceptable.

`scripts/audit.sh` reports files ≥1,500 lines, empty or unhandled broad catches,
TODO/FIXME, secrets, project names outside `CREDITS.md`, and the test/dependency
inventory. It exits non-zero only for a tracked secret. `scripts/check-docs.sh`
verifies relative links, anchors, heading structure, fence languages, and
trailing whitespace; it fails on any finding.

## Device smoke

Use the debug APK for iteration and the release APK for the final check. Debug
and release use different keys, so uninstall one before installing the other.
Device: Redmi 4A, Android 10, ~1.9 GB RAM.

```bash
./gradlew assembleGithubDebug
adb -s <serial> install -r app/build/outputs/apk/github/debug/app-github-debug.apk
```

Checklist:

1. First install: the device step shows a radar with the mode, class, cover
   quality, and seed count, with details behind a disclosure, and cannot be left
   without Continue. Genres are tinted pills with a discovery row; artists show
   photos or initials. Both optional steps can be skipped without blocking
   playback, and both pickers reopen from Settings. With several genres picked,
   the artist list shows every genre's first page (not a fixed 20), and
   scrolling to the end loads more when YouTube has another page.
2. Cold start; Home is never empty and "Pilihan untukmu" is filled.
3. Switch all three tabs and open a collection section; back returns correctly.
4. Play a song, pause, resume, previous, next; open the queue panel and confirm
   it opens at **Now playing** with **History** above, **Continue playing**
   below, and radio entries under **Autoplay**. With shuffle on, Next twice,
   Previous twice, Next again must retrace the same songs; skipping must not
   shrink the queue. Repeat the panel check with **Add to queue** to see
   **Next in queue**, then force-stop and reopen to confirm the queue, history,
   and shuffle order restore.
5. Open the player: cover, title, artist, and gradient crossfade on a track
   change. Load lyrics; karaoke follows.
6. Favorite a song and add it to a playlist; the add-to-playlist sheet lists
   local playlists and **Create** opens the name dialog.
7. Start an offline download; wait for "Selesai", then check the row and
   `filesDir/offline`.
8. Search, open a result, and return.
9. Settings: Quick settings, Playback, Display, Storage, Personalization, About,
   and Links are grouped as seven sections. Tapping anywhere on a quick card or
   switch row toggles it. Track transition, audio quality, album cover, and
   language rows show the current value and open a bottom sheet; language
   applies after the activity recreates. The cache clears, the hidden-artists
   row opens its sheet, and the link rows open the browser.
10. Update check: the "Periksa" button opens the update sheet and reports the
    current state; a silent check writes `last_update_check`, raises the header
    pill, and never downloads. **Later** keeps the pill, **Ignore this version**
    hides it, and dismissing the sheet during a download leaves the transfer
    running.
11. Floating dock: the navigation row and the optional mini player section share
    one surface with favorite/play/next controls. List content is visible behind
    the dock, and the last row can scroll clear above it. The Low tier uses a
    border instead of a shadow.
12. Motion: with lite mode on, tabs, player, and track changes still animate;
    toggle lite off for full motion.

Useful evidence commands:

```bash
adb shell dumpsys gfxinfo me.yoganata.zyn reset
adb shell dumpsys media_session | grep PlaybackState
adb shell "run-as me.yoganata.zyn sqlite3 databases/zyn_local.db 'SELECT videoId, explicitPlayCount, radioPlayCount FROM song_stats LIMIT 5;'"
adb exec-out screencap -p > /tmp/zyn-screen.png
```

## When a test fails

Try to fix it three times with real evidence. If it still fails, stop and report
the failing test with the full output. Do not bypass with flags, delete tests, or
disable checks.
