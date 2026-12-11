package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import me.yoganata.zyn.ui.components.UpdatePill

private val AlbumGradient = listOf(Color(0xFF23313F), Color(0xFF355066))
private val ArtistGradient = listOf(Color(0xFF2C2438), Color(0xFF493A5C))
// LocalGradient lives in HomeTab with the other hub gradients.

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tab_collection),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.collection_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (updateVersion != null) {
                    UpdatePill(
                        state = updateState,
                        versionName = updateVersion,
                        onClick = onOpenUpdate
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.content_settings),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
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


