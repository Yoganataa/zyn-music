# Changelog

All notable changes to Zyn are recorded in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and versions follow [Semantic Versioning](https://semver.org/).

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
