# Using Zyn

Zyn plays music from YouTube's public catalog without an account. This guide
covers the tasks you will use most; the README has the feature overview.

The screenshots and labels here use the English UI. Indonesian is the default
on Indonesian devices, and you can switch at any time in Settings.

## Install and first run

1. Download `zyn-music.apk` from
   [GitHub Releases](https://github.com/Yoganataa/zyn-music/releases/latest).
2. Open the file on the phone and allow the browser or file manager to install
   unknown apps. Android 7.0 or newer is required.
3. The first launch has three steps:
   - **Device check.** Zyn reads the hardware once and shows a radar with the
     mode, device class, cover quality, and recommendation seeds it picked.
     This step cannot be skipped.
   - **Genres.** Optional. Pick up to three tinted genres and a discovery level;
     the level row opens a short sheet.
   - **Artists.** Optional. Pick up to five. Suggestions follow the genres you
     picked and show profile photos, with initials when a photo is missing.
     Every genre contributes its full first page and the list keeps loading as
     you scroll. Type a name to add any other artist, or skip.

Both pickers can be reopened later from Settings.

## Play music

- **Home** shows YouTube's row and chart shortcut, local Quick Picks, mixes,
  recently played songs, and rows built on the device. **Explore** shows
  YouTube's mood and genre grid plus the regional chart, and searches the
  catalog. **Collection** holds favorites, playlists, saved albums, followed
  artists, offline songs, and history.
- Tapping a song starts its list from that song: the queue is replaced and the
  tapped track plays. Tapping the song that is already playing toggles
  play/pause. Use **Add to queue** when you want to keep the current queue.
- Typing in the Explore search field lists YouTube's suggestions under it; tap
  one to search for it, or press search to use the typed text. Explore opens
  with the keyboard ready and hides the bottom dock, so the field and results
  own the screen; system back returns home. **New releases**
  lists recently published albums and music videos, and **Charts** lists the
  video charts and top artists for the picked country, with every country and
  Global in the picker.
- Explore search has **Semua**, **Lagu**, **Video**, **Album**, **Artis**,
  **Playlist**, and **Pilihan** chips. Playlist cards open the full playlist,
  albums open their track list, and artist results open the full artist page —
  a full-width banner with the name and monthly audience, then top songs,
  albums, singles, similar artists, and About. **Settings → Tampilan →
  Tampilan halaman artis** swaps the banner for a compact circular avatar.
  Every result list keeps loading as you scroll, so long results are not cut
  off at the first page.
- **Putar** starts a playlist or collection in source order and turns shuffle
  off. When that list is already the active queue, the same button pauses or
  resumes it instead of restarting from the first song. **Acak** always builds
  a new shuffled queue with a random first song.
- The player has shuffle, repeat, a sleep timer, and a queue panel with
  **Play next**, **Add to queue**, reorder, and remove with undo. The panel has
  five sections: **History**, **Now playing**, **Next in queue**,
  **Continue playing**, and **Autoplay**. It opens at Now playing; scroll up to
  see the songs that already played. Each row's menu moves it up or down or
  removes it, and touching and holding a song in Next in queue or Continue
  playing lets you drag it to a new place.
- The player artwork fills the screen by default, with the cover fading into the
  page tint. **Settings → Tampilan → Tampilan player** switches to the rounded
  **Kartu** cover; both keep the same controls and tabs.
- The sleep timer opens a sheet with 1, 5, 10, 15, 25, 30, 45, and 60-minute
  presets, **−1 menit** and **+1 menit** steps while a timer runs, a custom
  minute field, **Akhir lagu ini**, and **Matikan**. The header shows the
  remaining minutes or the end-of-song mode.
- **Play next** and **Add to queue** both land in **Next in queue**. The rest of
  the source list stays under **Continue playing**, and radio songs sit under
  **Autoplay**.
- **Previous** returns to the song that actually played, even with shuffle on.
  Pressing **Next** after that replays the same song before moving on. Skipping
  does not rebuild the radio chain.
- The media notification offers previous, play/pause, next, favorite, and repeat.
  Expand it to see all five; they act on the same queue and state as the app.
- Every song row and the player and queue menus offer **Mulai radio**,
  **Buka artis**, **Buka album**, **Bagikan**, **Salin tautan**, and
  **Kredit lagu**. Mulai radio seeds the autoplay chain from that song and keeps
  filling it from YouTube Music; credits list the performers, writers,
  producers, and metadata source YouTube publishes for the track.
- Radio fills the queue with related songs. Starting a new song resets the
  radio chain from that song.

## Home screen widget

Long-press an empty spot on the home screen, choose **Widgets**, find **Zyn**,
and place the **Music player** 4 × 2 widget. It shows the current cover, title,
and artist with previous, play/pause, and next. The buttons drive the same
session as the notification, follow song changes while the app is in the
background, and open the app when nothing is loaded.

## Lyrics

Open the player and choose **Lyrics**. Zyn looks the song up on LRCLIB:

- synchronized lyrics highlight the active line and scroll themselves; tap a
  line to seek;
- plain lyrics appear when the song has no timing data;
- karaoke can be turned off in **Settings → Quick settings**;
- the lyrics-language button in the player header switches **Original /
  Translated / Romanized**. **Translated** and **Romanized** run through your
  AI provider: set the endpoint, model, API key, and target language in
  **Settings → Lyrics**. The key stays on this device and never enters a
  backup; if either fails, the original lyrics stay on screen.

Lyrics need a network connection. An offline download does not include lyrics.

## Device library

**Collection → Local** plays audio files that already live on the phone.
**Import files** remembers the files you pick, and **Scan device** (after you
grant media access) lists the music MediaStore reports on the device. Local
tracks play offline by file URI and are never downloaded again; removing an
import here does not delete the file from storage.

Playback settings also include **Skip silence** under
**Settings → Pemutaran**, which cuts confirmed quiet passages while a track
plays, and **Explicit content** there too: show everything, hide tracks
YouTube marks explicit, or show explicits only. **Block AI artists** hides
artists from the community blocklist (refreshed at most once a day).

Two more toggles live under **Settings → Device library**:
**Auto-download on like** downloads a song the moment you favorite it, and
**Auto-download saved albums** downloads an album when you bookmark it. Both
are off by default and never run for local files.

## Android Auto

Plug the phone into a car with Android Auto and Zyn appears as a media app.
The car browses Liked songs, History, Downloads, local device files, and your
local playlists, and can search the same library. Browsing works offline;
streamed tracks still need a connection, as in the app.

## Offline

- Open a song's menu and choose **Download**. Progress appears on the row.
- Downloaded songs live under **Collection → Offline**. The gear opens
  **Kelola unduhan**, which shows the song downloading now, how much space the
  downloads take, and each downloaded song's size. Select rows and tap
  **Hapus**, or use **Hapus semua unduhan**.
- A playlist has a **Download** action, including a YouTube playlist opened
  from Explore search. Zyn pulls every remaining search page before starting,
  so a playlist longer than 100 songs downloads in full. Bulk downloads run one
  at a time and stay inside the app process; keep Zyn open until they finish.
- Remove a download from the same row menu. Clearing app data in Android
  settings removes the whole folder.

Playback of downloaded songs does not need a network connection.

## Backup and restore

**Settings → Backup** saves the library to one JSON file picked with the system
file picker, and restores from a file the same way. A backup carries favorites,
playlists, history, listening stats, hidden recommendations, saved albums,
followed artists, and pinned shortcuts. It does not carry offline audio, so
download those again after a reinstall. The file is plain text: keep it
somewhere you trust.

Restore merges instead of replacing. Favorites, history, stats, saved albums,
artists, playlists, and pins on the device stay; a playlist with the same name
only gains the songs it is missing, and stats keep the larger counts. Restoring
the same file twice therefore adds nothing. The snackbar reports how many songs
and playlists were new.

## Favorites, playlists, history

- Tap the heart on a row to add a favorite. Favorites are under
  **Collection → Favorites**.
- Use the row menu to add a song to a local playlist. The destination sheet has
  one field: type to filter the playlists, or type a new name and pick **Buat
  playlist** to create it with the song inside. Playlists that already contain
  the song show a check and cannot be picked twice. Playlists are under
  **Collection → Playlists**.
- A local playlist opens on a full-width strip of its first four song covers,
  with the playlist name and stats below it; the strip scrolls away under the
  bar. Playlist rows keep the small collage cover.
- A playlist header opens search, rename, sort, share, edit order, and delete.
  Swipe a row left or use its menu to remove it, then tap **Urungkan** to put
  it back. In edit order, drag the handle on a row to move it; sort rewrites
  the saved order.
- Playlist headers show the song count and total duration; **Putar** pauses or
  resumes when that playlist is already playing.
- The playlists, favorites, albums, and artists lists have a sort icon in the
  header. Switch between **Recently added** and **Name (A–Z)**; the choice
  applies to that list until you leave it.
- Collection opens on a **Pinned** shelf and **Recently played**, followed by a
  stacked section deck: the Playlist card opens in front with a cover strip and
  the first names inside, and the other six sections keep a tinted header
  peeking below. Tap any header to open that section. Pin a playlist from its
  row or page menu, and a saved album or followed artist from its page header;
  the pin joins the top shelf while the item stays in its own section.
  Un-saving or deleting the item removes the pin.
- Every collection page opens on artwork that matches its contents: a
  full-width strip for two to four covers, a square tile for one cover, and the
  title alone when there is no cover. The hero scrolls away and the bar above
  it turns solid with the page title.
- A YouTube playlist opened from search has **Simpan**, which copies every song
  into a new local playlist, and a share button. Album and artist pages have a
  bookmark instead: saved albums are listed under **Collection → Album** and
  followed artists under **Collection → Artis**, and each saved page also has a
  pin button for the Collection shelf. The header search filters the songs
  already loaded on that page.
  Those rows reopen the page and stay usable offline as a list while the songs
  themselves still stream. Album and remote playlist headers take their tint
  from the cover; local playlists and the collection sections use the cover
  strip instead.
- Explore remembers your last eight search terms and lists them under the empty
  search field; tap one to repeat it, or clear one with its ×.
- **Collection → History** keeps the 50 most recent songs.

## Settings

Settings opens with **Quick settings**: Lite mode, animations, karaoke, and
dynamic color as tappable cards; tap anywhere on a card to toggle it. A fresh
install follows the device language. Lite mode lowers cover decode size,
shortens motion, and uses a solid karaoke highlight; animations can be turned
off independently.

- **Playback** sets the track transition and audio quality.
- **Display** sets the cover image quality and the Indonesian/English switch.
  Both rows show the active value and open a short bottom sheet.
- **Storage** shows the image cache and clears it.
- **Personalization** sets local personalization and the discovery level, picks
  favorite artists and genres, lists hidden artists in a sheet, and clears
  listening stats plus hidden songs/artists. Favorites and playlists stay. The
  artist picker's search field searches YouTube Music, so an artist outside the
  genre suggestions can still be found and added.
- **About** checks GitHub for updates and shows the music source, audio buffer,
  and device class. The maintainer, repository, donation, credits, and license
  pages open from **Links**. Donations go to
  [payment.yoganata.me](https://payment.yoganata.me). Only the `github` build
  includes the updater.

## Updates

The GitHub build checks for a new release at most once per day. When a newer
version exists, a pill beside the header title shows the version, then the
download percentage, then **Install**; tapping it opens a sheet with the release
notes and the download action. Zyn never downloads on its own.

**Later** closes the sheet and keeps the pill. **Ignore this version** hides that
version until a newer one appears. Dismissing the sheet during a download does
not stop it: the pill keeps reporting progress, and **Cancel** is the explicit
stop. A manual check is always available in Settings. Before opening the
installer, Zyn verifies the download's SHA-256, package name, version code, and
signing certificate.

The F-Droid build has no updater and does not request install permission.

## Personalization

"For you" is built on the device from recent explicit plays, all-time top plays,
and favorites, mixed so one category cannot crowd out the others. Local Quick
Picks use the last 30 days of plays. Genres and artists picked during setup seed a
fresh install and keep their own Home rows later. Radio autoplay can rank
candidates but never becomes a seed. "Not interested" and "Don't recommend this
artist" apply immediately and can be undone.

See [Architecture](ARCHITECTURE.md#data-and-remote) for the exact seed mix and
cache lifetimes.

## Listening recap

**Settings → Listening recap** totals the plays stored on the device: all-time
listening time, plays, songs heard, and the ten most played songs and artists.
The numbers come from local stats, so they work offline. The header takes its
color from the top song's cover. **Clear personalization** in Settings removes
them together with hidden songs and artists; favorites and playlists stay.

## When something goes wrong

See [Troubleshooting](TROUBLESHOOTING.md) for install, playback, lyrics,
download, and update problems.
