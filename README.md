# Zyn

**A lightweight YouTube Music player for Android 7–10 phones with 2–3 GB of RAM.**
Anonymous playback, no ads, no analytics, and personalization that stays on the device.

[![Android 7+](https://img.shields.io/badge/Android-7%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue)](LICENSE)
[![Version 0.1.0](https://img.shields.io/badge/version-0.1.0-C9B8FF)](https://github.com/Yoganataa/zyn-music/releases/latest)

| Home | Player | Queue |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" alt="Home screen with mood chips, quick access, For you, and the floating mini player" width="250"> | <img src="docs/screenshots/player.png" alt="Full player with artwork, wave seek bar, and transport controls" width="250"> | <img src="docs/screenshots/queue.png" alt="Up Next with the playing song, reorder and remove controls" width="250"> |
| **Lyrics** | **Setup** | **Settings** |
| <img src="docs/screenshots/lyrics.png" alt="Synchronized lyrics with the active karaoke line highlighted" width="250"> | <img src="docs/screenshots/setup.png" alt="First-run device check showing the detected tier and its budgets" width="250"> | <img src="docs/screenshots/settings.png" alt="Settings with the detected device, lite mode, and animation controls" width="250"> |

## Why Zyn

- **Light where it matters.** Zyn detects the device tier at launch and picks a
  matching budget: lite mode, cover decode size, image cache, and radio seed
  count. Low-RAM phones start in lite mode, and a manual toggle still wins. The
  release build idles around 55 MB PSS on the 1.8 GB test phone.
- **Anonymous by design.** No account, no login, no ads, no analytics. Browsing
  and playback use the public InnerTube endpoints; lyrics come from LRCLIB.
- **Your data stays here.** Favorites, history, playlists, play stats, and
  recommendation seeds live in Room and SharedPreferences on the device.

## What it does

- **Gapless playback by default.** The next queue entry is resolved about 20
  seconds before the song ends and appended to the same player, so automatic
  changes have no silence. A 6-second crossfade with a second player, a short
  fade, and a direct switch are also available.
- **A queue that survives.** Play next, add to queue, shuffle, repeat, a sleep
  timer, and a JSON snapshot that restores the queue after process death. Radio
  fills Up Next up to 60 songs and resets when you start a new song.
- **Lyrics and karaoke.** Synchronized LRCLIB lyrics highlight the active line,
  scroll themselves, and seek when tapped. Lite mode keeps karaoke with a solid
  highlight and a slower poll.
- **Personalization on-device.** "For you" grows from songs you actually chose,
  selected genres, favorite artists, and favorites. Setup is three short screens:
  a device check, optional genres, and optional artists. Radio autoplay may rank
  candidates but never seeds the row. "Not interested" and "Don't recommend this
  artist" are undoable.
- **Music from YouTube's catalog.** Home moods, mixes, search, radio, and
  related songs follow the app language and the device region.
- **Offline, favorites, history, playlists.** Sequential downloads with progress,
  a 50-song history, local playlists, and a folder you can clear from Settings.
- **Two languages and a calm dark theme.** Indonesian by default, full English
  parity, a lavender accent, and cover gradients extracted without Palette or
  blur.
- **Updates you control.** The GitHub build checks `version.json` at most once
  per day and shows a badge; it never downloads on its own. Every APK is checked
  against its SHA-256, package name, version, and signing certificate before the
  Android installer opens. The `fdroid` flavor omits the updater.

## Install

Download the latest APK from
[GitHub Releases](https://github.com/Yoganataa/zyn-music/releases/latest) and
open it on the phone. Android 7.0 or newer is required. Installing updates needs
the usual "install unknown apps" permission; the app only opens the system
installer after verifying the download.

## Build

Requires JDK 17+ and Android SDK platform 37.2 with build-tools 37.

```bash
git clone https://github.com/Yoganataa/zyn-music.git
cd zyn-music
./gradlew assembleGithubDebug
./gradlew testGithubDebugUnitTest
```

The debug APK is at `app/build/outputs/apk/github/debug/app-github-debug.apk`.
`assembleGithubRelease` runs R8 and resource shrinking; it is signed when
`keystore.properties` exists. The `fdroid` flavor is built the same way with
`assembleFdroidDebug`.

## Docs

| | |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | State ownership, playback boundaries, no DI |
| [Motion](docs/MOTION.md) | Tokens, surfaces, and the low-end rules |
| [Performance](docs/PERFORMANCE.md) | Measured jank, cold start, memory |
| [Testing](docs/TESTING.md) | JVM suites and the device smoke checklist |
| [Release](docs/RELEASE.md) | Versioning, signing, tags, updater |

Contributors start with [CONTRIBUTING.md](CONTRIBUTING.md) and `AGENTS.md`.
Agent procedures live in [`.agents/skills/`](.agents/skills/).

## Credits and license

Zyn is licensed under the **GNU General Public License v3.0**. See
[LICENSE](LICENSE), [CREDITS.md](CREDITS.md), and [PRIVACY.md](PRIVACY.md).

Zyn is not affiliated with YouTube, Google, or LRCLIB.
