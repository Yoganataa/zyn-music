package me.yoganata.zyn

import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.CollectionSortOrder
import me.yoganata.zyn.ui.sortAlbums
import me.yoganata.zyn.ui.sortArtists
import me.yoganata.zyn.ui.sortPlaylists
import me.yoganata.zyn.ui.sortSongs
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for the Collection sort orders. */
class CollectionSortTest {

    private fun playlist(id: Long, name: String, createdAt: Long) = PlaylistWithSongs(
        playlist = PlaylistEntity(playlistId = id, name = name, createdAt = createdAt),
        songs = emptyList()
    )

    private fun album(id: String, title: String, addedAt: Long) = LibraryAlbumEntity(
        browseId = id,
        title = title,
        artist = "Artist",
        thumbnailUrl = "",
        addedAt = addedAt
    )

    private fun artist(id: String, name: String, addedAt: Long) = LibraryArtistEntity(
        browseId = id,
        name = name,
        subtitle = "",
        thumbnailUrl = "",
        addedAt = addedAt
    )

    private fun song(id: String, title: String) = Song(
        videoId = id,
        title = title,
        artist = "Artist",
        thumbnailUrl = "",
        durationSec = 180L
    )

    @Test
    fun playlists_sortByCreationAndName() {
        val items = listOf(
            playlist(1L, "zeta", 10L),
            playlist(2L, "Alpha", 30L),
            playlist(3L, "beta", 20L)
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            sortPlaylists(items, CollectionSortOrder.RECENT).map { it.playlist.playlistId }
        )
        assertEquals(
            listOf("Alpha", "beta", "zeta"),
            sortPlaylists(items, CollectionSortOrder.NAME).map { it.playlist.name }
        )
    }

    @Test
    fun albums_sortByAddedAtAndTitleIgnoringCase() {
        val items = listOf(
            album("a", "zeta", 10L),
            album("b", "Alpha", 30L),
            album("c", "beta", 20L)
        )
        assertEquals(
            listOf("b", "c", "a"),
            sortAlbums(items, CollectionSortOrder.RECENT).map { it.browseId }
        )
        assertEquals(
            listOf("b", "c", "a"),
            sortAlbums(items, CollectionSortOrder.NAME).map { it.browseId }
        )
        assertEquals(
            listOf("Alpha", "beta", "zeta"),
            sortAlbums(items, CollectionSortOrder.NAME).map { it.title }
        )
    }

    @Test
    fun artists_sortByAddedAtAndName() {
        val items = listOf(
            artist("a", "zeta", 10L),
            artist("b", "Alpha", 30L),
            artist("c", "beta", 20L)
        )
        assertEquals(
            listOf("b", "c", "a"),
            sortArtists(items, CollectionSortOrder.RECENT).map { it.browseId }
        )
        assertEquals(
            listOf("Alpha", "beta", "zeta"),
            sortArtists(items, CollectionSortOrder.NAME).map { it.name }
        )
    }

    @Test
    fun songs_keepInputOrderForRecentAndSortByName() {
        val items = listOf(song("a", "zeta"), song("b", "Alpha"))
        assertEquals(
            listOf("a", "b"),
            sortSongs(items, CollectionSortOrder.RECENT).map { it.videoId }
        )
        assertEquals(
            listOf("b", "a"),
            sortSongs(items, CollectionSortOrder.NAME).map { it.videoId }
        )
    }
}
