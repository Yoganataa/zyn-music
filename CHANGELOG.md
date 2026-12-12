# Changelog

All notable changes to Zyn are recorded in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- **Android Auto**: the playback service is now a media library, so the car
  can browse Liked songs, History, Downloads, on-device files, and local
  playlists, and search the same library. Browsing is offline-first.
- **Auto-download** (Settings → Device library): downloading a liked song the
  moment you favorite it, and downloading an album when you bookmark it. Both
  off by default; local files are never downloaded.
- **Block AI artists** (Settings → Pemutaran): hides artists from the
  community AI-artist blocklist, refreshed at most once a day and matched by
  handle.
- **Lyrics romanization**: the player header gained a lyrics-language button
  with Original / Translated / Romanized. Romanization runs through the same
  AI provider as translation and keeps the karaoke timings.
- **Skip silence** (Settings → Pemutaran) cuts confirmed quiet passages while a
  track plays, using a small PCM detector in the service plus ExoPlayer's own
  silence skipping.
- **Explicit content** filter (Settings → Pemutaran): show everything, hide
  tracks YouTube marks explicit, or show explicits only. The mark comes from
  YouTube's `MUSIC_EXPLICIT_BADGE` on each row; stored rows keep working.
- **Lyrics translation** through your own OpenAI-compatible provider: set the
  base URL, model, API key, and target language in Settings → Lyrics, then tap
  **Translate** under the lyrics. The key stays on the device and is excluded
  from backups; failures keep the original lyrics on screen.
- **Device library** (Collection → Local): import audio files through the
  system picker and scan the device's MediaStore. Local tracks play by content
  URI with no network and never enter YouTube history or stats.
- Every song row and the player and queue menus offer **Mulai radio**,
  **Buka artis**, **Buka album**, **Bagikan**, **Salin tautan**, and
  **Kredit lagu**.
- **Mulai radio** seeds the autoplay chain from the chosen song and keeps
  filling it from YouTube Music while the queue plays.
- **Kredit lagu** shows the performers, writers, producers, and metadata source
  that YouTube Music publishes for a track. Rows captured from search carry
  YouTube's credits id; songs restored from storage resolve it with one search.
- Collection has Album and Artist sections. The bookmark on an album or artist
  page saves it on the device, and each saved row reopens its YouTube Music
  page.
- An artist result opens the full artist page: every top song, albums, singles,
  similar artists, monthly listeners, and the About text. Opening an album or a
  related artist from that page keeps the artist page on a small back stack.
- Local playlists open with Search, Rename, Sort, Share, Edit order, and Delete
  actions. Rows swipe left or use the row menu to remove with Undo, edit order
  drags a handle and saves the new order, and sort rewrites the saved order.
- The add-to-playlist sheet has one field that filters the destination list and
  names a new playlist from the same text.
- Explore remembers the last eight search terms and shows them under the empty
  search field, with a clear action for each.
- Explore suggests YouTube search terms while you type, with a **Cari …** row
  for the typed text itself; picking a suggestion runs that search.
- The empty Explore page has **New releases**, with every album and music video
  YouTube published recently, and **Charts**, with the video charts and top
  artists of the chosen country. The country picker lists every region YouTube
  offers plus Global, and the labels follow the app language.
- Local playlists use a collage cover built from up to four song covers, both in
  the playlist list and on the playlist page.
- **Collection → Offline** has a Manage downloads sheet: the songs downloading
  now with their progress, every downloaded song with its size, the storage the
  downloads use, removal for a picked batch, and Remove all downloads. A
  half-written file left by a process death is cleared on the next start.
- A YouTube playlist, album, or artist page has a Share button and Save, which
  copies every continuation page into a new local playlist.
- The queue reorders by touching and holding a song in Next in queue or Continue
  playing; each row keeps one menu for move up, move down, and remove.
- Explore search has Semua, Lagu, Video, Album, Artis, Playlist, and Pilihan
  chips. Every chip follows YouTube's continuation token, album results open by
  browse id, and artist results run a song search for the artist's name. The
  new search page APIs live in `InnerTubeClient`, and the page models are
  parsed by `InnerTubeParser.parseCollectionsFromJsonTree`.
- The sleep timer is a sheet with 1/5/10/15/25/30/45/60-minute presets, an
  end-of-song option, and a clear off action. The player header shows the
  remaining time or the end-of-song mode.
- The player shows a check instead of the plus when the current song is in a
  local playlist, and the add-to-playlist sheet marks playlists that already
  contain it.
- A playlist header has Play and Shuffle actions, and playlist rows show a
  chevron with delete moved to the row menu.
- Playlist headers show the song count and total duration, and a YouTube
  playlist opened from search has a Download action that fetches every
  remaining page before queueing the songs.
- A 4 × 2 home screen widget shows the cover, title, and artist with previous,
  play/pause, and next. It follows the session while the app is in the
  background, keeps the last song in preferences so it paints before the
  service connects, and opens the app when nothing is playing.
- **Settings → Listening recap** shows all-time listening time, plays, songs
  heard, and the ten most played songs and artists, built only from the
  `song_stats` table on the device.
- **Pin to Library**: a playlist, saved album, or followed artist can be pinned
  from its row menu or page header, and Collection opens with a Pinned shelf
  above Recently played. The item stays in its own section; un-saving or
  deleting it removes the pin. Backup and restore carry pins too.
- **Settings → Backup** saves favorites, playlists, history, listening stats,
  hidden recommendations, saved albums, followed artists, and pins to one JSON
  file,
  and restores it through the system file picker. Restore merges, so the library
  already on the device is kept and restoring the same file twice adds nothing.
  Offline audio stays out of the file.
- Collection lists for playlists, favorites, saved albums, and followed artists
  have a sort menu with **Recently added** and **Name (A–Z)**.

### Changed

- The player opens with full-bleed artwork: the cover runs to the top edge
  under the header, the header rides on a scrim, and the bottom of the cover
  fades into the page tint instead of ending at a card edge. **Settings →
  Tampilan → Tampilan player** switches back to the rounded **Kartu** cover;
  both layouts share the same header, seek bar, controls, and tabs. Full-bleed
  decodes the screen-width artwork (capped at 1080 px, 720 px in lite mode).
- Artist pages open on YouTube's 12:5 artist banner: the photo runs the full
  width under the floating bar, the name and monthly audience sit on its faded
  lower edge, and the bar turns solid as the banner scrolls away. The banner
  requests its real wide size from the thumbnail URL instead of a square crop.
  **Settings → Tampilan → Tampilan halaman artis** switches to the compact
  circular avatar, which starts the top songs higher.
- Album, playlist, and local playlist headers now take a full-width wash from
  the cover's colors and fade it into the page instead of sitting on a flat
  bar; the recap header uses the top song's cover. The wash reuses the player's
  32 px color extractor, so it adds only a tiny bitmap instead of a second
  full-size image.
- Collection pages now open on artwork that matches their contents: two to
  four covers keep the full-bleed 4:1 strip, one cover becomes a square tile
  over its own colour wash instead of a 4:1 crop, and a page without covers
  starts on its title with a single empty note. The floating bar names the
  page (or the playlist) and keeps that title hidden until the hero title
  scrolls behind it, so child pages no longer say "Collection" above their own
  name. Empty sections also drop the disabled Play and Shuffle row.
- Collection's hub is now content-first: a Pinned shelf and a Recently played
  shelf of up to five songs lead into one stacked section deck. The Playlist
  card opens in front with a cover strip and the first names inside; the other
  six sections keep a tinted header peeking below and open their page in one
  tap.
- Status messages now draw above full-screen overlays, so a saved backup, a
  restored library, and a download result stay visible while Settings is open.
- Explore is now a full-screen search page: the brand header, page title, and
  both dock rows are gone, the field takes focus with the keyboard up as the
  tab opens, and system back returns home. Collection keeps its title and
  subtitle in the top bar next to Settings instead of a separate block below.
- The sleep timer adds −1 and +1-minute steps while running and a custom minute
  field, next to the existing presets and end-of-song mode.
- Room is version 6: playlist songs carry a saved position, so the order
  survives sorting, dragging, and adding songs; the album and artist tables keep
  the library on the device; and `library_pins` keeps pinned shortcuts.
- Artist results no longer fall back to a song search for the name; the
  artist's browse page supplies the top songs and every shelf.
- Tapping a song starts its list from that song and replaces the queue; tapping
  the song that is already playing toggles play/pause. Add to queue and Play
  next remain the actions that keep the current queue.
- Play starts a playlist or collection in source order and turns shuffle off.
  When that list is already playing, Play now pauses or resumes it and the
  button shows Pause or Resume instead of restarting from the first song.
  Shuffle still builds a new shuffled queue with a random first song.
- The artist picker also adds the lead artists from each genre's song search,
  because YouTube's artist filter often ends after one page. Thin genres such
  as Indonesian Pop now show more of their artists; rows without a profile
  image use the existing monogram.
- The player cover loads YouTube's 544 px artwork instead of upscaling the
  list thumbnail.

### Fixed

- Video covers no longer stay at YouTube's 480 px `hqdefault` file. Those
  URLs carry no size parameter, so the player and the collection strip kept
  upscaling the same small still. Covers now pick the mq/hq/sd/maxres file
  that fits the drawn size, retry a missing rendition with the next smaller
  one, and decode in a 2:1 box so a centre crop keeps its pixels. Collection
  strips also ask for a square source; YouTube answers a 4:1 box with 180 px.
- Album covers fetch the source at the size they are drawn. Stored song
  thumbnails were 120 px and album cards pinned 226 px, so a larger decode
  box never produced a sharper image and Low/Medium/High looked identical.
  The chosen quality now applies even in Lite mode; lists still decode at
  their display size.
- The auto-download switches and **Block AI artists** now follow a tap
  immediately. They read plain preference getters, so the switch kept its old
  state, a second tap repeated the same value, and the blocklist only applied
  after Settings was reopened.
- Lyrics keep the whole panel: the language menu moved to the player header,
  so no control covers the words at 320 dp or font scale 1.3, and both edges
  fade the lines into the page instead of slicing a glyph at the panel border.
  The active line also scrolls to the exact center.
- Album and artist pages no longer carry a second **Save** that copied their
  songs into a local playlist named after the collection, which reported
  "already in your collection" and left a stray playlist. The header bookmark
  saves the album or follows the artist; Save now appears only on community
  playlists, where there is no library row to bookmark.
- An album opened from a song fills the artist on rows whose own metadata omits
  it, so the track list no longer reads "Unknown Artist" on a single.
- Album pages reuse the album cover for track rows, so the list, a saved copy,
  and the player show artwork instead of a blank square.
- Playlist search uses the community-playlist filter, so results match the
  query instead of returning unrelated editorial mixes.
- Remote playlist pages show each song's duration from the list's fixed
  column, and a failed next page keeps the songs that already loaded.
- Artist suggestions no longer drop the rest of a genre's first page or stop at
  100 results. Every selected genre contributes its full first page, and
  scrolling keeps loading until YouTube Music has no more matches, so artists
  that were missing from setup now appear.
- The artist picker's search field now searches YouTube Music live, so an artist
  outside the genre suggestions (for example NCT) can be found instead of only
  filtering the loaded list. The sheet also keeps its actions above the
  keyboard while typing.

## [0.1.2]

### Added

- The media notification has previous, play/pause, next, favorite, and repeat
  buttons. The heart and repeat icons follow the app state, the labels follow
  the app language, and expanding the notification shows all five.
- The queue panel has five sections (History, Now playing, Next in queue,
  Continue playing, Autoplay) and opens at the Now playing header, so the songs
  that already played sit above it. Play next and Add to queue both land in
  Next in queue, and Continue playing shows the queue source.

### Changed

- Shuffle now reorders the queue once instead of drawing a random index on
  every Next, so the queue panel shows the order that will actually play and
  unshuffle restores the source order.
- Settings option rows share the width when every label fits, subtitles are
  shorter in both languages, and section spacing is tighter, so the cards no
  longer leave a dead area beside the pills.
- Settings follows the new grouped layout: quick-toggle cards lead, Playback and
  Display show the active value with a chevron and open a compact bottom sheet,
  Personalization ends with a centred clear action, About is an identity card
  with one update button and three fact columns, and the links have their own
  lighter list.
- First-run setup follows the new design: the device check opens with a radar
  graphic and metered preset cards, genres are tinted pills with a selection
  dot count, discovery is a row that opens a short sheet, and artists get five
  photo slots plus a grouped list that falls back to initials.
- Setup reflows below 340 dp or above 1.15 font scale: the device metrics become
  full-width rows, the radar shrinks, and the discovery options wrap instead of
  clipping a label.
- At 320 dp with the largest font the quick cards become full-width rows, the
  choice value moves under its subtitle, and the about facts stack, so no label
  is squeezed or clipped.
- The release APK drops from 3.3 MB to about 2.9 MB: only the Indonesian and
  English resources are packaged, since those are the only languages the app
  offers.
- Lists and actions open in bottom sheets instead of dialogs: update, transition,
  quality, cover, language, hidden artists, and add to playlist. Destructive
  confirmations and the create-playlist text input stay dialogs.
- Setup shows artist photos instead of initials when the suggestion has one, and
  discovery is a compact row that opens a short sheet, matching Settings.
- An available update is a compact pill beside the header wordmark on every
  tab; it shows the version, the download percentage, or the install action and
  opens the release-notes sheet. Dismissing the sheet keeps a running download
  alive, "Later" keeps the pill, and "Ignore this version" hides it until a
  newer one appears.

### Fixed

- Next and Previous follow the songs that actually played instead of a random
  queue neighbour or `currentIndex - 1`; with shuffle on, Previous returns to
  the real previous song and Next replays it.
- Skipping no longer trims or rebuilds the radio queue, so Next after Previous
  plays the same song again and the queue keeps its length.
- Font and display size changes made in system Settings while Zyn is in the
  background now apply on return; the UI no longer keeps the old scale until
  the process restarts.
- Update notes render as headings and bullets instead of raw Markdown from
  `version.json`.
- A failed update check no longer counts as checked, so the next launch retries
  instead of waiting a day.
- Song titles on cards and rows wrap to two lines instead of cutting the name,
  and the quick access gradient fills the whole card at every scale.
- Settings rows stay readable at 320 dp with the largest font: the cache and row
  actions move below the copy instead of squeezing the title, and the about
  values align to their first line.
- Settings switches, row actions, and link icons keep the same 16 dp edge as
  the leading icons instead of sitting 8–12 dp from the card edge.

## [0.1.1]

### Added

- Local Quick Picks built from the last 30 days of plays, plus genre mixes and
  artist rows from the setup choices, so Home is not empty on a fresh install.
- Paged artist suggestions: scrolling to the end loads another YouTube artist
  search page in both setup and Settings.
- Explore now uses YouTube's mood/genre grid and the regional chart playlist.

### Changed

- Home seeds follow recent plays, top plays, and favorites, matching stable
  players. Genres and artists are cold-start signals and dedicated rows.
- The YouTube Home list is labeled "Dari YouTube Music" instead of claiming to
  be personalized, and the chart shortcut uses YouTube's chart data.
- The release asset is `zyn-music.apk` (still one universal APK).

### Fixed

- Artist picks no longer lose their seed slot to a play and a genre on the Low
  tier, and changing genres or artists clears the old personal rows immediately.
- Personalization refreshes wait for playback to pause instead of competing with
  audio on low-RAM devices.
- Settings options, collection action rows, onboarding discovery pills, and the
  genre picker fit a 320 dp screen at the largest font scale: rows wrap, the
  picker uses one column, and labels are no longer clipped.
- The player cover stays square and fully visible because it measures the panel
  instead of a fixed height reserve; long titles use two lines, and related
  durations keep their spacing from the title.
- The mini player drops its favorite action below 300 dp so the title and
  transport still fit.

## [0.1.0]

First public release.

### Added

- Anonymous InnerTube playback: WEB_REMIX for browsing and search, VISIONOS for
  stream resolution, and LRCLIB for lyrics. No login, ads, or analytics.
- Three tabs: Home with moods, quick access, mixes, history, and personal rows;
  Explore with search and a radio feed; Collection with playlists, favorites,
  offline songs, and history.
- Full player with artwork, a wave seek bar, Up Next, lyrics, related songs,
  shuffle, repeat, and a sleep timer.
- Gapless playback as the default transition, plus a 6-second crossfade with a
  second player, a 1.5-second fade, and a direct switch.
- A queue that survives process death, with play next, add to queue, undo, and a
  radio chain that fills up to 60 songs and resets on a new song.
- Synchronized lyrics with a karaoke highlight, auto-scroll, and seek on tap.
- Three-step first-run setup: a device check that cannot be skipped, optional
  genres with a discovery level, and optional favorite artists.
- Device-aware budgets: four RAM tiers set lite mode, cover decode, image cache,
  radio seed count, and navigation shadow; Android's low-RAM flag forces the Low
  tier, and a manual Lite toggle still wins.
- Thirteen optional genres with a three-pick limit. Each genre resolves to a
  localized YouTube search hit, and the catalog never hardcodes artists or songs.
- A floating bottom navigation pill and a mini player that floats above it.
- Local personalization seeded only by explicit plays, selected genres,
  onboarding artists, and favorites; radio plays can rank candidates but never
  seed "For you". "Not interested" and "Don't recommend this artist" are
  undoable.
- On-device play stats with separate explicit and radio counters, plus home and
  personal caches that never replace a good feed with an empty response.
- Offline downloads with progress, favorites, a 50-song history, and local
  playlists.
- Locale-aware catalog requests: the app language drives `hl`, the device region
  drives `gl`, with a supported-region fallback.
- Indonesian default and full English parity, including plurals and
  device-locale selection on first launch.
- Automatic lite mode for low-RAM devices: smaller cover decodes, shorter motion,
  and a solid karaoke highlight.
- Motion tokens and transitions for tabs, the player, mini player, track changes,
  settings, onboarding, collection sections, search results, and active rows,
  with an Animations toggle and a 0.1.0 release benchmark in
  `docs/PERFORMANCE.md`.
- Fixed dark theme with a lavender accent, cover gradients without Palette or
  blur, and an optional wallpaper accent on Android 12+.
- A GitHub updater that checks `version.json` at most once per day, shows a badge
  and snackbar, never downloads automatically, and verifies SHA-256, package
  name, `versionCode`, and signing certificate before installing.
- `github` and `fdroid` flavors; only the GitHub build includes the updater and
  install permission.
- R8, resource shrinking, and a baseline profile for the release build.
- Room schema v3 with non-destructive migrations from v1 and v2.
- Documentation: README with previews, usage and troubleshooting guides,
  architecture, motion, performance, testing, release, privacy, security,
  credits, contributing, and support, plus agent procedures in `.agents/skills/`.
- Security defaults: backups disabled, cleartext HTTP rejected, and the update
  installer verifies the downloaded APK before opening the system prompt.
