package me.yoganata.zyn.ui

import androidx.compose.runtime.Immutable
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppDatabase
import me.yoganata.zyn.data.local.LibraryPins
import me.yoganata.zyn.data.local.PlaylistDao
import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.toPlaylistSongEntity
import me.yoganata.zyn.data.model.Song

/**
 * A song removed from a local playlist, kept so the snackbar can put it back
 * at the same place.
 */
@Immutable
data class PlaylistRemoval(
    val playlistId: Long,
    val song: Song,
    val position: Int
)

/**
 * Local playlist CRUD and the one-step undo for a removed song. Kept outside
 * [MainViewModel] so the ViewModel stays under the source-file budget.
 */
class LocalPlaylists(
    private val database: AppDatabase,
    private val dao: PlaylistDao,
    private val scope: CoroutineScope,
    private val onStatus: (UiMessage) -> Unit
) {
    private val _removal = MutableStateFlow<PlaylistRemoval?>(null)
    val removal: StateFlow<PlaylistRemoval?> = _removal.asStateFlow()

    /** Creates a new playlist and optionally inserts [initialSong] first. */
    fun create(name: String, initialSong: Song? = null) {
        if (name.isBlank()) return
        scope.launch {
            val id = dao.createPlaylist(PlaylistEntity(name = name.trim()))
            initialSong?.let { song ->
                dao.addSongToPlaylist(song.toPlaylistSongEntity(id, position = 0))
            }
            onStatus(UiMessage(R.string.playlist_created, listOf(name.trim())))
        }
    }

    /** Appends [song] to the playlist's saved order. */
    fun add(playlistId: Long, song: Song) {
        scope.launch {
            val position = dao.nextPosition(playlistId)
            dao.addSongToPlaylist(song.toPlaylistSongEntity(playlistId, position))
            onStatus(UiMessage(R.string.playlist_song_added))
        }
    }

    /**
     * Copies [songs] into a new playlist in one transaction. Used by the remote
     * page's Save action.
     */
    suspend fun saveCollection(name: String, songs: List<Song>) {
        if (songs.isEmpty()) return
        val id = dao.createPlaylist(PlaylistEntity(name = name.trim()))
        database.withTransaction {
            songs.forEachIndexed { index, song ->
                dao.addSongToPlaylist(song.toPlaylistSongEntity(id, position = index))
            }
        }
        onStatus(UiMessage(R.string.playlist_saved_to_library, listOf(name.trim())))
    }

    fun rename(playlistId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            dao.renamePlaylist(playlistId, trimmed)
            onStatus(UiMessage(R.string.playlist_renamed, listOf(trimmed)))
        }
    }

    /**
     * Persists a new saved order. One transaction keeps the positions
     * consistent if the process stops mid-write.
     */
    fun reorder(playlistId: Long, videoIds: List<String>) {
        scope.launch {
            database.withTransaction {
                videoIds.forEachIndexed { index, videoId ->
                    dao.updatePosition(playlistId, videoId, index)
                }
            }
        }
    }

    /** Removes [song] and remembers its place for the snackbar Undo. */
    fun removeSong(playlistId: Long, song: Song, position: Int) {
        scope.launch {
            dao.removeSongFromPlaylist(playlistId, song.videoId)
            _removal.value = PlaylistRemoval(playlistId, song, position)
        }
    }

    /** Puts the last removed song back into its playlist. */
    fun undoRemoval() {
        val removal = _removal.value ?: return
        _removal.value = null
        scope.launch {
            dao.addSongToPlaylist(
                removal.song.toPlaylistSongEntity(removal.playlistId, removal.position)
            )
        }
    }

    /** Clears the pending removal once the snackbar has gone. */
    fun clearRemoval() {
        _removal.value = null
    }

    /** Deletes the playlist, every membership row, and its pinned shortcut. */
    fun delete(playlistId: Long) {
        scope.launch {
            database.withTransaction {
                dao.deletePlaylistSongs(playlistId)
                dao.deletePlaylist(playlistId)
                database.libraryDao().unpin(LibraryPins.playlistKey(playlistId))
            }
        }
    }
}
