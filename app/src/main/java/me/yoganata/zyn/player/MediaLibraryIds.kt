package me.yoganata.zyn.player

import androidx.media3.common.MediaMetadata
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.orderedSongs
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.Song

/**
 * Pure media-library identifiers and browsing rules for Android Auto.
 *
 * Auto shows a small tree: root groups, then the songs inside each group.
 * Every browsable id and every playable id is stable across restarts, so the
 * car UI can resume exactly where it left off. Built from scratch for Zyn's
 * anonymous library (no login playlists, no podcasts).
 */
object MediaLibraryIds {

    const val ROOT = "auto:root"
    const val FAVORITES = "auto:favorites"
    const val HISTORY = "auto:history"
    const val DOWNLOADS = "auto:downloads"
    const val LOCAL = "auto:local"

    private const val PLAYLIST_PREFIX = "auto:playlist:"
    private const val SONG_PREFIX = "auto:song:"

    /** Browsable id for one local playlist. */
    fun playlist(id: Long): String = "$PLAYLIST_PREFIX$id"

    /** Playable id for one song row; [videoId] is the queue identity. */
    fun song(videoId: String): String = "$SONG_PREFIX$videoId"

    /** Extracts the playlist id from a browsable playlist id, or `null`. */
    fun playlistIdOf(mediaId: String): Long? =
        mediaId.removePrefix(PLAYLIST_PREFIX).takeIf { it != mediaId }?.toLongOrNull()

    /** Extracts the video id from a playable song id, or `null`. */
    fun songVideoIdOf(mediaId: String): String? =
        mediaId.removePrefix(SONG_PREFIX).takeIf { it != mediaId && it.isNotBlank() }
}

private const val MAX_BROWSE_PAGE_SIZE = 100

/** One page out of a full browsable list. */
data class BrowsePage<T>(val items: List<T>, val hasMore: Boolean)

/** Slices [all] for the requested page the way Auto asks for it. */
fun <T> browsePage(all: List<T>, page: Int, pageSize: Int): BrowsePage<T> {
    if (page < 0 || pageSize <= 0) return BrowsePage(emptyList(), hasMore = false)
    val size = minOf(pageSize, MAX_BROWSE_PAGE_SIZE)
    val from = page * size
    if (from >= all.size) return BrowsePage(emptyList(), hasMore = false)
    val to = minOf(from + size, all.size)
    return BrowsePage(all.subList(from, to), hasMore = to < all.size)
}

/** A browsable group shown at the Auto root. */
data class LibraryGroup(val mediaId: String, val title: String, val subtitle: String? = null)

/** Root groups in display order; playlist groups are appended by the caller. */
fun rootGroups(
    favoriteCount: Int,
    historyCount: Int,
    downloadCount: Int,
    localCount: Int,
    playlists: List<PlaylistWithSongs>
): List<LibraryGroup> = buildList {
    add(LibraryGroup(MediaLibraryIds.FAVORITES, "Liked songs", "$favoriteCount"))
    add(LibraryGroup(MediaLibraryIds.HISTORY, "History", "$historyCount"))
    add(LibraryGroup(MediaLibraryIds.DOWNLOADS, "Downloads", "$downloadCount"))
    if (localCount > 0) {
        add(LibraryGroup(MediaLibraryIds.LOCAL, "On this device", "$localCount"))
    }
    playlists.forEach { playlist ->
        add(
            LibraryGroup(
                mediaId = MediaLibraryIds.playlist(playlist.playlist.playlistId),
                title = playlist.playlist.name,
                subtitle = "${playlist.orderedSongs().size}"
            )
        )
    }
}

/** Real songs behind a browsable group id, or `null` when unknown. */
fun groupSongs(
    mediaId: String,
    favorites: List<Song>,
    history: List<Song>,
    downloads: List<Song>,
    local: List<Song>,
    playlists: List<PlaylistWithSongs>
): List<Song>? = when {
    mediaId == MediaLibraryIds.FAVORITES -> favorites
    mediaId == MediaLibraryIds.HISTORY -> history
    mediaId == MediaLibraryIds.DOWNLOADS -> downloads
    mediaId == MediaLibraryIds.LOCAL -> local
    else -> {
        val playlistId = MediaLibraryIds.playlistIdOf(mediaId) ?: return null
        val playlist = playlists.firstOrNull { it.playlist.playlistId == playlistId }
            ?: return null
        playlist.orderedSongs().map { it.toSong() }
    }
}

/** Playable metadata for one song row in the car UI. */
fun songMetadata(song: Song): MediaMetadata =
    MediaMetadata.Builder()
        .setTitle(song.title)
        .setArtist(song.artist)
        .setAlbumTitle(song.artist)
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .build()
