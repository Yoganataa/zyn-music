package me.yoganata.zyn.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import me.yoganata.zyn.data.local.LibraryPins

/**
 * Pin state and toggles shared by the library rows and the remote album and
 * artist headers. Provided once by [MainScreen] so the same pinned set drives
 * the hub shelf, the badges, and the menus.
 */
@Immutable
data class CollectionPinActions(
    val pinnedKeys: Set<String> = emptySet(),
    val onTogglePlaylist: (Long) -> Unit = {},
    val onToggleAlbum: (String) -> Unit = {},
    val onToggleArtist: (String) -> Unit = {}
) {
    fun isPlaylistPinned(playlistId: Long): Boolean =
        LibraryPins.playlistKey(playlistId) in pinnedKeys

    fun isAlbumPinned(browseId: String): Boolean =
        LibraryPins.albumKey(browseId) in pinnedKeys

    fun isArtistPinned(browseId: String): Boolean =
        LibraryPins.artistKey(browseId) in pinnedKeys
}

val LocalCollectionPinActions = staticCompositionLocalOf { CollectionPinActions() }
