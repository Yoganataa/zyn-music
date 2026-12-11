package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.SECTION_ALBUMS
import me.yoganata.zyn.ui.SECTION_ARTISTS
import me.yoganata.zyn.ui.SECTION_FAVORITES
import me.yoganata.zyn.ui.SECTION_HISTORY
import me.yoganata.zyn.ui.SECTION_LOCAL
import me.yoganata.zyn.ui.SECTION_OFFLINE
import me.yoganata.zyn.ui.SECTION_PLAYLISTS
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.components.BrandHeader
import me.yoganata.zyn.ui.components.SectionHeader

private val AlbumGradient = listOf(Color(0xFF23313F), Color(0xFF355066))
private val ArtistGradient = listOf(Color(0xFF2C2438), Color(0xFF493A5C))
// LocalGradient lives in HomeTab with the other hub gradients.

@Composable
private fun CollectionHeader(
    onOpenSettings: () -> Unit,
    updateVersion: String?,
    updateState: UpdateUiState,
    onOpenUpdate: () -> Unit
) {
    BrandHeader(
        onSettings = onOpenSettings,
        updateVersion = updateVersion,
        updateState = updateState,
        onOpenUpdate = onOpenUpdate
    )
}

@Composable
internal fun CollectionHub(
    playlists: List<PlaylistWithSongs>,
    favorites: List<Song>,
    offlineSongs: List<Song>,
    localSongCount: Int,
    history: List<Song>,
    albumCount: Int,
    artistCount: Int,
    onOpenSection: (Int) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {}
) {
    val bottomPadding = LocalBottomContentPadding.current
    val playlistCountText = pluralStringResource(R.plurals.collection_playlist_count, playlists.size, playlists.size)
    val songCountText = pluralStringResource(R.plurals.playlist_song_count, favorites.size, favorites.size)
    val offlineCountText = pluralStringResource(R.plurals.playlist_song_count, offlineSongs.size, offlineSongs.size)
    val localCountText = pluralStringResource(R.plurals.playlist_song_count, localSongCount, localSongCount)
    val historyCountText = pluralStringResource(R.plurals.playlist_song_count, history.size, history.size)
    val albumCountText = pluralStringResource(R.plurals.library_album_count, albumCount, albumCount)
    val artistCountText = pluralStringResource(R.plurals.library_artist_count, artistCount, artistCount)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "collection_header") {
            CollectionHeader(onOpenSettings, updateVersion, updateState, onOpenUpdate)
        }
        item(key = "collection_title") {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                Text(
                    text = stringResource(R.string.tab_collection),
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = stringResource(R.string.collection_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item(key = "collection_cards") {
            CollectionOverviewCards(
                playlistCountText = playlistCountText,
                songCountText = songCountText,
                offlineCountText = offlineCountText,
                localCountText = localCountText,
                historyCountText = historyCountText,
                albumCountText = albumCountText,
                artistCountText = artistCountText,
                onOpenSection = onOpenSection
            )
        }
        item(key = "collection_playlists_header") {
            // The overview grid already names Playlists; this header only
            // introduces the actual rows below it.
            SectionHeader(
                title = stringResource(R.string.collection_your_playlists),
                actionLabel = stringResource(R.string.dialog_create),
                onAction = onNewPlaylist,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
        if (playlists.isEmpty()) {
            item(key = "collection_playlists_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.collection_no_playlists),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onNewPlaylist) {
                        Text(stringResource(R.string.dialog_create))
                    }
                }
            }
        } else {
            items(
                items = playlists.take(4),
                key = { "hub_playlist_${it.playlist.playlistId}" }
            ) { playlist ->
                PlaylistRow(
                    playlist = playlist,
                    onClick = { onOpenPlaylist(playlist.playlist.playlistId) },
                    onDelete = null,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** The six overview cards, kept out of the hub so both stay readable. */
@Composable
private fun CollectionOverviewCards(
    playlistCountText: String,
    songCountText: String,
    offlineCountText: String,
    localCountText: String,
    historyCountText: String,
    albumCountText: String,
    artistCountText: String,
    onOpenSection: (Int) -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CollectionCard(
                title = stringResource(R.string.tab_playlists),
                countText = playlistCountText,
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                colors = PlaylistGradient,
                onClick = { onOpenSection(SECTION_PLAYLISTS) },
                modifier = Modifier.weight(1f)
            )
            CollectionCard(
                title = stringResource(R.string.tab_favorites),
                countText = songCountText,
                icon = Icons.Default.Favorite,
                colors = FavoriteGradient,
                onClick = { onOpenSection(SECTION_FAVORITES) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CollectionCard(
                title = stringResource(R.string.tab_albums),
                countText = albumCountText,
                icon = Icons.Default.Album,
                colors = AlbumGradient,
                onClick = { onOpenSection(SECTION_ALBUMS) },
                modifier = Modifier.weight(1f)
            )
            CollectionCard(
                title = stringResource(R.string.tab_artists),
                countText = artistCountText,
                icon = Icons.Default.Person,
                colors = ArtistGradient,
                onClick = { onOpenSection(SECTION_ARTISTS) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CollectionCard(
                title = stringResource(R.string.tab_offline),
                countText = offlineCountText,
                icon = Icons.Default.DownloadDone,
                colors = OfflineGradient,
                onClick = { onOpenSection(SECTION_OFFLINE) },
                modifier = Modifier.weight(1f)
            )
            CollectionCard(
                title = stringResource(R.string.tab_local),
                countText = localCountText,
                icon = Icons.Default.LibraryMusic,
                colors = LocalGradient,
                onClick = { onOpenSection(SECTION_LOCAL) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CollectionCard(
                title = stringResource(R.string.tab_history),
                countText = historyCountText,
                icon = Icons.Default.History,
                colors = HistoryGradient,
                onClick = { onOpenSection(SECTION_HISTORY) },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.weight(1f))
        }
    }
}


