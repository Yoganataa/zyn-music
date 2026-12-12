# Zyn — Agent Notes

Zyn (`me.yoganata.zyn`) is a single-module Android music player built on InnerTube (YouTube Music), Jetpack Compose Material3, Media3, Room + KSP, Coil 3, and OkHttp. It is anonymous: no login, no ads, no analytics. It targets Android 7–10 devices with 2–3 GB RAM; low-memory choices are requirements, not preferences.

User instructions in chat override this file. When a convention changes, update this file in the same commit.

## Start here

| Need | Source |
| --- | --- |
| Build, test, lint, device check | this file |
| State ownership, playback boundaries, why no DI | `docs/ARCHITECTURE.md` |
| Motion tokens and surface transitions | `docs/MOTION.md` |
| Measured jank, cold start, memory | `docs/PERFORMANCE.md` |
| Product, install, screenshots | `README.md` |
| Third-party credits | `CREDITS.md` |
| Version, SDK, `UPDATE_REPO` | `app/build.gradle.kts` |
| Release pipeline | `.github/workflows/release.yml` |
| R8 and baseline profile | `app/proguard-rules.pro`, `app/src/main/baseline-prof.txt` |

## Commands

Run from the repo root with the checked-in wrapper. JDK 17+ (JDK 21 works) and `ANDROID_HOME` are required; `local.properties` is not committed. Gradle is capped at a 1.5 GB heap with two workers and the Kotlin daemon at 1 GB (`gradle.properties`), which keeps a 2 GB host usable; raise them only with RAM to spare, and run `./gradlew --stop` to release the daemons.

- All JVM tests: `./gradlew testGithubDebugUnitTest`
- One suite: `./gradlew testGithubDebugUnitTest --tests me.yoganata.zyn.FormattersTest`
- Static check: `./gradlew lintGithubDebug`
- Detekt gate: `./gradlew detekt` (baseline in `config/detekt/baseline.xml`)
- Repo audit: `bash scripts/audit.sh` (size, catches, TODO, secrets, brand, inventory)
- Docs check: `bash scripts/check-docs.sh` (relative links, anchors, headings, fences)
- UI benchmark: `bash scripts/benchmark-ui.sh <serial>` (release build, playback running)
- Debug APKs: `./gradlew assembleGithubDebug` and `./gradlew assembleFdroidDebug`
- Release APK: `./gradlew assembleGithubRelease` (R8 + resource shrinking; signed only when `keystore.properties` exists)
- Outputs: `app/build/outputs/apk/github/debug/app-github-debug.apk`, `.../fdroid/debug/app-fdroid-debug.apk`, `.../github/release/app-github-release.apk`

Build gotchas:

- AGP 9 uses built-in Kotlin. Do not add the `kotlin-android` plugin or `kotlinOptions`; `jvmTarget` follows `compileOptions.targetCompatibility` (17).
- Compose 1.13 requires compileSdk 37.1+. This project uses `compileSdk = 37` with `compileSdkMinor = 2`, so SDK platform 37.2 and build-tools 37 must be installed.
- The `github`/`fdroid` flavor is part of every task name; there is no unflavored variant.

## Architecture map

One module, one activity, no DI, repository, or navigation layer. Keep small changes in this shape.

- `MusicApplication` (lazy singletons) → `MainActivity` → `MainScreen` → `MainViewModel`.
- `MainScreen` is the three-tab shell (Beranda / Jelajahi / Koleksi); the tab bodies live in `ui/tabs/HomeTab.kt`, `ExploreTab.kt`, and `CollectionTab.kt`, shared pieces in `ui/components/`. `ExploreTab` shows the default chart, moods, New releases, and Charts; a submitted query hands off to `ExploreSearchTab` (chips, song rows, playlist cards, remote playlist page). `PlayerScreen`, `PlayerPanels`, `SettingsScreen`, `OnboardingSheet`, `ArtistPickerSheet`, and `GenrePickerSheet` are full-screen overlays in `ui/sheets/`. Home and Collection share one floating dock (mini player over the tab row); Explore is a full-screen search page with no dock, no brand header, and a field that takes focus with the keyboard up on entry, so system back is its way home. Tab lists read `LocalBottomContentPadding` so the last row clears the dock.
- `MainViewModel` owns screen, Home, and personalization state and calls Room DAOs, `InnerTubeClient`, and `OfflineManager` directly; `Recap` aggregates `song_stats` for the Settings recap screen, and `BackupController` writes and merges the JSON backup. `ExploreSearch` holds the Explore search results, filter, continuations, and open remote playlist; `ExploreGenres` holds the default chart genre feed; `ArtistSearch` holds the live artist search; `ArtistSetup` builds the genre artist suggestions and their paging; `SearchSuggestions` debounces the Explore autocomplete; `ExploreDiscover` owns the New releases and Charts pages and their country picker; `SongCredits` owns the credits sheet; `LocalPlaylists` owns playlist CRUD and the removal Undo; `OfflineDownloads` owns download progress, the in-flight list, batch removal, and Remove all; `MainViewModel.offlineStorage` holds the finished file sizes. `PlaybackCoordinator` owns the Media3 `MediaController`, player/queue state, transport, radio growth, queue snapshots, and the stats session; the ViewModel delegates playback to it.
- `PlaybackService` is a `MediaSessionService` around two `ExoPlayer`s: the session player and a spare used only by crossfade. `ForwardingSimpleBasePlayer` keeps the notification and controller alive across the handoff. `PlaybackWidgetProvider` paints the 4×2 home screen widget from the last snapshot in preferences and sends previous/play-pause/next as service intents; the service refreshes the widget from its player listener. Queue rules are pure in `QueueNavigator` and `QueueOps`; `QueueOrigin` is USER / PLAY_NEXT / MANUAL / RADIO. The notification's previous, next, favorite, and repeat buttons are custom session commands: `PlaybackService` forwards them over `PlaybackCommandBus` to the ViewModel, and `publishNotificationState` keeps the heart and repeat icons in step.
- The queue panel has five sections in play order: History (the actual played order from `PlaybackHistory`), Now Playing, Next in queue (`PLAY_NEXT`/`MANUAL` entries), Continue playing (remaining `USER` entries, subtitle from the queue source), and Autoplay (`RADIO`, subtitle "Lagu serupa"). It opens at the Now Playing header; History sits above and scrolls out of view. Add to queue inserts into the manual block after the current song, not at the end. Queue rows keep one overflow menu (move up, move down, remove), and a long-press drag reorders within Next in queue or Continue playing; both call `QueueOps.move` so the current song never changes.
- Previous/Next follow `PlaybackHistory`, not `currentIndex - 1`. Previous returns to the song that actually played, including with shuffle on; Next replays the forward history before picking a new queue entry. Skipping, queue taps, and Next/Previous never trim the radio chain: only a new explicit song or `playAll` resets/trims it.
- Shuffle is a one-time permutation of the Continue playing block (`QueueOps.shuffleContinue`); manual entries stay in front and radio stays at the tail, and unshuffle restores the saved source order. Next is a forward step through that order, never a fresh random pick.
- Gapless is the default: resolve the next entry ~20 s before the end and append it to the active player. Crossfade uses the spare player, `CrossfadeCurve`, and PCM for up to 6 s, then swaps the session; it warns on ≤3 GB RAM. FADE and DIRECT keep the one-item path. `PlaybackAudioFocus` manages focus with `handleAudioFocus = false` on both players.
- Queue survives process death: `QueueStore` writes an atomic JSON snapshot to `filesDir/queue.json` (v4 origins + `sourceLabel` + `sourceKey` + `historyIds` + `shuffleBaseIds`; v1 is decoded as all-USER, v2 without history, v3 without the source key), restores it paused, and resolves the stream on play.
- Data: Room stores favorites, history, song stats, hidden recommendations, playlists, offline metadata, saved albums, and followed artists; SharedPreferences stores settings. `HomeFeedCache` keeps the home feed and chips and must not overwrite good songs with an empty response; when YouTube returns no songs, Home falls back to local quick picks. `PersonalHomeCache` (version 2, stores the genre id) keeps personal rows for 6 h (12 h in lite mode). Offline audio is in `filesDir/offline`; `OfflineManager` wipes stray `.tmp` files at construction because a killed process leaves one behind.
- Remote: `InnerTubeClient` (WEB_REMIX for browse/search, VISIONOS for playback, LRCLIB for lyrics) plus the pure `InnerTubeParser`. `hl` follows the app language; `gl` follows the device region with a supported-region fallback. Do not switch playback to ANDROID_VR; it returns `LOGIN_REQUIRED`.
- Explore search: the chips are Semua / Lagu / Video / Album / Artis / Playlist / Pilihan, and every chip follows YouTube's continuation token with no cap. Semua loads one page of each and does not page. Playlist results use the community-playlist params (`EgeKAQQoAEABagoQAxAEEAoQCRAF`); the featured params only return editorial lists. Albums open by `MPRE` browse id; artists open their `UC` browse page through `parseArtistBrowsePage` (top songs, albums, singles, similar artists, description), and `fetchArtistBrowsePage` follows the top-songs "show all" target so Play and Shuffle get the full list. The artist page's rows navigate through a small back stack in `ExploreSearch`, so an album opened from an artist returns to that artist. The artist header defaults to YouTube's 12:5 banner (the same `thumbnail` node also offers square sizes); request it with `Formatters.thumbnailUrlFor(url, widthPx, heightPx)` rather than the square overload, or the photo gets a double crop. **Settings → Tampilan → Tampilan halaman artis** switches to `ArtistCompactHero`: it keeps the square search avatar because square-cropping the wide banner cuts the subject, and the bar sits above the list instead of floating over it. `ArtistTopBar` floats over the banner and swaps transparency for the page color as it scrolls away; the name and monthly audience are drawn on the banner's faded lower edge. Album and remote playlist headers paint `rememberArtworkWash(coverUrl)` behind their fixed header, and the recap uses the top song; the wash is the player's 32 px extractor fading into the page, so it adds no blur, Palette API, or full-size second bitmap. Collection section pages (Favorites, Offline, Local, History, Playlists, Albums, Artists, local playlists) use `CollectionHero` instead: a 4:1 strip of up to four covers that scrolls with the list, the title and stats below it, and `rememberCoverStripBarAlpha` fading the floating bar to solid. A page without artwork keeps the strip as a tinted band with the note tile; Local passes `LocalGradient`. Opening a card loads the remote page, and Play, Shuffle, or Download first pulls every remaining page so the queue and download are not cut at the first 100 songs. Playlist headers show the song count and total duration. A remote page also has Share, and community playlists add Save, which copies every continuation page into a new local playlist; albums and artists do not, because the header bookmark is their save. The loaded songs can be filtered from the header search. Albums and artists carry a bookmark that writes `library_albums` / `library_artists`; Collection's Album and Artist sections read those tables.
- Explore discover: the typed query shows YouTube's search suggestions (`music/get_search_suggestions`, `searchSuggestionRenderer.suggestion.runs`) after a 220 ms debounce, plus a "Cari …" row. The blank page adds New releases (`FEmusic_new_releases`: album carousel from `musicTwoRowItemRenderer`, music-video carousel from its watch endpoint) and Charts (`FEmusic_charts`). Charts countries come from the sort-filter menu's `formItemEntityKey` options mapped to `frameworkUpdates.entityBatchUpdate` `musicFormBooleanChoice.opaqueToken`; a country choice re-browses with `formData.selectedValues` (`ZZ` is Global), and YouTube localizes every label. Both discover pages live under `ExploreDiscover.Page` and use the same remote back stack rules as search.
- Personalization is local-only: `StatsRecorder` writes `song_stats` and separates `explicitPlayCount` from `radioPlayCount`. `PersonalHomeCoordinator` mixes recent explicit plays, all-time top explicit plays, and favorites as seeds (`RecommendationEngine.seedMix`, 3/4/6 seeds by tier); radio plays may rank candidates but never become seeds. Selected genres and onboarding artists only start a fresh install and always get their own rows; Local Quick Picks come from the last 30 days. Rows are cached and refreshed after new plays, deferred while audio is playing.
- First-run setup is three steps: a non-skippable device check, optional genres plus discovery level, and optional favorite artists. `GenreCatalog` maps 13 stable ids to localized YouTube searches; artist suggestions in setup and Settings come from per-genre artist searches with profile images plus the lead artists of each genre's top songs, merged round-robin; artist pages keep loading while YouTube returns a continuation (no fixed cap), the search field runs a debounced live YouTube Music search for names outside the list, and feed/history/favorites are used only when no genre is chosen. Never hardcode artists or songs. Setup has its own visual variants: tinted genre pills (`GenreSelector(pillStyle = true)`) and monogram artist rows plus five slots (`ArtistSelector(onboardingStyle = true)`); the Settings pickers keep the two-column genre grid and profile photos. Below 340 dp or above 1.15 font scale the device metrics become full-width rows, the radar shrinks, and the discovery options wrap, so no label is squeezed. `onboardingDone` is written only when setup finishes, and the overlay is visible on the first frame of a fresh install; never delay it behind Home.
- Updates: `data/update` contains the checker, downloader, SHA-256 verifier, and installer. `UpdateController` runs one silent check per 24 h (`UpdatePolicy`), raises a Settings badge plus a snackbar, and never downloads automatically; the Settings "Periksa" button always works. The `github` flavor enables `HAS_UPDATER`; `fdroid` omits it.

## Where changes go

| Change | Start here |
| --- | --- |
| Screen, layout, tab | `MainScreen`, `ui/tabs/*`, or `ui/sheets/*`; shared pieces in `ui/components/`; state in `MainViewModel` |
| Queue, shuffle, repeat, play-next | `QueueNavigator` / `QueueOps` first; wire in `PlaybackCoordinator` |
| Landing page | `website/index.html`, `website/main.js`, `website/styles.css`; design and deploy rules in `docs/WEB.md` |
| Explore search, playlist browsing | `ui/ExploreSearch.kt` state, `ui/tabs/ExploreSearchTab.kt` UI, `InnerTubeClient` search/browse pages |
| Explore suggestions, New releases, Charts | `SearchSuggestions` / `ExploreDiscover` state, `ui/tabs/ExploreDiscoverSections.kt` and `ExploreDiscoverPages.kt` UI |
| Playlist covers, download manager | `ui/components/PlaylistMosaic.kt`, `ui/sheets/OfflineManagerSheet.kt`, `OfflineManager` / `OfflineDownloads` |
| Home screen widget, listening recap | `widget/PlaybackWidgetProvider.kt`, `ui/Recap.kt`, `ui/sheets/RecapScreen.kt` |
| Backup file, collection sort | `ui/BackupController.kt`, `data/backup/BackupJson.kt`, `ui/CollectionSort.kt` |
| Song menu actions, radio, credits | `ui/components/SongActions.kt` (`LocalSongActions`), `SongCredits`, `InnerTubeClient` song credits |
| API, parsing, lyrics | `InnerTubeParser` / `LrcParser` first; transport in `InnerTubeClient` |
| Persistence, cache | Room entity + DAO + `AppDatabase` migration; cache class |
| Setting or preference | `AppPreferences`; add ID/EN strings and a UI control |
| Setup, device tier, genres | `OnboardingSheet`, `DeviceProfile`, `GenreCatalog`; seed wiring in `MainViewModel` |

## Invariants and gotchas

Only rules that are not obvious from the code:

- Localization: KDoc, comments, logs, and docs are English. UI strings live in `values/strings.xml` (Indonesian default) and `values-en/strings.xml`; add both. `UiMessage(resId, args)` resolves messages with the activity locale. Only `id` and `en` are packaged (`resourceConfigurations`); a new language needs that list, the strings, and `AppLanguage`.
- Device budgets: `DeviceProfile` classifies once per process; Low is `isLowRamDevice` or ≤3.2 GiB RAM, Mid ≤6.2, High ≤10.2, else Flagship. The tier drives the Lite default, cover decode, Coil caches, seed count, and nav shadow (Low uses a border). Lite shortens motion and keeps the low-RAM default cover quality; it never turns motion off, an explicit cover choice wins, and a manual Lite toggle wins. Cover requests use the drawn size and rewrite the source URL to it, so a quality level is visible. Video thumbnails have no size parameter, so they swap to the mq/hq/sd/maxres rendition that fits, a 2:1 decode box keeps the pixels when a centre crop trims a 16:9 still, and a missing rendition falls back to the next smaller file. Collection heroes ask for a square at the slot width because `=w-h` is a bounding box. Do not add blur, Palette, DataStore, a JS engine, or a second image loader. Coil is v3 (`coil3.*`).
- Motion: read `LocalMotion.current`; never hard-code a duration. Full is 150/250/350 ms with a 24 dp slide, lite is 100/120/150 ms with 8 dp and no scale. Tab switches fade the incoming tab only; wrapping both tabs in `AnimatedContent` doubled jank on the Redmi 4A (see `docs/PERFORMANCE.md`).
- Large text: the UI must stay usable at 320 dp wide with `font_scale` 1.3, the elderly setup on the Redmi 4A. Let option and action rows wrap (`FlowRow`), move a trailing action below its copy (Settings uses `useStackedSettingActions`), or drop a secondary dock action instead of shrinking or clipping labels. The player cover takes its size from the measured panel, never a fixed height reserve, and long titles get two lines.
- Settings switches must read Compose state. `autoDownloadOnLike`, `autoDownloadSavedCollections`, and `blockAiArtists` mirror their preference in a `...State` backing field in `MainViewModel`; a plain getter leaves the switch on its old value and delays the block-AI filter until the next recomposition.
- Settings density: option rows share the card width when the measured labels fit, and a subtitle should stay on one line at 411 dp. When the labels do not fit, the row wraps instead of squeezing a label into a narrower pill. Quick-setting cards are two columns only at ≥340 dp with font ≤1.15; below that they become full-width rows. Choice rows (transition, quality, cover, language) show the active value and open a bottom sheet; under the same threshold the value moves under the subtitle. The About card stacks its three fact columns below 380 dp or above 1.15 font scale.
- Sheets: lists and actions use `AppBottomSheet` (drag handle, max 560 dp, scrolling body), and each host keeps one `activeSheet` value so two sheets never stack. Destructive confirmations and text input stay dialogs. An update download survives dismissing its sheet: the sheet only hides, the header pill reports progress, and Cancel is the one explicit stop.
- Song actions: `MainScreen` provides one `LocalSongActions` for every `SongRow`, the player header, and queue rows, so the six actions have a single wiring point. Start radio plays the seed song and lets the radio chain fill the queue; Go to artist/album resolves the name with one YouTube search and opens the Explore remote page; credits use the row's `MPTC…` id and fall back to one song search for songs restored from storage.
- Local playlists: a playlist page opens on the shared `CollectionHero` (4:1 cover strip, name and stats below, floating bar), and the list row carries the 44 dp collage. `PlaylistMosaic` uses up to four distinct song covers and the music-note fallback for an empty playlist.
- Local playlists: the page menu opens search, rename, sort, share, edit order, and delete. Rows swipe left or use the row menu to remove with an Undo snackbar (`MainViewModel.playlistRemoval`); edit order turns rows into fixed-height drag handles that persist through `PlaylistDao.updatePosition` in one transaction, and sort rewrites that stored order. The add-to-playlist sheet has one field that both filters existing playlists and names a new one. Recent searches live in `zyn_prefs` (`recent_searches`, newest first, max 8) and show as rows under the empty Explore search field.
- Theme: fixed dark theme (`#0F0F12`, cards `#1B1B21`, lavender `#C9B8FF`); dynamic color is accent-only. Full-screen overlays outside `Scaffold` must provide `LocalContentColor`, or text turns black on the artwork.
- Karaoke: `LrcParser` + `KaraokeTiming` drive `KaraokeLyrics`; it polls `currentPositionMs()` and auto-scrolls. Lite mode polls at 250 ms and uses a solid active-line highlight instead of the wipe. The language mode lives in the player header (`LyricsModeButton`), never over the words, and `LyricsState.effectiveDisplayMode` falls back to the original until the song has that version.
- Playback position is not in `PlayerUiState`; `MiniPlayerProgress` and `WaveSeekBar` poll `currentPositionMs()` once per second so a playing track does not recompose the screen.
- Queue behavior: tapping a song replaces the queue with its list, starting at that song; tapping the current song toggles play/pause. **Add to queue** and **Play next** are the only actions that keep the current queue. **Putar** (`playAll`) starts the list in source order and turns shuffle off, but toggles play/pause when that list is already the active queue (`sourceKey`); the header shows Pause/Resume then. **Acak** (`playAllShuffled`) always builds a new shuffled queue with a random first song. A new explicit song resets the radio chain and drops stale RADIO entries after it so Up Next reseeds; skips and radio auto-advance keep the chain. The chain fills up to 60 songs and appends when 3 remain.
- Sleep timer is a sheet (`SleepTimerSheet`): 1/5/10/15/25/30/45/60-minute presets, −1/+1-minute steps while active, a custom minute field (1–1440), "Akhir lagu ini", and "Matikan". The player header shows the remaining minutes or the end-of-song mode. A preset replaces end-of-song; end-of-song pauses on the next automatic transition or `STATE_ENDED`.
- Player cover: two artwork styles share one chrome (`PlayerLayout` in Settings → Tampilan). **Full-bleed** (default) runs the cover edge to edge under the header and fades it into the page tint; the fade color is the page gradient's color at that height, so there is no seam. **Card** keeps the 28 dp rounded square. Full-bleed requests and decodes the measured screen width (cap 1080, 720 in lite mode); the card keeps 544 px (`PLAYER_COVER_PX`). List rows keep 120/226 px URLs. Never duplicate the header, seek bar, or tabs for a layout.
- Stats: completion is ≥85% of duration; a skip is under 30 s or 30% of duration. Hidden recommendations ("Tidak suka", "Jangan rekomendasikan artis") update rows immediately and are undoable.
- Room is v5 with `exportSchema = false`; `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, and `MIGRATION_4_5` must stay. Entity changes need a version bump plus a migration; never destructive fallback on an existing install. Playlist songs carry a `position` column; read them through `PlaylistWithSongs.orderedSongs()`, never Room's row order. Song metadata is duplicated across six entities and `toSong()`/`SongEntities.kt` mappers; update all. Saved albums and artists are metadata only, so their lists render offline.
- Cancellation must be rethrown in playback, download, and update coroutines; otherwise a rapid track change or cancelled download is reported as a failure. Empty catches are forbidden: every catch logs, rethrows, or sets a user-visible error.
- `PlaybackCoordinator` binds the `MediaController` ~350 ms after init so ExoPlayer creation does not compete with the first frame; `awaitController()` re-binds if the user taps earlier. Keep the delay.
- `MainActivity.attachBaseContext` pins a configuration snapshot to apply the app language. `onResume` must recreate when the system `fontScale` or `densityDpi` differs from that snapshot, or the UI keeps the old scale after a font or display size change made while the app was in the background.
- Source files have a 1,500-line soft limit; split by responsibility, not by layer. `./gradlew detekt` and `scripts/audit.sh` run in CI.
- JVM tests need the real `org.json` test dependency; keep parser, queue, personalization, lyrics, and cache logic free of Android APIs. Test pure helpers, not `MainViewModel`.
- minSdk 24 with Java 17 and no core-library desugaring: avoid `java.time` and APIs newer than 24 unless guarded.
- Offline and update downloads run in `viewModelScope`, not WorkManager; they stop with the process and bulk offline downloads are sequential. `UpdateDownloader` caps downloads at 80 MB and deletes its `.tmp` on failure. The Offline gear opens `OfflineManagerSheet`; it reads `offlineStorage` for sizes, `OfflineDownloads.active` for the in-flight rows, and Remove all cancels the bulk job first. Destructive removal stays in a dialog.
- The widget receiver may not bind a `MediaController`; transport goes through `PlaybackService` intents. The service owns the widget snapshot, and the launcher only replays what was last pushed.
- Backup restore must merge, never replace: missing rows are added, stats keep the larger counts, and a same-name playlist only gains missing songs, so restoring the same file twice adds nothing. Offline audio is not in the backup.
- Android Auto reads the library through `MediaLibraryService`: `MediaLibrary` builds the car tree from local Room tables plus the device library (offline-first), and playback requests travel over `PlaybackCommandBus.playRequests` so the app queue stays the single writer. Auto-download on like/save downloads streamed tracks only, never local files. AI-artist blocking matches by handle only (Zyn rows carry no channel id) and refreshes at most daily.
- Silence skipping is service-owned: `SilenceDetectorAudioProcessor` watches PCM and `PlaybackService` confirms then seeks (~15 s ahead, never on tracks ≤15 s). The switch travels as the `ACTION_SKIP_SILENCE` session command and must be re-pushed after a controller (re)connects. Explicit filtering is UI-boundary only (`ExplicitFilter`, explicit-only wins over hide); local tracks have no badge and count as clean when hidden, and are dropped only by explicit-only. The lyrics AI key lives in the app-private prefs file and is deliberately excluded from `BackupJson`.
- `baseline-prof.txt` and `proguard-rules.pro` are load-bearing; do not remove the `ui.**`/`data.remote.**` keep rules without re-measuring first-scroll jank.
- Counts use Android plurals (`playlist_song_count`, `collection_playlist_count`); keep ID and EN `<plurals>` in sync.
- Component names are intentionally generic. Keep the Zyn brand to product identity: app id, label, strings, launcher, user-agent, log tag, persisted keys. No project or brand prefixes in folders, files, functions, classes, or tests.
- Reuse before adding: extract at the second or third repetition, keep one source of truth, inline single-use wrappers, and delete the old copies. Never cut tests, error handling, accessibility, or "why" comments to reduce LOC.
- Changelog: keep the Keep a Changelog subsections (`Added`, `Changed`, `Fixed`) under the release version; no date or compare links. Release notes are generated from that section, so the heading must match `versionName` exactly.

## Docs and skills

`docs/` owns the detail: `USAGE` and `TROUBLESHOOTING` for users, `ARCHITECTURE`, `MOTION`, `PERFORMANCE`, `TESTING`, `RELEASE` for contributors; `docs/README.md` is the index. `SUPPORT.md` points users at the right channel. On-demand procedures live in `.agents/skills/`: `verify`, `motion`, `benchmark`, `release`, `personalization`, `docs`. Keep this file short and link instead of copying a procedure.

## Verification

Before claiming done:

1. `./gradlew testGithubDebugUnitTest`
2. `./gradlew lintGithubDebug`
3. For UI, playback, offline, or update changes: install `app-github-debug.apk` on the Redmi 4A (Android 10, ~1.9 GB RAM) and smoke-test cold start, tab switch, play/pause, next/previous, queue, lyrics, offline download, and update check.
4. Report the commands run, pass/fail, device result, and any path you could not verify. A green build is not a substitute for the device check.

If tests fail after three attempts, stop and report the failing test with full output. Do not bypass with flags, delete tests, or disable checks.

## Boundaries

- Never commit `keystore.properties`, `*.jks`, `*.keystore`, APKs/AABs, or build output. `.codebase-memory/` is a generated local index; keep it out of git and reindex with the codebase-memory MCP when stale.
- Never change `applicationId` (`me.yoganata.zyn`). Never rename persisted keys (`queue.json`, `zyn_prefs`, `zyn_home_cache`, `zyn_personal_cache`, `zyn_local.db`) without a migration.
- Do not add DI, repositories, or a navigation layer to look professional. Over-engineering is also a defect.
- Do not rewrite git history. Commits are imperative, explain why in the body, and carry no AI attribution trailers. Release tags `v*` must match `versionName`.
- Other project names appear only in `CREDITS.md`; do not add them to code, comments, README, or this file.
- When a change alters a convention, update this file in the same commit.

## When blocked

- Missing SDK/platform: report the exact missing component; do not edit `build.gradle.kts` to lower `compileSdk`.
- A Room schema change is needed: bump the version and add a migration; do not use destructive fallback on an existing install.
- A dependency needs network or a new library: ask before adding it; prefer the standard library.
- A destructive command, mass rename, or history rewrite is the only path: stop and ask.
