package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueSourceKey
import me.yoganata.zyn.ui.ExploreSearch
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.components.BrandHeader
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.InlineEmptyState
import me.yoganata.zyn.ui.components.LoadMoreFooter
import me.yoganata.zyn.ui.components.SectionEmptyState
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.SongSubtitleText
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.playlistStatsText
import me.yoganata.zyn.util.Formatters

/**
 * Search results for Explore: category chips, YouTube playlist cards, and
 * continuation pages for both result kinds. An opened playlist replaces the
 * results with its own page so Play and Shuffle can run the whole thing.
 */
@Composable
internal fun ExploreSearchTab(
    viewModel: MainViewModel,
    query: String,
    submittedQuery: String,
    songs: List<Song>,
    playlists: List<PlaylistSummary>,
    filter: ExploreSearch.Filter,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    remotePlaylist: ExploreSearch.RemotePlaylistState?,
    isPreparingPlaylist: Boolean,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onFilterChange: (ExploreSearch.Filter) -> Unit,
    onLoadMore: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onClosePlaylist: () -> Unit,
    onLoadMorePlaylist: () -> Unit,
    onPlayPlaylist: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val remote = remotePlaylist
    if (remote != null) {
        RemotePlaylistDetail(
            viewModel = viewModel,
            state = remote,
            isPreparing = isPreparingPlaylist,
            currentSongId = currentSongId,
            activeSourceKey = activeSourceKey,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onBack = onClosePlaylist,
            onRetry = { onOpenPlaylist(remote.summary) },
            onLoadMore = onLoadMorePlaylist,
            onPlay = onPlayPlaylist,
            onAddToPlaylist = onAddToPlaylist
        )
        return
    }

    val listState = rememberLazyListState()
    val bottomPadding = LocalBottomContentPadding.current
    val sourceLabel = stringResource(R.string.explore_results_title, submittedQuery)
    val empty = when (filter) {
        ExploreSearch.Filter.ALL -> songs.isEmpty() && playlists.isEmpty()
        ExploreSearch.Filter.SONGS -> songs.isEmpty()
        ExploreSearch.Filter.PLAYLISTS -> playlists.isEmpty()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        exploreSearchChrome(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            filter = filter,
            onFilterChange = onFilterChange,
            updateVersion = updateVersion,
            updateState = updateState,
            onOpenUpdate = onOpenUpdate,
            onOpenSettings = onOpenSettings
        )
        if (isLoading) {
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
        if (empty && !isLoading) {
            item(key = "explore_empty") {
                InlineEmptyState(stringResource(R.string.empty_search_no_result))
            }
        }
        explorePlaylistResults(
            playlists = playlists,
            filter = filter,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            onOpenPlaylist = onOpenPlaylist
        )
        exploreSongResults(
            viewModel = viewModel,
            songs = songs,
            filter = filter,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            sourceLabel = sourceLabel,
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onLoadMore = onLoadMore,
            onAddToPlaylist = onAddToPlaylist
        )
    }
}

/** Brand header, title, search field, and result chips. */
private fun LazyListScope.exploreSearchChrome(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    filter: ExploreSearch.Filter,
    onFilterChange: (ExploreSearch.Filter) -> Unit,
    updateVersion: String?,
    updateState: UpdateUiState,
    onOpenUpdate: () -> Unit,
    onOpenSettings: () -> Unit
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
    item(key = "explore_filters") {
        FlowRow(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterPill(
                label = stringResource(R.string.search_filter_all),
                selected = filter == ExploreSearch.Filter.ALL,
                onClick = { onFilterChange(ExploreSearch.Filter.ALL) }
            )
            FilterPill(
                label = stringResource(R.string.search_filter_songs),
                selected = filter == ExploreSearch.Filter.SONGS,
                onClick = { onFilterChange(ExploreSearch.Filter.SONGS) }
            )
            FilterPill(
                label = stringResource(R.string.search_filter_playlists),
                selected = filter == ExploreSearch.Filter.PLAYLISTS,
                onClick = { onFilterChange(ExploreSearch.Filter.PLAYLISTS) }
            )
        }
    }
}

/** Playlist cards in "Semua" and playlist rows in the Playlist chip. */
private fun LazyListScope.explorePlaylistResults(
    playlists: List<PlaylistSummary>,
    filter: ExploreSearch.Filter,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit
) {
    if (filter == ExploreSearch.Filter.SONGS || playlists.isEmpty()) return
    item(key = "explore_playlists_header") {
        SectionHeader(
            title = stringResource(R.string.search_filter_playlists),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
    if (filter == ExploreSearch.Filter.ALL) {
        item(key = "explore_playlists_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = playlists, key = { it.browseId }) { playlist ->
                    PlaylistCard(
                        playlist = playlist,
                        onClick = { onOpenPlaylist(playlist) }
                    )
                }
            }
        }
        return
    }
    items(items = playlists, key = { it.browseId }) { playlist ->
        PlaylistResultRow(
            playlist = playlist,
            onClick = { onOpenPlaylist(playlist) }
        )
    }
    if (canLoadMore) {
        item(key = "explore_playlists_more") {
            LoadMoreFooter(
                itemCount = playlists.size,
                isLoadingMore = isLoadingMore,
                onLoadMore = onLoadMore
            )
        }
    }
}

/** Song rows in "Semua" and the Songs chip. */
private fun LazyListScope.exploreSongResults(
    viewModel: MainViewModel,
    songs: List<Song>,
    filter: ExploreSearch.Filter,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    sourceLabel: String,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onLoadMore: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    if (filter == ExploreSearch.Filter.PLAYLISTS || songs.isEmpty()) return
    item(key = "explore_songs_header") {
        SectionHeader(
            title = stringResource(R.string.search_filter_songs),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
    items(items = songs, key = { it.videoId }) { song ->
        SongRow(
            song = song,
            isCurrent = song.videoId == currentSongId,
            isFavorite = song.videoId in favoriteIds,
            isOffline = song.videoId in offlineIds,
            onPlayClick = { viewModel.playSongFromList(song, songs, sourceLabel) },
            onFavoriteClick = { viewModel.toggleFavorite(song) },
            onOfflineClick = { viewModel.toggleOfflineDownload(song) },
            onAddPlaylistClick = { onAddToPlaylist(song) },
            onPlayNextClick = { viewModel.playNextInQueue(song) },
            onAddToQueueClick = { viewModel.addToQueue(song) },
            downloadProgress = downloadProgress[song.videoId]
        )
    }
    if (filter == ExploreSearch.Filter.SONGS && canLoadMore) {
        item(key = "explore_songs_more") {
            LoadMoreFooter(
                itemCount = songs.size,
                isLoadingMore = isLoadingMore,
                onLoadMore = onLoadMore
            )
        }
    }
}

/** Search field shared by the default Explore view and its results view. */
@Composable
internal fun ExploreSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_placeholder)) },
        singleLine = true,
        leadingIcon = {
            Icon(Icons.Outlined.Search, contentDescription = null)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = {
                    onQueryChange("")
                    onSearch("")
                }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.content_clear_search)
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboardController?.hide()
            onSearch(query)
        }),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            cursorColor = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

private val PlaylistCardClip = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

@Composable
private fun PlaylistCard(playlist: PlaylistSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clip(PlaylistCardClip)
            .clickable(onClick = onClick)
    ) {
        SongThumbnail(
            url = remember(playlist.thumbnailUrl) {
                Formatters.thumbnailUrlFor(playlist.thumbnailUrl, 226)
            },
            size = 132.dp,
            decodeSizePx = 226,
            cornerRadius = 16.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        SongSubtitleText(text = playlist.author)
    }
}

@Composable
private fun PlaylistResultRow(playlist: PlaylistSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongThumbnail(url = playlist.thumbnailUrl, size = 56.dp, cornerRadius = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            SongSubtitleText(text = playlist.subtitle)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 8.dp, end = 4.dp)
                .size(18.dp)
        )
    }
}

@Composable
private fun RemotePlaylistDetail(
    viewModel: MainViewModel,
    state: ExploreSearch.RemotePlaylistState,
    isPreparing: Boolean,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onPlay: (Boolean) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val songs = state.songs
    val totalSeconds = remember(songs) { songs.sumOf { it.durationSec } }
    val sourceKey = QueueSourceKey.remotePlaylist(state.summary.browseId)
    val isActiveQueue = activeSourceKey == sourceKey
    val coverUrl = remember(state.summary.thumbnailUrl) {
        Formatters.thumbnailUrlFor(state.summary.thumbnailUrl, 226)
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.content_back)
                )
            }
            Text(
                text = stringResource(R.string.search_filter_playlists),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongThumbnail(
                url = coverUrl,
                size = 108.dp,
                decodeSizePx = 226,
                cornerRadius = 16.dp
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.summary.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                SongSubtitleText(text = state.summary.author)
                Text(
                    text = playlistStatsText(songs.size, totalSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        DetailActionRow(
            playEnabled = songs.isNotEmpty() && !state.isLoading && !isPreparing,
            isActiveQueue = isActiveQueue,
            isPlaying = isPlaying,
            onPlayAll = { onPlay(false) },
            onShuffleAll = { onPlay(true) },
            onDownloadAll = if (songs.isNotEmpty()) {
                { viewModel.downloadRemotePlaylist() }
            } else {
                null
            },
            downloadEnabled = !isPreparing
        )
        if (isPreparing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
            Text(
                text = stringResource(R.string.search_playlist_preparing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        RemotePlaylistSongs(
            viewModel = viewModel,
            state = state,
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onRetry = onRetry,
            onLoadMore = onLoadMore,
            onAddToPlaylist = onAddToPlaylist,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

@Composable
private fun RemotePlaylistSongs(
    viewModel: MainViewModel,
    state: ExploreSearch.RemotePlaylistState,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val songs = state.songs
    val sourceKey = QueueSourceKey.remotePlaylist(state.summary.browseId)
    val bottomPadding = LocalBottomContentPadding.current
    when {
        state.isLoading -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.search_playlist_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        state.failed && songs.isEmpty() -> Column(
            modifier = modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.search_playlist_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.search_retry))
            }
        }
        songs.isEmpty() -> Box(modifier = modifier) {
            SectionEmptyState(stringResource(R.string.search_playlist_empty))
        }
        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = bottomPadding),
            cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
        ) {
            items(items = songs, key = { it.videoId }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentSongId,
                    isFavorite = song.videoId in favoriteIds,
                    isOffline = song.videoId in offlineIds,
                    onPlayClick = {
                        viewModel.playSongFromList(
                            song,
                            songs,
                            state.summary.title,
                            sourceKey
                        )
                    },
                    onFavoriteClick = { viewModel.toggleFavorite(song) },
                    onOfflineClick = { viewModel.toggleOfflineDownload(song) },
                    onAddPlaylistClick = { onAddToPlaylist(song) },
                    onPlayNextClick = { viewModel.playNextInQueue(song) },
                    onAddToQueueClick = { viewModel.addToQueue(song) },
                    downloadProgress = downloadProgress[song.videoId]
                )
            }
            if (state.canLoadMore) {
                item(key = "remote_playlist_more") {
                    LoadMoreFooter(
                        itemCount = songs.size,
                        isLoadingMore = state.isLoadingMore,
                        onLoadMore = onLoadMore
                    )
                }
            }
        }
    }
}
