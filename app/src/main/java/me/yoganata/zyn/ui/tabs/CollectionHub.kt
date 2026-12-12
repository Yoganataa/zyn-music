package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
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
import me.yoganata.zyn.ui.components.PlaylistMosaic
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.UpdatePill

private val AlbumGradient = listOf(Color(0xFF23313F), Color(0xFF355066))
private val ArtistGradient = listOf(Color(0xFF2C2438), Color(0xFF493A5C))
// LocalGradient lives in HomeTab with the other hub gradients.
private const val HubMosaicSizeDp = 44
private const val HubMosaicDecodePx = 120

@Composable
internal fun CollectionHub(
    playlists: List<PlaylistWithSongs>,
    favorites: List<Song>,
    offlineSongs: List<Song>,
    localSongs: List<Song>,
    history: List<Song>,
    albums: List<LibraryAlbumEntity>,
    artists: List<LibraryArtistEntity>,
    onOpenSection: (Int) -> Unit,
    onPlayRecent: (Song) -> Unit,
    onOpenSettings: () -> Unit,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {}
) {
    val bottomPadding = LocalBottomContentPadding.current
    val rows = hubSections(
        playlists = playlists,
        favorites = favorites,
        offlineSongs = offlineSongs,
        localSongs = localSongs,
        history = history,
        albums = albums,
        artists = artists
    )
    val recent = remember(history) { history.take(5) }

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
        if (recent.isNotEmpty()) {
            item(key = "collection_recent_header") {
                SectionHeader(
                    title = stringResource(R.string.home_recent_title),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = { onOpenSection(SECTION_HISTORY) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
            item(key = "collection_recent_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = recent, key = { "hub_${it.videoId}" }) { song ->
                        RecentSongCard(
                            song = song,
                            onClick = { onPlayRecent(song) }
                        )
                    }
                }
            }
        }
        item(key = "collection_sections") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { row ->
                    CollectionSectionRow(
                        row = row,
                        onClick = { onOpenSection(row.section) }
                    )
                }
            }
        }
    }
}

/** The seven library sections, each with its own gradient and cover preview. */
@Composable
private fun hubSections(
    playlists: List<PlaylistWithSongs>,
    favorites: List<Song>,
    offlineSongs: List<Song>,
    localSongs: List<Song>,
    history: List<Song>,
    albums: List<LibraryAlbumEntity>,
    artists: List<LibraryArtistEntity>
): List<HubSection> {
    // One cover per playlist, so the row reads as the playlists themselves
    // instead of a collage of whichever songs happen to be first inside them.
    val playlistCovers = remember(playlists) {
        playlists.mapNotNull { playlist ->
            playlist.songs.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl
        }
    }
    return listOf(
        HubSection(
            title = stringResource(R.string.tab_playlists),
            countText = pluralStringResource(
                R.plurals.collection_playlist_count,
                playlists.size,
                playlists.size
            ),
            covers = playlistCovers,
            colors = PlaylistGradient,
            section = SECTION_PLAYLISTS
        ),
        HubSection(
            title = stringResource(R.string.tab_favorites),
            countText = pluralStringResource(
                R.plurals.playlist_song_count,
                favorites.size,
                favorites.size
            ),
            covers = favorites.map { it.thumbnailUrl },
            colors = FavoriteGradient,
            section = SECTION_FAVORITES
        ),
        HubSection(
            title = stringResource(R.string.tab_albums),
            countText = pluralStringResource(
                R.plurals.library_album_count,
                albums.size,
                albums.size
            ),
            covers = albums.map { it.thumbnailUrl },
            colors = AlbumGradient,
            section = SECTION_ALBUMS
        ),
        HubSection(
            title = stringResource(R.string.tab_artists),
            countText = pluralStringResource(
                R.plurals.library_artist_count,
                artists.size,
                artists.size
            ),
            covers = artists.map { it.thumbnailUrl },
            colors = ArtistGradient,
            section = SECTION_ARTISTS
        ),
        HubSection(
            title = stringResource(R.string.tab_offline),
            countText = pluralStringResource(
                R.plurals.playlist_song_count,
                offlineSongs.size,
                offlineSongs.size
            ),
            covers = offlineSongs.map { it.thumbnailUrl },
            colors = OfflineGradient,
            section = SECTION_OFFLINE
        ),
        HubSection(
            title = stringResource(R.string.tab_local),
            countText = pluralStringResource(
                R.plurals.playlist_song_count,
                localSongs.size,
                localSongs.size
            ),
            covers = localSongs.map { it.thumbnailUrl },
            colors = LocalGradient,
            section = SECTION_LOCAL
        ),
        HubSection(
            title = stringResource(R.string.tab_history),
            countText = pluralStringResource(
                R.plurals.playlist_song_count,
                history.size,
                history.size
            ),
            covers = history.map { it.thumbnailUrl },
            colors = HistoryGradient,
            section = SECTION_HISTORY
        )
    )
}

/** One full-width library section: its own covers, name, count, and chevron. */
@Composable
private fun CollectionSectionRow(
    row: HubSection,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaylistMosaic(
            thumbnails = row.covers,
            size = HubMosaicSizeDp.dp,
            decodeSizePx = HubMosaicDecodePx,
            cornerRadius = 12.dp,
            fallbackColors = row.colors
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = row.countText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

private data class HubSection(
    val title: String,
    val countText: String,
    val covers: List<String>,
    val colors: List<Color>,
    val section: Int
)
