# Troubleshooting

Start with the version shown in **Settings → About** and the build you installed
(GitHub or F-Droid). The GitHub build has an updater; the F-Droid build does
not. Most playback problems come from the network, battery optimization, or a
build installed with a different signing key.

## The APK will not install

**Cause:** Android is older than 7.0, the browser lacks the "install unknown
apps" permission, the file is incomplete, or another Zyn build with a different
signing key is installed.

**Fix:** Allow installs from the browser or file manager, download the APK again,
and check free storage. Debug and release builds use different keys, so uninstall
the old build before installing the other one. Uninstalling removes local data.

## Playback stops when the screen is off

**Cause:** Zyn runs playback in a foreground service, but aggressive battery
savers (common on MIUI and other Android 10 ROMs) can still stop it.

**Fix:** Set Zyn to **No restrictions** in the system battery settings, allow
notifications on Android 13 and newer, and keep Zyn in the recent-apps list.
Then start playback again.

## There is no sound

**Cause:** Media volume is down, the phone is connected to another output, or
another app took audio focus.

**Fix:** Raise media volume, check Bluetooth and headphones, and press play again
after a call or another player. Zyn pauses when it loses audio focus.

## Lyrics are missing

**Cause:** LRCLIB has no match for that title and artist, the lyrics have no
timing data, or the phone is offline.

**Fix:** Try the original title or a different version of the song. Plain lyrics
are expected when the timing note appears. Lyrics are not stored with offline
downloads, so they need a network connection.

## An offline download fails

**Cause:** The stream could not be resolved, storage is full, or the app process
was stopped during the download.

**Fix:** Check the connection and free storage, then download again. Bulk
downloads run one at a time inside the app process; keep Zyn open until they
finish. A partial `.tmp` file is deleted when a download fails, so it does not
leave a broken song behind.

## The update check fails or says "up to date"

**Cause:** The build is from F-Droid, no release exists yet, the download was
corrupted, or the installed app was signed with a different key.

**Fix:** Use the GitHub build for updates. A missing release is treated as up to
date. If the installer rejects an update, uninstall the other-signed build and
install the release APK; local data will be removed. Zyn verifies SHA-256,
package name, version code, and the signing certificate before installing.

## Home is empty or "For you" has no songs

**Cause:** There is no network, the YouTube home response had no songs, or the
device has no personal signals yet.

**Fix:** Check the connection and reopen Home. Zyn falls back to local quick
picks when the remote feed is empty, and Quick Picks shows the songs you played
in the last 30 days. "For you" fills after you play songs or add favorites;
picked genres and artists add their own rows. Clearing personalization data resets
those signals; favorites and playlists stay.

## The app is in the wrong language

**Cause:** A fresh install follows the device language: Indonesian devices start
in Indonesian, every other locale starts in English.

**Fix:** Open **Settings → Appearance & language → Language** and choose
Indonesian or English. Playback continues while the screen recreates.

## Zyn uses too much memory or battery

**Cause:** Full-size covers, full motion, a long queue, or bulk downloads cost
more on a 2–3 GB phone.

**Fix:** Turn on **Lite mode**, lower **Cover quality**, turn off **Animations**,
and use Gapless instead of Crossfade. Close bulk downloads when they finish.
Lite mode is already the default on low-RAM devices.

## Search returns nothing

**Cause:** The catalog follows the app language and the device region, and some
tracks are restricted in a region or need an account.

**Fix:** Try the original title or the artist name, and check the app language in
Settings. Zyn does not support signing in, so account-restricted tracks may not
play.

## Nothing here matches

Open a bug report with the version, device, Android version, and reproduction
steps. See [Support](../SUPPORT.md) for the right channel.
