# Changelog

All notable changes to Zyn are recorded in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed

- Gapless playback is the default track transition: the next queue entry is
  resolved and queued in ExoPlayer about 20 s before the current song ends, so
  automatic changes run without silence. Fade 1.5 s and Direct remain options.
- Added an optional 6-second Crossfade transition that overlaps two ExoPlayers.
  It is off by default, warns on low-RAM devices, and shows a persistent warning
  while active; Gapless remains the default.
- The Home header follows the app language ("Musik" / "Music") and uses the
  Zyn launcher mark (Z + play) instead of a generic music note; search and
  settings icons use the outlined style.
- A fresh install follows the device locale: Indonesian devices start in
  Indonesian and every other locale starts in English. The saved language
  choice still wins afterwards, and switching it reloads Home and personal
  rows in the new language.
- Home now shows YouTube's own mood chips and uses their browse params, so chip
  labels, mixes, and songs follow the app language instead of a fixed
  Indonesian mood list.
- InnerTube `hl` follows the app language and `gl` follows the device region,
  validated against YouTube's supported regions with a `US` fallback.
- The quick access tiles use language-aware queries, and "Pop Indonesia today"
  became "Trending today".
- Onboarding artist suggestions come from the loaded feed, history, and
  favorites instead of a fixed Indonesian artist list.
- Quick access labels are vertically centered in their cards.
- The selected mood or quick-mix shelf now appears directly below the quick
  access grid, so tapping a chip or mix tile shows results immediately.
- Collection sections opened from Home return to Home on the back arrow and
  system back; sections opened from the Collection tab still return to the hub.
- `HomeFeedCache` is version 3, stores the app language and device region, and
  drops the old app-mapped chips when either changes.

### Fixed

- The bottom navigation ripple now stays inside the active-tab pill instead of
  covering the whole tab.

## [0.1.0] - 2026-12-05

First public release.

### Added

- Synchronized lyrics from LRCLIB with a karaoke view: the active line is
  highlighted, the list scrolls automatically, and tapping a line seeks to it.
- Lite mode keeps karaoke with a solid line highlight and no animation.
- Update checker in Settings for GitHub builds: reads `version.json`, downloads
  the APK, verifies SHA-256, package name, `versionCode`, and signing
  certificate before opening the Android installer.
- `github` and `fdroid` build flavors; `REQUEST_INSTALL_PACKAGES` is present only
  in the `github` flavor.
- License and credits pages, contribution guide, security policy, and privacy
  notes.

### Changed

- Generic internal names were cleaned up: `MusicApplication`, `AppTheme`,
  `AppColors`, `AppPreferences`, `SongThumbnail`, `FilterPill`, `SectionHeader`,
  `BrandLogo`, and `LocalAnimations`.
- Component file renamed to `Components.kt`.
- Version restarted at `0.1.0` (`versionCode` 1) for the first public release.
- The version shown in Settings now comes from `BuildConfig.VERSION_NAME`
  instead of a separate string.
- Ripple effects now follow the shape of cards, chips, rows, and buttons.
- KDoc, comments, documentation, and log messages are written in English;
  Indonesian remains the default UI locale.

### Security

- `allowBackup` is disabled so history, playlists, and preferences are not
  included in device backups.
- Cleartext HTTP is disabled; every endpoint uses HTTPS.
- Update APKs are rejected when the hash, package, version, or certificate does
  not match.

[0.1.0]: https://github.com/Yoganataa/zyn/releases/tag/v0.1.0
[Unreleased]: https://github.com/Yoganataa/zyn/compare/v0.1.0...HEAD
