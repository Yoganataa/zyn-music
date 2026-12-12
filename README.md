# Zyn

**A lightweight YouTube Music player for Android 7–10 phones with 2–3 GB of RAM.**
Anonymous playback, no ads, no analytics, and personalization that stays on the device.

[![CI](https://github.com/Yoganataa/zyn-music/actions/workflows/ci.yml/badge.svg)](https://github.com/Yoganataa/zyn-music/actions/workflows/ci.yml)
[![Android 7+](https://img.shields.io/badge/Android-7%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue)](LICENSE)
[![Version 0.1.3](https://img.shields.io/badge/version-0.1.3-C9B8FF)](https://github.com/Yoganataa/zyn-music/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Yoganataa/zyn-music/total?label=downloads&color=C9B8FF)](https://github.com/Yoganataa/zyn-music/releases)
[![Website](https://img.shields.io/badge/website-yoganataa.github.io-C9B8FF)](https://yoganataa.github.io/zyn-music/)

## Screenshots

| Home (Beranda) | Player |
| :---: | :---: |
| <img src="website/screenshots/home.webp" alt="Home with mood chips, quick access cards, Quick picks, and the playback dock" width="320"> | <img src="website/screenshots/player.webp" alt="Full player with artwork, wave seek bar, and transport controls" width="320"> |

| Queue (Up Next) | Lyrics |
| :---: | :---: |
| <img src="website/screenshots/queue.webp" alt="Queue panel opened at Now playing, with History above, Next in queue, and Continue playing below" width="320"> | <img src="website/screenshots/lyrics.webp" alt="Synchronized lyrics with the active karaoke line highlighted" width="320"> |

| Setup | Settings |
| :---: | :---: |
| <img src="website/screenshots/setup.webp" alt="First-run setup showing a device radar with the pinned mode, class, cover quality, and recommendation seeds" width="320"> | <img src="website/screenshots/settings.webp" alt="Settings with quick toggle cards and Playback and Display rows that open sheets" width="320"> |

## Why Zyn

- **Light where it matters.** Zyn detects the device tier at launch and picks a
  matching budget: lite mode, cover decode size, image cache, and radio seed
  count. Low-RAM phones start in lite mode, and a manual toggle still wins. The
  release build idles around 46 MB PSS on the 1.8 GB test phone.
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
  timer, notification controls (previous, next, favorite, repeat), and a JSON
  snapshot that restores the queue after process death. Radio
  fills Up Next up to 60 songs and resets when you start a new song.
- **Lyrics and karaoke.** Synchronized LRCLIB lyrics highlight the active line,
  scroll themselves, and seek when tapped. Lite mode keeps karaoke with a solid
  highlight and a slower poll.
- **Personalization on-device.** Home mixes your recent plays, all-time top
  songs, and favorites into "For you", and keeps Quick Picks from the last 30
  days. Selected genres and favorite artists get their own rows and start a
  fresh install. Setup is three short steps: a device check, optional genres,
  and optional artists, with photos, that follow those genres. Radio autoplay may rank
  candidates but never seeds the row. "Not interested" and "Don't recommend this
  artist" are undoable.
- **Music from YouTube's catalog.** Home's YouTube row and chart shortcut,
  Explore's mood/genre grid and regional chart, search, radio, and related songs
  follow the app language and the device region.
- **Offline, favorites, history, playlists.** Sequential downloads with progress,
  a 50-song history, local playlists, and offline songs you can remove at any
  time.
- **Two languages and a calm dark theme.** Indonesian by default, full English
  parity, a lavender accent, and cover gradients extracted without Palette or
  blur.
- **Updates you control.** The GitHub build checks `version.json` at most once
  per day and shows a pill beside the header title; it never downloads on its
  own. The pill opens a sheet with the release notes and the download action.
  Every APK is checked against its SHA-256, package name, version, and signing
  certificate before the Android installer opens. The `fdroid` flavor omits the
  updater.

## Requirements

| | |
| --- | --- |
| Android | 7.0 (API 24) or newer |
| Memory | Tuned for 2–3 GB; tested on a 1.8 GB phone |
| Download | About 3.3 MB |
| Account | None |
| Network | Needed for streaming and lyrics; downloaded songs play offline |
| Languages | Indonesian (default) and English |

## Install

Download the latest APK from
[GitHub Releases](https://github.com/Yoganataa/zyn-music/releases/latest) and
open it on the phone. Installing updates needs the usual "install unknown apps"
permission; the app only opens the system installer after verifying the
download. If the APK will not install, see
[Troubleshooting](docs/TROUBLESHOOTING.md).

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

Before a pull request, run `./gradlew lintGithubDebug detekt` and
`bash scripts/audit.sh`. Documentation changes also run
`bash scripts/check-docs.sh`.

## Docs

### Using Zyn

| Document | What it covers |
| --- | --- |
| [Usage](docs/USAGE.md) | Install, first run, playback, queue, lyrics, offline, settings, updates |
| [Troubleshooting](docs/TROUBLESHOOTING.md) | Install, playback, lyrics, download, update, and search problems |
| [Privacy](PRIVACY.md) | Data stored on the device and network connections |
| [Credits](CREDITS.md) | Libraries, services, and licenses |

### Building Zyn

| Document | What it covers |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | State ownership, playback boundaries, and why there is no DI |
| [Motion](docs/MOTION.md) | Tokens, surfaces, and the low-end rules |
| [Performance](docs/PERFORMANCE.md) | Measured jank, cold start, memory |
| [Testing](docs/TESTING.md) | JVM suites and the device smoke checklist |
| [Release](docs/RELEASE.md) | Versioning, signing, tags, updater |
| [Contributing](CONTRIBUTING.md) | Build, style, and pull requests |
| [Security](SECURITY.md) | Supported versions and vulnerability reporting |

Contributors start with [CONTRIBUTING.md](CONTRIBUTING.md) and `AGENTS.md`.
Agent procedures live in [`.agents/skills/`](.agents/skills/).

## Support

Questions and ideas go to [GitHub Discussions](https://github.com/Yoganataa/zyn-music/discussions).
Bugs and feature requests use the issue forms. Report vulnerabilities through
the private [security advisory](https://github.com/Yoganataa/zyn-music/security/advisories/new),
never in a public issue. See [SUPPORT.md](SUPPORT.md) for what to include.

## Credits and license

Zyn is licensed under the **GNU General Public License v3.0**. See
[LICENSE](LICENSE), [CREDITS.md](CREDITS.md), and [PRIVACY.md](PRIVACY.md).

Maintained by [Yoganata](https://github.com/Yoganataa). Donations go to
[payment.yoganata.me](https://payment.yoganata.me).

Zyn is not affiliated with YouTube, Google, or LRCLIB.
