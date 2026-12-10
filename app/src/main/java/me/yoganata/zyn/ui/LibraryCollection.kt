package me.yoganata.zyn.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.local.LibraryDao
import me.yoganata.zyn.data.model.PlaylistSummary

/**
 * Owns the saved album and followed artist lists. The remote page's bookmark
 * and the Collection grids read the same flows, so they never drift apart.
 */
class LibraryCollection(
    private val dao: LibraryDao,
    private val scope: CoroutineScope
) {
    val albums: StateFlow<List<LibraryAlbumEntity>> = dao.observeAlbums()
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<LibraryArtistEntity>> = dao.observeArtists()
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val albumIds: StateFlow<Set<String>> = albums
        .map { list -> list.map { it.browseId }.toSet() }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val artistIds: StateFlow<Set<String>> = artists
        .map { list -> list.map { it.browseId }.toSet() }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Adds or removes [summary] from the saved albums. */
    fun toggleAlbum(summary: PlaylistSummary) {
        scope.launch {
            if (albumIds.value.contains(summary.browseId)) {
                dao.removeAlbum(summary.browseId)
            } else {
                dao.saveAlbum(
                    LibraryAlbumEntity(
                        browseId = summary.browseId,
                        title = summary.title,
                        artist = summary.author,
                        thumbnailUrl = summary.thumbnailUrl
                    )
                )
            }
        }
    }

    /** Adds or removes [summary] from the followed artists. */
    fun toggleArtist(summary: PlaylistSummary) {
        scope.launch {
            if (artistIds.value.contains(summary.browseId)) {
                dao.removeArtist(summary.browseId)
            } else {
                dao.saveArtist(
                    LibraryArtistEntity(
                        browseId = summary.browseId,
                        name = summary.title,
                        subtitle = summary.author,
                        thumbnailUrl = summary.thumbnailUrl
                    )
                )
            }
        }
    }
}
