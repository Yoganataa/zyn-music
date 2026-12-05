# Zyn (`me.yoganata.zyn`)

A lightweight YouTube Music player for Android 7–10 devices with 2–3 GB of RAM,
built with **InnerTube**, **Jetpack Compose**, **Media3**, **Room**, and
**Coil**. No login, no ads, no analytics.

[Download the latest release](https://github.com/Yoganataa/zyn/releases/latest) ·
[GPL-3.0 license](LICENSE) · [Credits](CREDITS.md) · [Privacy](PRIVACY.md)

## Features

- **Anonymous InnerTube playback**: `InnerTubeClient` + `InnerTubeParser` use
  `OkHttp` and the platform `org.json` (no JS engine). WEB_REMIX for browsing
  and search, VISIONOS for playback, LRCLIB for lyrics.
- **Three tabs**: Home (greeting, YouTube mood chips, quick access, mixes,
  history, picks), Explore (search + radio feed), and Collection (playlists,
  favorites, offline, history). Player and Settings open as full-screen
  overlays.
- **Locale-aware catalog**: InnerTube `hl` follows the app language and `gl`
  follows the device region, validated against YouTube's supported regions, so
  Home chips, mixes, search, and radio stay in the same language as the UI.
- **Gapless playback (default)**: about 20 s before a song ends, the next queue
  entry is resolved and queued in the same ExoPlayer, so automatic track
  changes have no silence. Fade 1.5 s and Direct remain available; manual skips
  stay instant. Gapless stays on one ExoPlayer for low-RAM devices.
- **Optional crossfade**: a 6-second overlap uses a second ExoPlayer only when
  selected. It warns on devices with 2–3 GB RAM and shows a persistent warning
  while active. Full Mochy-style Crossmix (beat/key/vocal analysis plus a DSP
  chain) is not included because it is much heavier than a crossfade.
- **Karaoke**: synchronized LRCLIB lyrics are parsed into timed lines, the
  active line is highlighted, the list scrolls automatically, and tapping a line
  seeks to it. Lite mode keeps karaoke with a solid line highlight and no
  animation.
- **Dark lavender theme**: background `#0F0F12`, cards `#1B1B21`, accent
  `#C9B8FF`; cover gradients are extracted from artwork without Palette or blur.
  Android 12+ can use the wallpaper accent (Material You) while keeping the dark
  background; the launcher icon has a monochrome layer for Android 13+.
- **Local personalization**: `StatsRecorder` records completion/skip/listening
  time, `RecommendationEngine` scores on-device, and Home shows For You / Most
  Played / Give It a Break / Because You Like X rows. Onboarding picks up to five
  favorite artists; "Not interested" and "Don't recommend artist" feedback is
  undoable.
- **Full player**: wave seek bar, Up Next queue grouped by Played / Now Playing /
  Up Next / Radio, lyrics, related songs, shuffle, repeat (`OFF`/`ALL`/`ONE`),
  sleep timer, and a 1.5-second fade with a single ExoPlayer.
- **Persistent queue**: a v2 `queue.json` snapshot (origin + `sourceLabel`) is
  restored after process death; play-next and add-to-queue are undoable.
- **Automatic lite mode** for `isLowRamDevice` or ≤ 3 GB RAM: thumbnails are
  capped at 160 px and animations are off. Audio quality Low/Normal/High
  (64/128/256 kbps), cover quality Low/Medium/High.
- **Storage**: 16 MB memory + 64 MB disk image cache with real usage and a clear
  button; sequential offline downloads; local favorites, history (max 50), and
  playlists.
- **In-app updates** (GitHub build): checks `version.json`, downloads the APK,
  verifies SHA-256, package name, `versionCode`, and signing certificate, then
  opens the Android installer. The F-Droid build has no install permission and
  no update menu.
- **Two languages**: Indonesian and English, including plurals for song and
  playlist counts. A fresh install follows the device locale: Indonesian
  devices start in Indonesian and every other locale starts in English; the
  catalog uses the same language as the UI.

## Architecture

- Flow: `MusicApplication` (lazy singletons) → `MainActivity` → `MainScreen`
  (three tabs) → `MainViewModel`; `PlayerScreen`, `SettingsScreen`, and
  `OnboardingSheet` are full-screen overlays in `ui/sheets`.
- `MainViewModel` owns screen/player/queue state and calls Room DAOs,
  `InnerTubeClient`, `OfflineManager`, and `MediaController` directly. There is
  no DI, repository, or navigation layer.
- `PlaybackService` is only a `MediaSessionService` around one ExoPlayer. Pure
  queue rules live in `QueueNavigator` and `QueueOps`; `QueueStore` keeps the
  snapshot, `HomeFeedCache` keeps the v3 Home feed, `PersonalHomeCache` keeps
  personal rows, and `HomeChipMapper` trims YouTube's own chips and provides
  locale-aware search fallbacks.
- Karaoke uses the `Lyrics`/`LyricLine` models, the pure `LrcParser`, and
  `KaraokeTiming`; `FullPlayerSheet.kt` only handles position polling,
  auto-scroll, and presentation.
- Personalization: `StatsRecorder` writes `song_stats` through one sequential
  channel, `RecommendationEngine` (pure and testable) selects seeds and scores
  radio candidates, and `MainViewModel` assembles the rows.
  `hidden_recommendations` stores negative feedback. The personal cache lasts
  6 hours (12 in lite mode) and refreshes after three new plays.
- Updates: `UpdateChecker`, `UpdateDownloader`, `ApkVerifier`, and
  `UpdateInstaller` in `data/update`; UI state lives in `UpdateUiState`.
- UI uses `SongThumbnail` (bounded Coil decode, crossfade off),
  `LocalLiteMode`/`LocalAnimations`/`LocalCoverQuality`, and
  `baseline-prof.txt` for install-time AOT compilation.

## Build and test

```bash
./gradlew testGithubDebugUnitTest      # 62 JVM unit tests
./gradlew assembleGithubDebug          # build with in-app updates
./gradlew assembleFdroidDebug          # build without install permission
./gradlew assembleGithubRelease        # R8 + resource shrinking
```

Requires JDK 17+ and Android SDK platform 37.2 + build-tools 37
(`compileSdk = 37`, `compileSdkMinor = 2`). Release uses R8 + resource
shrinking.

Outputs:

- `app/build/outputs/apk/github/debug/app-github-debug.apk`
- `app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk`
- `app/build/outputs/apk/github/release/app-github-release.apk`

### Signing a release

Copy `keystore.properties.example` to `keystore.properties`, fill in the
credentials, and put the release keystore in the project root.
`keystore.properties`, `*.jks`, and `*.keystore` are already ignored by Git.
Without that file the release build still runs but produces an unsigned APK.

For CI, store the keystore as base64 in the `RELEASE_KEYSTORE_BASE64` secret and
set `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and
`RELEASE_KEY_PASSWORD`. The release workflow writes a temporary
`keystore.properties` from those secrets.

## Releases

Every `v*` tag runs `.github/workflows/release.yml`:

1. Build and test the `github` variant.
2. Sign the release APK.
3. Copy the APK to `Zyn.apk` and compute its SHA-256.
4. Generate `version.json` from the version in `app/build.gradle.kts` and the
   notes in `CHANGELOG.md`.
5. Upload `Zyn.apk`, `version.json`, and the release notes to GitHub Releases.

The in-app updater reads
`https://github.com/Yoganataa/zyn/releases/latest/download/version.json`.

## License

Zyn is licensed under the **GNU General Public License v3.0**. See
[LICENSE](LICENSE). This project is not affiliated with YouTube, Google, or
LRCLIB.
