package me.yoganata.zyn.ui.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.asPlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.ExploreDiscover
import me.yoganata.zyn.ui.ExploreSearch
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.components.BrandHeader
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.InlineEmptyState
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.theme.LocalMotion

/**
 * Explore: YouTube's mood/genre grid, the regional chart, and search. The
 * default view is YouTube data; the local taste rows live on Home.
 */
@Composable
internal fun ExploreTab(
    viewModel: MainViewModel,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {},
    songs: List<Song>,
    videos: List<Song>,
    albums: List<CollectionSummary>,
    artists: List<CollectionSummary>,
    searchPlaylists: List<PlaylistSummary>,
    featuredPlaylists: List<PlaylistSummary>,
    recentSearches: List<String>,
    query: String,
    submittedQuery: String,
    isLoading: Boolean,
    isLoadingMoreSearch: Boolean,
    canLoadMoreSearch: Boolean,
    searchFilter: ExploreSearch.Filter,
    remotePlaylist: ExploreSearch.RemotePlaylistState?,
    isPreparingPlaylist: Boolean,
    savedAlbumIds: Set<String>,
    savedArtistIds: Set<String>,
    chartTitle: String?,
    chartSongs: List<Song>,
    isLoadingChart: Boolean,
    discoverPage: ExploreDiscover.Page,
    newReleasesState: ExploreDiscover.NewReleasesState,
    chartsState: ExploreDiscover.ChartsState,
    searchSuggestions: List<String>,
    genres: List<HomeChip>,
    selectedGenre: HomeChip?,
    genreSongs: List<Song>,
    isLoadingGenreSongs: Boolean,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onSearchFilterChange: (ExploreSearch.Filter) -> Unit,
    onLoadMoreSearch: () -> Unit,
    onOpenRemotePlaylist: (PlaylistSummary) -> Unit,
    onOpenRemoteAlbum: (PlaylistSummary) -> Unit,
    onOpenRemoteArtist: (PlaylistSummary) -> Unit,
    onCloseRemotePlaylist: () -> Unit,
    onLoadMoreRemotePlaylist: () -> Unit,
    onPlayRemotePlaylist: (Boolean) -> Unit,
    onToggleSavedAlbum: (PlaylistSummary) -> Unit,
    onToggleSavedArtist: (PlaylistSummary) -> Unit,
    onClearRecentSearches: () -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onOpenNewReleases: () -> Unit,
    onOpenCharts: () -> Unit,
    onCloseDiscoverPage: () -> Unit,
    onRetryNewReleases: () -> Unit,
    onRetryCharts: () -> Unit,
    onSelectChartCountry: (String) -> Unit,
    onSelectGenre: (HomeChip) -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    if (remotePlaylist != null || submittedQuery.isNotBlank()) {
        ExploreSearchTab(
            viewModel = viewModel,
            query = query,
            submittedQuery = submittedQuery,
            songs = songs,
            videos = videos,
            albums = albums,
            artists = artists,
            playlists = searchPlaylists,
            featuredPlaylists = featuredPlaylists,
            filter = searchFilter,
            isLoading = isLoading,
            isLoadingMore = isLoadingMoreSearch,
            canLoadMore = canLoadMoreSearch,
            remotePlaylist = remotePlaylist,
            isPreparingPlaylist = isPreparingPlaylist,
            savedAlbumIds = savedAlbumIds,
            savedArtistIds = savedArtistIds,
            currentSongId = currentSongId,
            activeSourceKey = activeSourceKey,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            updateVersion = updateVersion,
            updateState = updateState,
            onOpenUpdate = onOpenUpdate,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onFilterChange = onSearchFilterChange,
            onLoadMore = onLoadMoreSearch,
            onOpenPlaylist = onOpenRemotePlaylist,
            onOpenAlbum = onOpenRemoteAlbum,
            onOpenArtist = onOpenRemoteArtist,
            onClosePlaylist = onCloseRemotePlaylist,
            onLoadMorePlaylist = onLoadMoreRemotePlaylist,
            onPlayPlaylist = onPlayRemotePlaylist,
            onToggleSavedAlbum = onToggleSavedAlbum,
            onToggleSavedArtist = onToggleSavedArtist,
            onOpenSettings = onOpenSettings,
            onAddToPlaylist = onAddToPlaylist
        )
        return
    }

    when (discoverPage) {
        ExploreDiscover.Page.NEW_RELEASES -> {
            NewReleasesTab(
                viewModel = viewModel,
                state = newReleasesState,
                currentSongId = currentSongId,
                favoriteIds = favoriteIds,
                offlineIds = offlineIds,
                downloadProgress = downloadProgress,
                onBack = onCloseDiscoverPage,
                onRetry = onRetryNewReleases,
                onOpenAlbum = { album -> onOpenRemoteAlbum(album.asReleaseAlbum()) },
                onAddToPlaylist = onAddToPlaylist
            )
            return
        }
        ExploreDiscover.Page.CHARTS -> {
            ChartsTab(
                state = chartsState,
                onBack = onCloseDiscoverPage,
                onRetry = onRetryCharts,
                onSelectCountry = onSelectChartCountry,
                onOpenPlaylist = onOpenRemotePlaylist,
                onOpenArtist = { artist -> onOpenRemoteArtist(artist.asPlaylistSummary()) }
            )
            return
        }
        ExploreDiscover.Page.NONE -> Unit
    }

    val listState = rememberLazyListState()
    val motion = LocalMotion.current
    val bottomPadding = LocalBottomContentPadding.current
    val sourceLabel = selectedGenre?.label
        ?: chartTitle
        ?: stringResource(R.string.home_quick_pop)
    val visibleSongs = remember(chartSongs, genreSongs, selectedGenre) {
        val source = if (selectedGenre != null) genreSongs else chartSongs
        source.distinctBy { it.videoId }
    }
    val listLoading = if (selectedGenre != null) isLoadingGenreSongs else isLoadingChart

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "explore_header") {
            BrandHeader(
                onSettings = onOpenSettings,
                updateVersion = updateVersion,
                updateState = updateState,
                onOpenUpdate = onOpenUpdate
            )
        }
        item(key = "explore_title") {
            Text(
                text = stringResource(R.string.tab_explore),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        item(key = "explore_search") {
            ExploreSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = onSearch
            )
        }
        if (query.isNotBlank()) {
            if (searchSuggestions.isNotEmpty()) {
                item(key = "explore_suggestions") {
                    SearchSuggestionList(suggestions = searchSuggestions, onPick = onSearch)
                }
            }
            item(key = "explore_search_action") {
                SearchForRow(query = query.trim(), onSearch = onSearch)
            }
        } else {
            if (recentSearches.isNotEmpty()) {
                item(key = "explore_recent_searches") {
                    RecentSearches(
                        terms = recentSearches,
                        onPick = onSearch,
                        onRemove = onRemoveRecentSearch,
                        onClear = onClearRecentSearches
                    )
                }
            }
            item(key = "explore_new_releases") {
                NewReleasesSection(
                    state = newReleasesState,
                    onOpenAll = onOpenNewReleases,
                    onOpenAlbum = { album -> onOpenRemoteAlbum(album.asReleaseAlbum()) },
                    onRetry = onRetryNewReleases
                )
            }
            item(key = "explore_charts") {
                ChartsSection(
                    state = chartsState,
                    onOpenAll = onOpenCharts,
                    onOpenPlaylist = onOpenRemotePlaylist,
                    onOpenArtist = { artist -> onOpenRemoteArtist(artist.asPlaylistSummary()) },
                    onRetry = onRetryCharts
                )
            }
            if (genres.isNotEmpty()) {
                item(key = "explore_genres") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = genres, key = { it.id }) { chip ->
                            FilterPill(
                                label = chip.label,
                                selected = selectedGenre?.id == chip.id,
                                onClick = { onSelectGenre(chip) }
                            )
                        }
                    }
                }
            }
            item(key = "explore_results_header") {
                AnimatedContent(
                    targetState = sourceLabel,
                    transitionSpec = {
                        fadeIn(motion.spec(motion.short)) togetherWith fadeOut(motion.spec(motion.short))
                    },
                    label = "explore-title"
                ) { label ->
                    SectionHeader(
                        title = label,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }
            if (listLoading) {
                item(key = "explore_loading") {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent
                    )
                }
            }
            if (visibleSongs.isEmpty() && !listLoading) {
                item(key = "explore_empty") {
                    InlineEmptyState(stringResource(R.string.home_empty_picks))
                }
            } else {
                items(items = visibleSongs, key = { it.videoId }) { song ->
                    SongRow(
                        song = song,
                        isCurrent = song.videoId == currentSongId,
                        isFavorite = song.videoId in favoriteIds,
                        isOffline = song.videoId in offlineIds,
                        onPlayClick = {
                            viewModel.playSongFromList(song, visibleSongs, sourceLabel)
                        },
                        onFavoriteClick = { viewModel.toggleFavorite(song) },
                        onOfflineClick = { viewModel.toggleOfflineDownload(song) },
                        onAddPlaylistClick = { onAddToPlaylist(song) },
                        onPlayNextClick = { viewModel.playNextInQueue(song) },
                        onAddToQueueClick = { viewModel.addToQueue(song) },
                        downloadProgress = downloadProgress[song.videoId],
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.spec(motion.short),
                            fadeOutSpec = motion.spec(motion.short)
                        )
                    )
                }
            }
        }
    }
}

/** Recent search terms, shown only while the field is empty. */
@Composable
private fun RecentSearches(
    terms: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.search_recent_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClear) {
                Text(stringResource(R.string.search_recent_clear))
            }
        }
        terms.forEach { term ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPick(term) }
                    .padding(start = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = term,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onRemove(term) }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.search_recent_remove),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/** New-release cards name their type first ("Single • Artist"). */
private fun CollectionSummary.asReleaseAlbum(): PlaylistSummary {
    val parts = subtitle.split(" • ")
    val author = parts.getOrNull(1)?.trim().orEmpty().ifEmpty { subtitle }
    return PlaylistSummary(
        browseId = browseId,
        title = title,
        author = author,
        subtitle = subtitle,
        thumbnailUrl = thumbnailUrl
    )
}
