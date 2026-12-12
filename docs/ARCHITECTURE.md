# Architecture

Zyn is a single-module Android app. The shape is deliberately small: one
activity, one ViewModel, one playback coordinator, and direct use of Room,
InnerTube, and Media3. There is no DI container, repository layer, or navigation
library. This document explains the boundaries so a change lands in the right
place instead of adding a layer.

## Runtime flow

```text
MusicApplication (lazy singletons)
  └── MainActivity
        └── MainScreen (shell + tabs)
              └── MainViewModel (screen, Home, Explore)
                    ├── ExploreSearch (query, results, remote playlist)
                    ├── ExploreDiscover (New releases, Charts, country)
                    ├── SearchSuggestions (debounced autocomplete)
                    ├── ArtistSetup (genre artist suggestions + paging)
                    ├── SongCredits (credits sheet state)
                    ├── Recap (song_stats totals)
                    ├── PersonalHomeCoordinator (rows, seeds, taste caches)
                    └── PlaybackCoordinator (player + queue)
                          ├── MediaController → PlaybackService (two ExoPlayers)
                          ├── InnerTubeClient (browse, radio, stream, lyrics)
                          ├── Room DAOs (favorites, history, stats, playlists, offline)
                          └── QueueStore (JSON snapshot in filesDir)
```

`PlaybackWidgetProvider` paints the 4 × 2 home screen widget from a
`RemoteViews` layout and the last snapshot in preferences. `PlaybackService`
refreshes it on song and play-state changes and receives the widget's previous,
play/pause, and next as service intents, because a broadcast receiver may not
bind a media controller. The widget therefore drives the same session as the
notification instead of starting a second one.

`MainScreen` owns the three-tab shell (`Beranda`, `Jelajahi`, `Koleksi`) and the
full-screen player, settings, setup wizard, and artist/genre picker overlays. The
bottom chrome is one floating dock: a 64 dp navigation row under an optional
mini player section, with 20 dp side margins, a 16 dp bottom margin, 28 dp
corners, and a 420 dp maximum width. The dock overlays the tab lists, and
`LocalBottomContentPadding` animates the list inset so the last row scrolls
clear above it. While a search query is being typed the navigation row collapses
and only the mini player stays, as YouTube Music does, so suggestions keep room
above the keyboard on a 320 dp screen. Tab bodies live in `ui/tabs/`; shared cards and rows live in
`ui/components/`; the player is split into `PlayerScreen`, `PlayerPanels`, and
`WaveSeekBar`.

## State ownership

| State | Owner | Notes |
| --- | --- | --- |
| Screen, selected tab, section | `MainScreen` | Compose `rememberSaveable`, no ViewModel round trip |
| Home feed, chips, Explore chart, personal rows | `MainViewModel` | Network + cache work, hidden feedback; row assembly in `PersonalHomeCoordinator` |
| Explore search, filter, continuations, remote playlist | `ExploreSearch` | Delegated by `MainViewModel`; keeps the ViewModel under the file budget |
| Explore suggestions, New releases, Charts, country picker | `SearchSuggestions`, `ExploreDiscover` | Delegated by `MainViewModel`; debounced autocomplete and two browse pages |
| Local playlist CRUD, saved order, removal undo | `LocalPlaylists` | Delegated by `MainViewModel`; writes positions in one transaction |
| Offline download progress, bulk queue, active list | `OfflineDownloads` | Delegated by `MainViewModel`; stops with the process |
| Download sizes on the device | `MainViewModel` | `offlineStorage` rescanned after each download or removal |
| Backup export and restore | `BackupController` | Runs in `viewModelScope`; restore merges in one Room transaction |
| Genre artist suggestions and paging | `ArtistSetup` | Delegated by `MainViewModel`; live YouTube data only |
| Song credits sheet and its request | `SongCredits` | Delegated by `MainViewModel`; resolves a missing credits id by search |
| Listening recap totals | `Recap` | Reads `song_stats` aggregates when Settings opens the screen |
| Song row actions (radio, share, artist, album, credits) | `LocalSongActions` | Provided once in `MainScreen`; every `SongRow`, player menu, and queue row reads it |
| Playback, queue, radio, transitions, stats session | `PlaybackCoordinator` | Single writer for `PlayerUiState` |
| Settings fields in `PlayerUiState` | `MainViewModel` | Written through `PlaybackCoordinator.updateState` |
| Favorites, history, playlists, offline metadata | Room | Observed as `StateFlow` from DAOs |
| Preferences | `AppPreferences` | SharedPreferences, one key per setting |
| Device tier and budgets | `DeviceProfile` | Detected once per process; not persisted |

`PlayerUiState` is the one observable player model. The ViewModel exposes it and
delegates commands; it does not keep a second copy of the queue or current song.
Settings such as language, theme quality, and lite mode are copied into the same
state so screens observe one object, but only the coordinator writes playback
fields.

## Playback boundaries

`PlaybackCoordinator` owns:

- MediaController binding and the player listener, including the 350 ms delayed
  bind that keeps ExoPlayer creation off the first frame.
- Transport and queue commands (`playSongFromList`, `playAll`, play next, seek,
  shuffle, repeat, sleep timer). Tapping a song replaces the queue with its
  list, starting at that song; tapping the current song toggles play/pause.
  `playAll` starts the list in source order and clears shuffle, while
  `playAllShuffled` builds a new random order.
- Radio growth and reset. Radio entries are `QueueOrigin.RADIO`; starting a new
  explicit song trims stale radio entries after it, while auto-advance, skips,
  and queue taps keep the chain.
- Play history and queue sections. `PlaybackHistory` records the songs that
  actually played and holds the Previous/Next cursor; `PlayerUiState.queueHistory`
  feeds the History section. `QueueOps.sections` splits the upcoming queue into
  Next in queue (`PLAY_NEXT`/`MANUAL`), Continue playing (`USER`), and Autoplay
  (`RADIO`). `QueuePanel` opens at the Now Playing header.
- Shuffle order. Enabling shuffle permutes the Continue playing block once with
  `QueueOps.shuffleContinue`; manual entries stay in front, radio stays at the
  tail, and `shuffleBaseOrder` restores the source order on unshuffle. Next is a
  forward step through that order; it never draws a fresh random index.
- Queue snapshots and restore. Saves are bounded and written by `appScope` so a
  process death does not lose the queue. The v4 snapshot carries origins,
  `sourceLabel`, `sourceKey`, the played history, and the shuffle base order.
  The key is the stable queue identity (`QueueSourceKey`) that lets a playlist's
  Play button toggle a restored queue instead of restarting it.
- Gapless prefetch and crossfade commands. The service performs the player swap;
  the coordinator decides when to prepare and start it.
- The listening session used by `StatsRecorder` (`explicit` vs radio origin).

Pure queue rules live in `player/QueueNavigator.kt` and `player/QueueOps.kt`.
They are unit-tested without Android. The coordinator contains the Android and
Media3 wiring; the ViewModel contains no queue policy.

`PlaybackService` is a `MediaSessionService` around two ExoPlayers. The session
player handles normal playback; the spare player is used only by crossfade.
`ForwardingSimpleBasePlayer` keeps the notification and controller alive across
the handoff. Do not move playback into the ViewModel or the UI.

Silence skipping is service-owned. `SilenceDetectorAudioProcessor` watches the
PCM the renderer feeds it and reports passages silent for about two seconds;
`InstantSilenceDetector` is the pure, unit-tested frame counter behind it. The
service confirms a passage after a short delay, then seeks about 15 s ahead
(never past the last half second, never on tracks under 15 s). Both players
also carry ExoPlayer's own `skipSilenceEnabled` for the coarse cut. The switch
travels from `PlaybackCoordinator` as the `ACTION_SKIP_SILENCE` session
command, and the service re-reads it after a handoff.

Android Auto is served by the same session: `PlaybackService` is a
`MediaLibraryService`, and `MediaLibrary` builds the car tree from local Room
tables plus the device library (offline-first, no network while browsing).
`MediaLibraryIds` holds the pure id/paging rules. Playing from Auto goes
through `PlaybackCommandBus` play requests so the app queue, history, and
stats stay the single writers; without a UI collector the service plays the
one resolved item itself.

## Data and remote

- Room is version 5 with migrations `1→2`, `2→3`, `3→4`, and `4→5` (no schema
  change in the silence/explicit/lyrics/local-library batch; the new prefs live
  in SharedPreferences and `Song.isExplicit`/`localUri` ride along in JSON
  snapshots only). Song
  metadata is duplicated across entities by design; `SongEntities.kt` owns the
  `Song → entity` mappers. New entity fields need a version bump and a
  migration, never destructive fallback on an existing install. Playlist
  membership rows carry a `position` column: read them through
  `PlaylistWithSongs.orderedSongs()`, because Room does not order a `@Relation`.
  Saved albums and followed artists live in `library_albums` and
  `library_artists`; those rows keep the metadata the Collection grid needs.
- `InnerTubeClient` is the remote boundary: WEB_REMIX for browse/search, VISIONOS
  for playback, LRCLIB for lyrics. `InnerTubeParser` is pure and unit-tested.
  Playback must not use ANDROID_VR; it returns `LOGIN_REQUIRED`. `ExplicitFilter`
  (`data/model/ExplicitFilter.kt`) drops songs by YouTube's
  `MUSIC_EXPLICIT_BADGE` mark at the UI boundary only — stored rows keep their
  metadata, explicit-only wins over hide-explicit, and local tracks (no badge)
  are treated as clean.
- `LyricsTranslator` (`data/remote/LyricsTranslator.kt`) is a small
  OpenAI-compatible chat client for lyric translation and romanization. The
  base URL, model, API key, and target language live in Settings
  (`AppPreferences`); the key stays in the app-private prefs file and is never
  written to a backup. Any provider failure returns the original lines, so
  the panel never blanks. The player header opens the lyrics language menu
  (Original / Translated / Romanized); translating or romanizing
  auto-switches to that mode, and a mode saved for an earlier song falls back
  to the original until this song has that version.
- `AiArtistBlocklist` (`data/remote/AiArtistBlocklist.kt`) downloads the
  community AI-artist list (channel ids and `@handle`s) at most once a day
  and caches the body in prefs. Matching is by handle or channel id only —
  Zyn rows carry no channel id, so handle matching is what ships. Blocking is
  off by default and filters Home, Explore, and Related at the UI boundary.
- The device-local library lives in `data/local/LocalLibrary.kt`: picked
  imports persist as JSON in `filesDir/local_library.json`, and the MediaStore
  scan runs only after the user grants media access. Local songs carry
  `localUri` and play by content URI; they never enter favorites, history, or
  stats unless played from the local section.
- `HomeFeedCache` keeps the last good Home feed and chips. An empty response must
  not overwrite good songs; Home falls back to local quick picks.
- `PersonalHomeCache` (version 2) keeps personal rows, including their genre id,
  for 6 hours (12 in lite mode). A schema change discards old caches.
- `StatsRecorder` writes `song_stats` with separate `explicitPlayCount` and
  `radioPlayCount`. `PersonalHomeCoordinator` mixes seeds per `RecommendationEngine.seedMix`:
  recent explicit plays, all-time top explicit plays, and favorites. Radio plays
  rank candidates but never choose seeds.
- On a fresh install with no history, selected genres and onboarding artists seed
  the rows, and one seed slot stays free for an artist pick. Once any history
  exists, genres and artists only produce their own rows, so they cannot crowd
  out the history mix. Genre rows are limited to three (two in lite mode); artist
  rows show up to two picked artists plus the top artist from history.
- Local Quick Picks come from `SongStatsDao.topSince` over the last 30 days, so
  the first Home row needs no network and is not empty on a new install.
- `GenreCatalog` maps 13 stable ids to localized search queries; it contains no
  artists or songs. The setup and Settings artist pickers run a separate artist
  search for each genre, merge the pages round-robin, and keep paging while
  YouTube returns a continuation (no fixed cap), so every genre contributes and
  later artists are not dropped. Because YouTube's artist filter often ends
  after one page, the picker then adds the lead artists from each genre's song
  search; artist rows can show a profile image, song-derived rows use the
  monogram, and feed/history/favorites are used only when no genre is selected.
  The picker's field also runs a debounced live YouTube Music artist search for
  names outside the genre list, so the local list is never the only source.
- Every parsed song row keeps YouTube's `MPTC…` credits id from its "View song
  credits" menu entry. `SongCredits` opens that popup dialog
  (`dismissableDialogRenderer`), not a browse page. Rows restored from Room have
  no id, so the client resolves it with one song search before retrying.
- `ArtistSetup` owns the genre artist suggestions, continuation pages, and the
  Settings picker search; `MainViewModel` only exposes its flows.
- `OfflineManager` owns `files/offline`: it deletes stray `.tmp` files when it
  is constructed, sums finished `.audio` files by `videoId` for
  `offlineStorage`, and clears the folder plus the table for Remove all. The
  management sheet reads `active` from `OfflineDownloads` and reports one batch
  removal instead of one message per song.
- Local playlists have no stored cover; `PlaylistMosaic` builds the collage from
  the songs already loaded, so an empty playlist shows the music-note fallback.
- `BackupController` writes one JSON file (format 1, `app: "zyn"`) with
  favorites, playlists, history, stats, hidden recommendations, saved albums,
  and followed artists. `BackupJson` is pure and unit-tested. Restore merges by
  missing primary key and by maximum for stats, inside one Room transaction, so
  it never deletes a row and a repeated restore adds nothing; offline audio is
  not in the file. The export and the restore both stay in `viewModelScope`.
- Collection sorting lives in `ui/CollectionSort.kt` and reorders the visible
  list only. The selected order is `rememberSaveable` in each list, not
  persisted in preferences.
- Explore uses YouTube's `FEmusic_moods_and_genres` grid and the regional
  `FEmusic_charts` playlist instead of a trending search.
- Explore's typed query asks `music/get_search_suggestions` after a 220 ms
  debounce and reads `searchSuggestionRenderer.suggestion.runs`; a suggestion
  runs the normal search. The blank page adds `FEmusic_new_releases` (album and
  music-video carousels) and `FEmusic_charts` as full pages. The charts country
  list comes from the sort-filter menu's `formItemEntityKey` entries mapped to
  `frameworkUpdates.entityBatchUpdate.musicFormBooleanChoice.opaqueToken`; a pick
  re-browses with `formData.selectedValues`, where `ZZ` means Global, and the
  country labels are exactly YouTube's localized ones. There is no app-side cap
  on the charts shelves or the new-release carousels.
- Explore search keeps seven result kinds: songs, videos, albums, artists,
  community playlists, and featured editorial playlists, next to "Semua". Songs
  and playlists use YouTube's search filters, albums open by browse id, and
  artists open their `UC` browse page. `parseArtistBrowsePage` reads the header,
  the top-songs shelf, the album, single, and similar-artist carousels, and the
  description; `fetchArtistBrowsePage` follows the shelf's "show all" target so
  Play and Shuffle get every top song. The remote detail keeps a back stack, so
  an album opened from an artist returns to that artist. Every result kind
  follows the continuation token with no fixed cap; the "Semua" chip shows one
  page of each. A playlist row loads its browse page, and Play or Shuffle pulls
  the remaining pages before starting. Results are parsed by
  `parseCollectionsFromJsonTree`, which rejects browse ids of the wrong kind so
  an album never lands in the artist section.

## Device budgets

`DeviceProfile` classifies the phone once per process from total RAM and
Android's low-RAM flag. The Low tier is `isLowRamDevice` or up to 3.2 GiB; Mid
goes to 6.2 GiB, High to 10.2 GiB, and anything above is Flagship. The tier picks
lite mode, cover decode quality, Coil memory/disk cache, the number of radio
seeds used for "For you", and whether floating chrome uses a shadow or a border.
A manual Lite toggle still overrides the tier default. Because the profile is not
persisted, a ROM update that changes the low-RAM flag is picked up on the next
launch.

## Updates

`UpdateController` owns the update sheet and the silent check. `UpdatePolicy`
allows one automatic check per 24 hours. The silent path only raises the header
pill; it never downloads or installs. The Settings "Periksa"
button is a manual check and always runs. The `github` flavor sets
`HAS_UPDATER`; the `fdroid` flavor omits the feature.

## Threading and failure handling

- State changes run on the main dispatcher; network, disk, and parsing use
  `Dispatchers.IO`.
- Queue snapshot saves use `MusicApplication.appScope` so they finish after the
  ViewModel is cleared.
- `CancellationException` must be rethrown in playback, download, and update
  coroutines. A cancelled download is not a failed download.
- Every catch logs, rethrows, or sets a user-visible error. Empty catches are
  forbidden. Detekt and `scripts/audit.sh` gate this in CI.

## Why no DI, repository, or navigation layer

There is one module and a fixed set of singletons created lazily in
`MusicApplication`. Constructor wiring is short and visible; a DI framework would
add startup cost, generated code, and a second way to reach the same objects on
2–3 GB devices. Room DAOs are already a narrow data API, and `InnerTubeClient` is
already the remote boundary, so a repository would mostly forward calls.

This is a deliberate trade-off, not a claim that the app could never grow into
those layers. If a second feature module appears, revisit the boundary instead of
adding an abstraction speculatively.

## Where a change goes

| Change | Start here |
| --- | --- |
| Screen, layout, tab | `MainScreen`, `ui/tabs/*`, `ui/sheets/*`, `ui/components/*` |
| Playback, queue, radio, transitions | `PlaybackCoordinator`, then pure rules in `QueueNavigator`/`QueueOps` |
| Home feed, Explore chart, personalization | `MainViewModel`, `PersonalHomeCoordinator`, `HomeFeedCache`, `RecommendationEngine` |
| Explore search, playlist browsing | `ExploreSearch`, `ExploreSearchTab`, `InnerTubeClient` search/browse pages |
| Song row actions, credits | `LocalSongActions` in `ui/components/SongActions.kt`, `SongCredits`, `SongCreditsSheet` |
| API, parsing, lyrics | `InnerTubeParser` or `LrcParser` first; transport in `InnerTubeClient` |
| Persistence | Entity + DAO + `AppDatabase` migration; mapper in `SongEntities.kt` |
| Settings | `AppPreferences`, ID/EN strings, and a control in `SettingsSheet` |

See `AGENTS.md` for commands, invariants, and the device verification checklist.
