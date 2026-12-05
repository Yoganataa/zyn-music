# Changelog

All notable changes to Zyn are recorded in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed

- The Home header now shows a music-note mark and "Music" instead of the Zyn
  wordmark, and the search and settings icons use the outlined style.
- Quick access labels are vertically centered in their cards.
- The selected mood or quick-mix shelf now appears directly below the quick
  access grid, so tapping "Chill Mix" or "Pop Indonesia today" shows results
  immediately.
- Collection sections opened from Home return to Home on the back arrow and
  system back; sections opened from the Collection tab still return to the hub.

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
