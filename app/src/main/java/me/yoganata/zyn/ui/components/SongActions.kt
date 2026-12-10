package me.yoganata.zyn.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.staticCompositionLocalOf
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Song

/**
 * Song actions that need the app shell: radio playback, sharing, artist and
 * album navigation, and the credits sheet. Providing them once lets every
 * [SongRow] and the player menu offer the same set without threading five
 * callbacks through each list.
 */
data class SongActions(
    val startRadio: (Song) -> Unit,
    val share: (Song) -> Unit,
    val copyLink: (Song) -> Unit,
    val goToArtist: (Song) -> Unit,
    val goToAlbum: (Song) -> Unit,
    val credits: (Song) -> Unit
)

/** Null in previews and tests, where the shell actions are not available. */
val LocalSongActions = staticCompositionLocalOf<SongActions?> { null }

/** The public YouTube Music link for [song]. */
fun songLink(song: Song): String =
    "https://music.youtube.com/watch?v=${song.videoId}"

/** Opens the system share sheet with the song's title, artist, and link. */
fun shareSong(context: Context, song: Song) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "${song.title}\n${song.artist}\n${songLink(song)}")
    }
    context.startActivity(Intent.createChooser(send, null))
}

/** Copies the song link to the clipboard and confirms with a toast. */
fun copySongLink(context: Context, song: Song) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(song.title, songLink(song)))
    Toast.makeText(context, R.string.song_link_copied, Toast.LENGTH_SHORT).show()
}
