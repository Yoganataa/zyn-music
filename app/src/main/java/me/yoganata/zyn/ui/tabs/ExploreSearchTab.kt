package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueSourceKey
import me.yoganata.zyn.ui.ExploreSearch
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.LocalCollectionPinActions
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.InlineEmptyState
import me.yoganata.zyn.ui.components.InlineSearchField
import me.yoganata.zyn.ui.components.LoadMoreFooter
import me.yoganata.zyn.ui.components.SectionEmptyState
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.SongSubtitleText
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.playlistStatsText
import me.yoganata.zyn.ui.components.rememberArtworkWash
import me.yoganata.zyn.util.Formatters
import kotlinx.coroutines.delay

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
    videos: List<Song>,
    albums: List<CollectionSummary>,
    artists: List<CollectionSummary>,
    playlists: List<PlaylistSummary>,
    featuredPlaylists: List<PlaylistSummary>,
    filter: ExploreSearch.Filter,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    remotePlaylist: ExploreSearch.RemotePlaylistState?,
    isPreparingPlaylist: Boolean,
    savedAlbumIds: Set<String>,
    savedArtistIds: Set<String>,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onFilterChange: (ExploreSearch.Filter) -> Unit,
    onLoadMore: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onOpenArtist: (PlaylistSummary) -> Unit,
    onClosePlaylist: () -> Unit,
    onLoadMorePlaylist: () -> Unit,
    onPlayPlaylist: (Boolean) -> Unit,
    onToggleSavedAlbum: (PlaylistSummary) -> Unit,
    onToggleSavedArtist: (PlaylistSummary) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val remote = remotePlaylist
    if (remote != null) {
        ExploreRemoteDetail(
            viewModel = viewModel,
            remote = remote,
            isPreparingPlaylist = isPreparingPlaylist,
            savedAlbumIds = savedAlbumIds,
            savedArtistIds = savedArtistIds,
            currentSongId = currentSongId,
            activeSourceKey = activeSourceKey,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onOpenPlaylist = onOpenPlaylist,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onClosePlaylist = onClosePlaylist,
            onLoadMorePlaylist = onLoadMorePlaylist,
            onPlayPlaylist = onPlayPlaylist,
            onToggleSavedAlbum = onToggleSavedAlbum,
            onToggleSavedArtist = onToggleSavedArtist,
            onAddToPlaylist = onAddToPlaylist
        )
        return
    }

    val listState = rememberLazyListState()
    val bottomPadding = LocalBottomContentPadding.current
    val sourceLabel = stringResource(R.string.explore_results_title, submittedQuery)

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
            onFilterChange = onFilterChange
        )
        exploreResults(
            viewModel = viewModel,
            songs = songs,
            videos = videos,
            albums = albums,
            artists = artists,
            playlists = playlists,
            featuredPlaylists = featuredPlaylists,
            filter = filter,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            sourceLabel = sourceLabel,
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onLoadMore = onLoadMore,
            onAddToPlaylist = onAddToPlaylist,
            onOpenPlaylist = onOpenPlaylist,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist
        )
    }
}

/** Loading bar, empty state, and the sections the active chip shows. */
private fun LazyListScope.exploreResults(
    viewModel: MainViewModel,
    songs: List<Song>,
    videos: List<Song>,
    albums: List<CollectionSummary>,
    artists: List<CollectionSummary>,
    playlists: List<PlaylistSummary>,
    featuredPlaylists: List<PlaylistSummary>,
    filter: ExploreSearch.Filter,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    sourceLabel: String,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onLoadMore: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onOpenArtist: (PlaylistSummary) -> Unit
) {
    val empty = when (filter) {
        ExploreSearch.Filter.ALL ->
            songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty()
        ExploreSearch.Filter.SONGS -> songs.isEmpty()
        ExploreSearch.Filter.VIDEOS -> videos.isEmpty()
        ExploreSearch.Filter.ALBUMS -> albums.isEmpty()
        ExploreSearch.Filter.ARTISTS -> artists.isEmpty()
        ExploreSearch.Filter.PLAYLISTS -> playlists.isEmpty()
        ExploreSearch.Filter.FEATURED -> featuredPlaylists.isEmpty()
    }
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
    if (filter == ExploreSearch.Filter.ALL ||
        filter == ExploreSearch.Filter.SONGS ||
        filter == ExploreSearch.Filter.VIDEOS
    ) {
        exploreSongResults(
            viewModel = viewModel,
            songs = if (filter == ExploreSearch.Filter.VIDEOS) videos else songs,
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
    if (filter == ExploreSearch.Filter.ALL ||
        filter == ExploreSearch.Filter.ARTISTS
    ) {
        exploreCollectionResults(
            collections = artists,
            filter = filter,
            collectionFilter = ExploreSearch.Filter.ARTISTS,
            titleRes = R.string.search_filter_artists,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            onOpenCollection = onOpenArtist
        )
    }
    if (filter == ExploreSearch.Filter.ALL ||
        filter == ExploreSearch.Filter.ALBUMS
    ) {
        exploreCollectionResults(
            collections = albums,
            filter = filter,
            collectionFilter = ExploreSearch.Filter.ALBUMS,
            titleRes = R.string.search_filter_albums,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            onOpenCollection = onOpenAlbum
        )
    }
    if (filter == ExploreSearch.Filter.ALL ||
        filter == ExploreSearch.Filter.PLAYLISTS
    ) {
        explorePlaylistResults(
            playlists = playlists,
            filter = filter,
            titleRes = R.string.search_filter_playlists,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            onOpenPlaylist = onOpenPlaylist
        )
    }
    if (filter == ExploreSearch.Filter.FEATURED) {
        explorePlaylistResults(
            playlists = featuredPlaylists,
            filter = filter,
            titleRes = R.string.search_filter_featured,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            onOpenPlaylist = onOpenPlaylist
        )
    }
}

/** Search field and result chips. */
private fun LazyListScope.exploreSearchChrome(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    filter: ExploreSearch.Filter,
    onFilterChange: (ExploreSearch.Filter) -> Unit
) {
    item(key = "explore_search") {
        ExploreSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = onSearch
        )
    }
    item(key = "explore_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExploreSearch.Filter.entries.forEach { entry ->
                FilterPill(
                    label = stringResource(entry.labelRes()),
                    selected = filter == entry,
                    onClick = { onFilterChange(entry) }
                )
            }
        }
    }
}

private fun ExploreSearch.Filter.labelRes(): Int = when (this) {
    ExploreSearch.Filter.ALL -> R.string.search_filter_all
    ExploreSearch.Filter.SONGS -> R.string.search_filter_songs
    ExploreSearch.Filter.VIDEOS -> R.string.search_filter_videos
    ExploreSearch.Filter.ALBUMS -> R.string.search_filter_albums
    ExploreSearch.Filter.ARTISTS -> R.string.search_filter_artists
    ExploreSearch.Filter.PLAYLISTS -> R.string.search_filter_playlists
    ExploreSearch.Filter.FEATURED -> R.string.search_filter_featured
}

/** Playlist cards in "Semua" and playlist rows in the Playlist chip. */
private fun LazyListScope.explorePlaylistResults(
    playlists: List<PlaylistSummary>,
    filter: ExploreSearch.Filter,
    titleRes: Int,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit
) {
    if (filter != ExploreSearch.Filter.ALL &&
        filter != ExploreSearch.Filter.PLAYLISTS &&
        filter != ExploreSearch.Filter.FEATURED
    ) {
        return
    }
    if (playlists.isEmpty()) return
    item(key = "explore_playlists_header_$titleRes") {
        SectionHeader(
            title = stringResource(titleRes),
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

/** Album or artist results: a carousel in All, rows in their own chip. */
private fun LazyListScope.exploreCollectionResults(
    collections: List<CollectionSummary>,
    filter: ExploreSearch.Filter,
    collectionFilter: ExploreSearch.Filter,
    titleRes: Int,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    onOpenCollection: (PlaylistSummary) -> Unit
) {
    if (filter != ExploreSearch.Filter.ALL && filter != collectionFilter) return
    if (collections.isEmpty()) return
    item(key = "explore_collections_header_$titleRes") {
        SectionHeader(
            title = stringResource(titleRes),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
    if (filter == ExploreSearch.Filter.ALL) {
        item(key = "explore_collections_row_$titleRes") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = collections, key = { it.browseId }) { collection ->
                    CollectionCard(
                        collection = collection,
                        onClick = { onOpenCollection(collection.asSummary()) }
                    )
                }
            }
        }
        return
    }
    items(items = collections, key = { it.browseId }) { collection ->
        CollectionResultRow(
            collection = collection,
            onClick = { onOpenCollection(collection.asSummary()) }
        )
    }
    if (canLoadMore) {
        item(key = "explore_collections_more_$titleRes") {
            LoadMoreFooter(
                itemCount = collections.size,
                isLoadingMore = isLoadingMore,
                onLoadMore = onLoadMore
            )
        }
    }
}

/** The collection page opens through the same summary shape as a playlist. */
private fun CollectionSummary.asSummary(): PlaylistSummary = PlaylistSummary(
    browseId = browseId,
    title = title,
    author = subtitle,
    subtitle = subtitle,
    thumbnailUrl = thumbnailUrl
)

@Composable
private fun CollectionCard(collection: CollectionSummary, onClick: () -> Unit) {
    val artist = collection.kind == CollectionSummary.Kind.ARTIST
    Column(
        modifier = Modifier
            .width(if (artist) 108.dp else 136.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        SongThumbnail(
            url = collection.thumbnailUrl,
            size = if (artist) 108.dp else 136.dp,
            cornerRadius = if (artist) 54.dp else 12.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = collection.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = collection.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CollectionResultRow(collection: CollectionSummary, onClick: () -> Unit) {
    val artist = collection.kind == CollectionSummary.Kind.ARTIST
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongThumbnail(
            url = collection.thumbnailUrl,
            size = 56.dp,
            cornerRadius = if (artist) 28.dp else 10.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = collection.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            SongSubtitleText(text = collection.subtitle)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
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
    if (filter != ExploreSearch.Filter.ALL &&
        filter != ExploreSearch.Filter.SONGS &&
        filter != ExploreSearch.Filter.VIDEOS
    ) {
        return
    }
    if (songs.isEmpty()) return
    item(key = "explore_songs_header") {
        SectionHeader(
            title = stringResource(
                if (filter == ExploreSearch.Filter.VIDEOS) {
                    R.string.search_filter_videos
                } else {
                    R.string.search_filter_songs
                }
            ),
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
    if (filter != ExploreSearch.Filter.ALL && canLoadMore) {
        item(key = "explore_songs_more") {
            LoadMoreFooter(
                itemCount = songs.size,
                isLoadingMore = isLoadingMore,
                onLoadMore = onLoadMore
            )
        }
    }
}

/**
 * Search field shared by the default Explore view and its results view.
 * [autoFocus] makes Explore open ready to type: the field takes focus and the
 * keyboard appears, since the tab has no dock and the field is the page.
 */
@Composable
internal fun ExploreSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    autoFocus: Boolean = false
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (!autoFocus) return@LaunchedEffect
        // The field joins composition inside a lazy item, so the IME can only
        // attach after this frame; focus first, then raise the keyboard.
        focusRequester.requestFocus()
        delay(120)
        keyboardController?.show()
    }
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
            .focusRequester(focusRequester)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

private val PlaylistCardClip = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

@Composable
private fun PlaylistCard(playlist: PlaylistSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(PlaylistCardClip)
            .clickable(onClick = onClick)
    ) {
        SongThumbnail(
            url = playlist.thumbnailUrl,
            size = 136.dp,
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

/** One overlay for the open playlist, album, or artist page. */
@Composable
internal fun ExploreRemoteDetail(
    viewModel: MainViewModel,
    remote: ExploreSearch.RemotePlaylistState,
    isPreparingPlaylist: Boolean,
    savedAlbumIds: Set<String>,
    savedArtistIds: Set<String>,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onOpenArtist: (PlaylistSummary) -> Unit,
    onClosePlaylist: () -> Unit,
    onLoadMorePlaylist: () -> Unit,
    onPlayPlaylist: (Boolean) -> Unit,
    onToggleSavedAlbum: (PlaylistSummary) -> Unit,
    onToggleSavedArtist: (PlaylistSummary) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    if (remote.kind == ExploreSearch.RemoteKind.ARTIST) {
        ArtistRemoteDetail(
            viewModel = viewModel,
            state = remote,
            isPreparing = isPreparingPlaylist,
            isSaved = remote.summary.browseId in savedArtistIds,
            currentSongId = currentSongId,
            activeSourceKey = activeSourceKey,
            isPlaying = isPlaying,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onBack = onClosePlaylist,
            onRetry = { onOpenArtist(remote.summary) },
            onPlay = onPlayPlaylist,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onToggleSaved = { onToggleSavedArtist(remote.summary) },
            onAddToPlaylist = onAddToPlaylist
        )
        return
    }
    RemotePlaylistDetail(
        viewModel = viewModel,
        state = remote,
        isPreparing = isPreparingPlaylist,
        saved = remote.summary.browseId in savedAlbumIds,
        currentSongId = currentSongId,
        activeSourceKey = activeSourceKey,
        isPlaying = isPlaying,
        favoriteIds = favoriteIds,
        offlineIds = offlineIds,
        downloadProgress = downloadProgress,
        onBack = onClosePlaylist,
        onRetry = {
            when (remote.kind) {
                ExploreSearch.RemoteKind.PLAYLIST -> onOpenPlaylist(remote.summary)
                ExploreSearch.RemoteKind.ALBUM -> onOpenAlbum(remote.summary)
                ExploreSearch.RemoteKind.ARTIST -> onOpenArtist(remote.summary)
            }
        },
        onLoadMore = onLoadMorePlaylist,
        onPlay = onPlayPlaylist,
        onToggleSaved = if (remote.kind == ExploreSearch.RemoteKind.ALBUM) {
            { onToggleSavedAlbum(remote.summary) }
        } else {
            null
        },
        onAddToPlaylist = onAddToPlaylist
    )
}

/** Back row, cover, title, author, and stats for an open remote collection. */
@Composable
private fun RemoteCollectionHeader(
    state: ExploreSearch.RemotePlaylistState,
    coverUrl: String,
    searchOpen: Boolean,
    saved: Boolean,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onShare: () -> Unit,
    onToggleSaved: (() -> Unit)?,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
) {
    val totalSeconds = remember(state.songs) { state.songs.sumOf { it.durationSec } }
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
            text = stringResource(
                when (state.kind) {
                    ExploreSearch.RemoteKind.PLAYLIST -> R.string.search_filter_playlists
                    ExploreSearch.RemoteKind.ALBUM -> R.string.search_filter_albums
                    ExploreSearch.RemoteKind.ARTIST -> R.string.search_filter_artists
                }
            ),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onToggleSearch, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (searchOpen) Icons.Default.Close else Icons.Outlined.Search,
                contentDescription = stringResource(R.string.playlist_search),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = stringResource(R.string.content_share),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onToggleSaved != null) {
            IconButton(onClick = onToggleSaved, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = stringResource(
                        if (saved) R.string.library_remove_album else R.string.library_save_album
                    ),
                    tint = if (saved) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        if (onTogglePin != null) {
            IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = stringResource(
                        if (pinned) R.string.collection_unpin else R.string.collection_pin
                    ),
                    tint = if (pinned) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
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
                text = playlistStatsText(state.songs.size, totalSeconds),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RemotePlaylistDetail(
    viewModel: MainViewModel,
    state: ExploreSearch.RemotePlaylistState,
    isPreparing: Boolean,
    saved: Boolean,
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
    onToggleSaved: (() -> Unit)?,
    onAddToPlaylist: (Song) -> Unit
) {
    val songs = state.songs
    val context = LocalContext.current
    val pinActions = LocalCollectionPinActions.current
    val pinTarget = state.kind == ExploreSearch.RemoteKind.ALBUM
    val pinned = pinTarget && pinActions.isAlbumPinned(state.summary.browseId)
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val sourceKey = when (state.kind) {
        ExploreSearch.RemoteKind.ARTIST -> QueueSourceKey.remoteArtist(state.summary.browseId)
        else -> QueueSourceKey.remotePlaylist(state.summary.browseId)
    }
    val isActiveQueue = activeSourceKey == sourceKey
    val coverUrl = remember(state.summary.thumbnailUrl) {
        Formatters.thumbnailUrlFor(state.summary.thumbnailUrl, 226)
    }
    val wash = rememberArtworkWash(coverUrl)
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (wash != null) Modifier.background(wash) else Modifier)
        ) {
            RemoteCollectionHeader(
                state = state,
                coverUrl = coverUrl,
                searchOpen = searchOpen,
                saved = saved,
                onBack = onBack,
                onToggleSearch = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                onShare = { shareRemoteCollection(context, state.summary, state.kind) },
                onToggleSaved = onToggleSaved,
                pinned = pinned,
                onTogglePin = if (pinTarget && saved) {
                    { pinActions.onToggleAlbum(state.summary.browseId) }
                } else {
                    null
                }
            )
            if (searchOpen) {
                InlineSearchField(
                    query = query,
                    placeholder = stringResource(R.string.playlist_search_hint),
                    onQueryChange = { query = it },
                    onClose = {
                        searchOpen = false
                        query = ""
                    }
                )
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
                downloadEnabled = !isPreparing,
                onSaveAll = if (state.kind == ExploreSearch.RemoteKind.PLAYLIST && songs.isNotEmpty()) {
                    // A community playlist has no library row, so Save copies it to
                    // a local playlist. Albums and artists are saved by the header
                    // bookmark instead; copying their songs to a playlist named
                    // after them was a second, different Save on the same screen.
                    { viewModel.saveRemoteCollectionToLibrary() }
                } else {
                    null
                },
                saveEnabled = !isPreparing
            )
        }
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
            query = query,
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
    query: String,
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
    val visible = remember(songs, query) {
        val term = query.trim()
        if (term.isEmpty()) {
            songs
        } else {
            songs.filter {
                it.title.contains(term, ignoreCase = true) ||
                    it.artist.contains(term, ignoreCase = true)
            }
        }
    }
    val sourceKey = when (state.kind) {
        ExploreSearch.RemoteKind.ARTIST -> QueueSourceKey.remoteArtist(state.summary.browseId)
        else -> QueueSourceKey.remotePlaylist(state.summary.browseId)
    }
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
        visible.isEmpty() -> Box(modifier = modifier) {
            SectionEmptyState(
                stringResource(
                    if (songs.isEmpty()) {
                        R.string.search_playlist_empty
                    } else {
                        R.string.playlist_search_no_match
                    }
                )
            )
        }
        else -> LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = bottomPadding),
            cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
        ) {
            items(items = visible, key = { it.videoId }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentSongId,
                    isFavorite = song.videoId in favoriteIds,
                    isOffline = song.videoId in offlineIds,
                    onPlayClick = {
                        viewModel.playSongFromList(
                            song,
                            visible,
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

/** Shares the open remote collection with its closest YouTube Music link. */
internal fun shareRemoteCollection(
    context: android.content.Context,
    summary: PlaylistSummary,
    kind: ExploreSearch.RemoteKind
) {
    val link = when (kind) {
        ExploreSearch.RemoteKind.PLAYLIST ->
            "https://music.youtube.com/playlist?list=${summary.browseId.removePrefix("VL")}"
        ExploreSearch.RemoteKind.ALBUM ->
            "https://music.youtube.com/search?q=${android.net.Uri.encode(summary.title)}"
        ExploreSearch.RemoteKind.ARTIST ->
            "https://music.youtube.com/channel/${summary.browseId}"
    }
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            android.content.Intent.EXTRA_TEXT,
            "${summary.title}\n$link"
        )
    }
    context.startActivity(android.content.Intent.createChooser(send, null))
}
