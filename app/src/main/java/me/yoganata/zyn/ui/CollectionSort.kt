package me.yoganata.zyn.ui

import androidx.annotation.StringRes
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.model.Song

/** Two orders match the library rows YouTube Music offers: recency or name. */
enum class CollectionSortOrder(@StringRes val labelRes: Int) {
    RECENT(R.string.sort_recent),
    NAME(R.string.sort_name)
}

fun sortPlaylists(
    playlists: List<PlaylistWithSongs>,
    order: CollectionSortOrder
): List<PlaylistWithSongs> = when (order) {
    CollectionSortOrder.RECENT ->
        playlists.sortedByDescending { it.playlist.createdAt }
    CollectionSortOrder.NAME ->
        playlists.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.playlist.name })
}

fun sortAlbums(
    albums: List<LibraryAlbumEntity>,
    order: CollectionSortOrder
): List<LibraryAlbumEntity> = when (order) {
    CollectionSortOrder.RECENT -> albums.sortedByDescending { it.addedAt }
    CollectionSortOrder.NAME ->
        albums.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
}

fun sortArtists(
    artists: List<LibraryArtistEntity>,
    order: CollectionSortOrder
): List<LibraryArtistEntity> = when (order) {
    CollectionSortOrder.RECENT -> artists.sortedByDescending { it.addedAt }
    CollectionSortOrder.NAME ->
        artists.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

/** Songs arrive in recency order; name sorting only reorders the visible list. */
fun sortSongs(
    songs: List<Song>,
    order: CollectionSortOrder
): List<Song> = when (order) {
    CollectionSortOrder.RECENT -> songs
    CollectionSortOrder.NAME ->
        songs.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
}
