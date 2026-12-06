# Privacy

Zyn has no accounts, analytics, ads, or third-party tracking. Personalization
and all library data are stored on the device.

## Data stored on the device

- Favorites, playback history (max 50), playlists, listening statistics, and
  display preferences.
- A queue snapshot at `filesDir/queue.json` so playback can resume.
- Home feed and personal recommendation caches.
- Offline audio files at `filesDir/offline`.
- Coil image cache (16 MB memory, 64 MB disk).

This data is not uploaded to a Zyn server. Users can clear the cache,
personalization history, and downloads from Settings or by clearing app data.

## Network connections

- **YouTube / InnerTube** — home, search, radio, and audio stream requests.
  Requests carry a Zyn user-agent and a self-generated anonymous visitor ID;
  there are no login cookies.
- **LRCLIB** — song title and artist are sent to look up lyrics.
- **GitHub** — GitHub builds only. The app checks `version.json` on launch at
  most once per day, or when the user taps "Check" in Settings; a download only
  starts after the user chooses to update.

No data is sent to a server owned by the Zyn developer.

## Permissions

- `INTERNET`, `ACCESS_NETWORK_STATE` — streaming and offline detection.
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` —
  background playback.
- `POST_NOTIFICATIONS` — playback controls in the notification (Android 13+).
- `REQUEST_INSTALL_PACKAGES` — GitHub builds only, to install a verified
  update.

## Policy changes

Important changes are recorded in `CHANGELOG.md` and GitHub releases.
