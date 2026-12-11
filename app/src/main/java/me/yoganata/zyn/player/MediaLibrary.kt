package me.yoganata.zyn.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yoganata.zyn.MusicApplication
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.orderedSongs
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.util.Formatters

/**
 * Read-only media library for Android Auto and other media browsers.
 *
 * Every group and item is built from the local Room tables and the device
 * library, so browsing works offline and never touches the network. Playing
 * a group or a song is handed to the app queue through [PlaybackCommandBus];
 * when no UI is collecting, the service falls back to playing the one item
 * through the session player itself.
 */
internal class MediaLibrary(context: Context) {

    private val app = context.applicationContext as MusicApplication

    /** Root item Auto shows first. */
    val rootItem: MediaItem
        get() = MediaItem.Builder()
            .setMediaId(MediaLibraryIds.ROOT)
            .setUri(Uri.EMPTY)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Zyn")
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()

    /** Children of [parentId]; empty for unknown or playable ids. */
    suspend fun children(parentId: String, page: Int, pageSize: Int): List<MediaItem> {
        if (page < 0 || pageSize <= 0) return emptyList()
        val songs = songsForParent(parentId) ?: return groupItems(parentId, page, pageSize)
        val filtered = applyExplicitFilter(songs)
        return browsePage(filtered, page, pageSize).items.map(::playableItem)
    }

    /** One browsable entry or one playable song by media id. */
    suspend fun item(mediaId: String): MediaItem? {
        MediaLibraryIds.songVideoIdOf(mediaId)?.let { videoId ->
            return findSong(videoId)?.let { playableItem(it) }
        }
        val group = groups().firstOrNull { it.mediaId == mediaId } ?: return null
        return folderItem(group)
    }

    /** Songs matching a voice/typed search across every local group. */
    suspend fun search(query: String, page: Int, pageSize: Int): List<MediaItem> {
        if (query.isBlank() || page < 0 || pageSize <= 0) return emptyList()
        val needle = query.trim().lowercase()
        val all = linkedMapOf<String, Song>()
        listOf(
            snapshot().favorites,
            snapshot().history,
            snapshot().downloads,
            snapshot().local
        ).forEach { songs ->
            songs.forEach { song -> all.putIfAbsent(song.videoId, song) }
        }
        val matches = all.values.filter { song ->
            song.title.lowercase().contains(needle) ||
                song.artist.lowercase().contains(needle)
        }
        return browsePage(applyExplicitFilter(matches), page, pageSize)
            .items.map(::playableItem)
    }

    /** Resolves one browsed item to the queue the UI should play. */
    suspend fun resolveForPlayback(mediaId: String): PlaybackCommandBus.PlayRequest? {
        val songs = songsForParent(mediaId)
        if (songs != null) {
            return PlaybackCommandBus.PlayRequest(
                songs = applyExplicitFilter(songs),
                startIndex = 0,
                sourceLabel = groupTitle(mediaId)
            )
        }
        val videoId = MediaLibraryIds.songVideoIdOf(mediaId) ?: return null
        val song = findSong(videoId) ?: return null
        if (applyExplicitFilter(listOf(song)).isEmpty()) return null
        val parent = parentOf(song.videoId) ?: return null
        val queue = applyExplicitFilter(parent.songs)
        val startIndex = queue.indexOfFirst { it.videoId == song.videoId }
        if (startIndex < 0) return null
        return PlaybackCommandBus.PlayRequest(
            songs = queue,
            startIndex = startIndex,
            sourceLabel = parent.title
        )
    }

    private data class ParentSongs(val title: String?, val songs: List<Song>)

    private suspend fun parentOf(videoId: String): ParentSongs? {
        val data = snapshot()
        val groups = listOf(
            MediaLibraryIds.FAVORITES to data.favorites,
            MediaLibraryIds.HISTORY to data.history,
            MediaLibraryIds.DOWNLOADS to data.downloads,
            MediaLibraryIds.LOCAL to data.local
        )
        for ((mediaId, songs) in groups) {
            if (songs.any { it.videoId == videoId }) {
                return ParentSongs(groupTitle(mediaId), songs)
            }
        }
        data.playlists.forEach { playlist ->
            val songs = playlist.orderedSongs().map { it.toSong() }
            if (songs.any { it.videoId == videoId }) {
                return ParentSongs(
                    playlist.playlist.name,
                    songs
                )
            }
        }
        return null
    }

    private suspend fun findSong(videoId: String): Song? {
        val data = snapshot()
        return data.favorites.firstOrNull { it.videoId == videoId }
            ?: data.history.firstOrNull { it.videoId == videoId }
            ?: data.downloads.firstOrNull { it.videoId == videoId }
            ?: data.local.firstOrNull { it.videoId == videoId }
            ?: data.playlists.firstNotNullOfOrNull { playlist ->
                playlist.orderedSongs().firstOrNull { it.videoId == videoId }?.toSong()
            }
    }

    private suspend fun songsForParent(mediaId: String): List<Song>? {
        val data = snapshot()
        return groupSongs(
            mediaId = mediaId,
            favorites = data.favorites,
            history = data.history,
            downloads = data.downloads,
            local = data.local,
            playlists = data.playlists
        )
    }

    private fun groupTitle(mediaId: String): String? = when (mediaId) {
        MediaLibraryIds.FAVORITES -> app.getString(me.yoganata.zyn.R.string.auto_favorites)
        MediaLibraryIds.HISTORY -> app.getString(me.yoganata.zyn.R.string.auto_history)
        MediaLibraryIds.DOWNLOADS -> app.getString(me.yoganata.zyn.R.string.auto_downloads)
        MediaLibraryIds.LOCAL -> app.getString(me.yoganata.zyn.R.string.auto_local)
        else -> null
    }

    private suspend fun groupItems(
        parentId: String,
        page: Int,
        pageSize: Int
    ): List<MediaItem> {
        if (parentId != MediaLibraryIds.ROOT) return emptyList()
        val data = snapshot()
        val groups = rootGroups(
            favoriteCount = data.favorites.size,
            historyCount = data.history.size,
            downloadCount = data.downloads.size,
            localCount = data.local.size,
            playlists = data.playlists
        )
        val nonEmpty = groups.filter { group ->
            songsForParentCount(group.mediaId, data) > 0
        }
        return browsePage(nonEmpty, page, pageSize).items.map(::folderItem)
    }

    private fun songsForParentCount(mediaId: String, data: Snapshot): Int =
        when {
            mediaId == MediaLibraryIds.FAVORITES -> data.favorites.size
            mediaId == MediaLibraryIds.HISTORY -> data.history.size
            mediaId == MediaLibraryIds.DOWNLOADS -> data.downloads.size
            mediaId == MediaLibraryIds.LOCAL -> data.local.size
            else -> {
                val playlistId = MediaLibraryIds.playlistIdOf(mediaId) ?: return 0
                data.playlists.firstOrNull { it.playlist.playlistId == playlistId }
                    ?.songs?.size ?: 0
            }
        }

    private fun folderItem(group: LibraryGroup): MediaItem =
        MediaItem.Builder()
            .setMediaId(group.mediaId)
            .setUri(Uri.EMPTY)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(group.title)
                    .setSubtitle(group.subtitle)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()

    private fun playableItem(song: Song): MediaItem =
        MediaItem.Builder()
            .setMediaId(MediaLibraryIds.song(song.videoId))
            .setUri(localOrVideoUri(song))
            .setMediaMetadata(songMetadataWithArtwork(song))
            .build()

    private fun localOrVideoUri(song: Song): Uri =
        when {
            !song.localUri.isNullOrBlank() -> Uri.parse(song.localUri)
            song.videoId.startsWith("content://") -> Uri.parse(song.videoId)
            else -> Uri.parse("https://music.youtube.com/watch?v=${song.videoId}")
        }

    private fun songMetadataWithArtwork(song: Song): MediaMetadata =
        MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.artist)
            .setArtworkUri(
                if (song.thumbnailUrl.isNotBlank()) {
                    Uri.parse(Formatters.thumbnailUrlFor(song.thumbnailUrl, 512))
                } else {
                    null
                }
            )
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()

    private fun applyExplicitFilter(songs: List<Song>): List<Song> {
        val prefs = app.preferences
        val filter = me.yoganata.zyn.data.model.ExplicitFilter.fromPreferences(
            hideExplicit = prefs.hideExplicitContent,
            explicitOnly = prefs.explicitOnlyContent
        )
        return songs.filter { filter.allows(it.isExplicit) }
    }

    private data class Snapshot(
        val favorites: List<Song>,
        val history: List<Song>,
        val downloads: List<Song>,
        val local: List<Song>,
        val playlists: List<PlaylistWithSongs>
    )

    private suspend fun snapshot(): Snapshot = withContext(Dispatchers.IO) {
        val database = app.database
        Snapshot(
            favorites = database.favoriteDao().getAll().map { it.toSong() },
            history = database.historyDao().getAll().map { it.toSong() },
            downloads = database.offlineDao().getAll().map { it.toSong() },
            local = app.localLibrary.imported.value + app.localLibrary.deviceSongs.value,
            playlists = database.playlistDao().getAllWithSongs()
        )
    }

    private suspend fun groups(): List<LibraryGroup> {
        val data = snapshot()
        return rootGroups(
            favoriteCount = data.favorites.size,
            historyCount = data.history.size,
            downloadCount = data.downloads.size,
            localCount = data.local.size,
            playlists = data.playlists
        )
    }

    fun close() {
        // Nothing to release; the snapshot is read fresh on every browse.
    }
}
