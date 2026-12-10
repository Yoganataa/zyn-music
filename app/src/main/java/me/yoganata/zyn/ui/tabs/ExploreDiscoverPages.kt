package me.yoganata.zyn.ui.tabs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.remote.ChartCountry
import me.yoganata.zyn.data.remote.ChartsPage
import me.yoganata.zyn.ui.ExploreDiscover
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.sheets.AppBottomSheet
import me.yoganata.zyn.ui.sheets.SheetHeader
import me.yoganata.zyn.util.Formatters

/** Full new-releases page: album/single grid and new music videos. */
@Composable
internal fun NewReleasesTab(
    viewModel: MainViewModel,
    state: ExploreDiscover.NewReleasesState,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenAlbum: (CollectionSummary) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    BackHandler(onBack = onBack)
    val bottomPadding = LocalBottomContentPadding.current
    val albums = state.data?.albums.orEmpty()
    val videos = state.data?.videos.orEmpty()
    val videosLabel = stringResource(R.string.explore_new_videos)
    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = stringResource(R.string.explore_new_releases),
            subtitle = stringResource(R.string.explore_new_releases_subtitle),
            onBack = onBack
        )
        when {
            albums.isEmpty() && videos.isEmpty() && state.failed -> Box(Modifier.fillMaxSize()) {
                DiscoverErrorState(onRetry)
            }
            albums.isEmpty() && videos.isEmpty() && state.isLoading -> LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
            ) {
                if (albums.isNotEmpty()) {
                    items(
                        items = albums.chunked(2),
                        key = { row -> row.joinToString("|") { it.browseId } }
                    ) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { album ->
                                DiscoverAlbumTile(
                                    album = album,
                                    onClick = { onOpenAlbum(album) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (videos.isNotEmpty()) {
                    item(key = "videos_header") {
                        Text(
                            text = stringResource(R.string.explore_new_videos),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                    items(items = videos, key = { it.videoId }) { song ->
                        SongRow(
                            song = song,
                            isCurrent = song.videoId == currentSongId,
                            isFavorite = song.videoId in favoriteIds,
                            isOffline = song.videoId in offlineIds,
                            onPlayClick = { viewModel.playSongFromList(song, videos, videosLabel) },
                            onFavoriteClick = { viewModel.toggleFavorite(song) },
                            onOfflineClick = { viewModel.toggleOfflineDownload(song) },
                            onAddPlaylistClick = { onAddToPlaylist(song) },
                            onPlayNextClick = { viewModel.playNextInQueue(song) },
                            onAddToQueueClick = { viewModel.addToQueue(song) },
                            downloadProgress = downloadProgress[song.videoId]
                        )
                    }
                }
            }
        }
    }
}

/** Full charts page with a country picker and every shelf YouTube returned. */
@Composable
internal fun ChartsTab(
    state: ExploreDiscover.ChartsState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectCountry: (String) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenArtist: (CollectionSummary) -> Unit
) {
    BackHandler(onBack = onBack)
    var showCountries by remember { mutableStateOf(false) }
    val page = state.data
    val bottomPadding = LocalBottomContentPadding.current
    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = stringResource(R.string.explore_charts),
            subtitle = page?.selectedCountryLabel
                ?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.explore_charts_subtitle),
            onBack = onBack
        )
        if (state.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }
        when {
            page == null && state.failed -> Box(Modifier.fillMaxSize()) {
                DiscoverErrorState(onRetry)
            }
            page == null -> Box(Modifier.fillMaxSize())
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
            ) {
                item(key = "country") {
                    CountryButton(
                        label = page.selectedCountryLabel.ifBlank {
                            stringResource(R.string.explore_country_picker)
                        },
                        onClick = { showCountries = true }
                    )
                }
                if (state.failed) {
                    item(key = "charts_error") { DiscoverErrorRow(onRetry) }
                }
                itemsIndexed(items = page.shelves, key = { index, _ -> "shelf_$index" }) { _, shelf ->
                    DiscoverShelfRow(
                        title = shelf.title,
                        playlists = shelf.playlists,
                        artists = shelf.artists,
                        onOpenPlaylist = onOpenPlaylist,
                        onOpenArtist = onOpenArtist
                    )
                }
                if (page.shelves.isEmpty()) {
                    item(key = "charts_empty") {
                        DiscoverErrorState(onRetry)
                    }
                }
            }
        }
    }
    if (showCountries && page != null) {
        CountrySheet(
            countries = page.countries,
            selectedCode = page.selectedCountryCode,
            onSelect = { code ->
                showCountries = false
                onSelectCountry(code)
            },
            onDismiss = { showCountries = false }
        )
    }
}

@Composable
private fun CountryButton(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = stringResource(R.string.explore_country_picker),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun CountrySheet(
    countries: List<ChartCountry>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(title = stringResource(R.string.explore_country_picker))
        Spacer(Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 440.dp)) {
            items(items = countries, key = { it.code }) { country ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(country.code) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = country.label,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (country.code == selectedCode) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
        }
    }
}

@Composable
private fun DiscoverErrorState(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.explore_load_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.search_retry))
        }
    }
}

@Composable
private fun DiscoverAlbumTile(
    album: CollectionSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cover = remember(album.thumbnailUrl) {
        Formatters.thumbnailUrlFor(album.thumbnailUrl, 226)
    }
    Column(modifier = modifier.clickable(onClick = onClick)) {
        BoxWithConstraints {
            SongThumbnail(
                url = cover,
                size = maxWidth,
                decodeSizePx = 226,
                cornerRadius = 12.dp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
