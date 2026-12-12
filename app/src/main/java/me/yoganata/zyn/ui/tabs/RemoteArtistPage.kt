package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.ArtistPageLayout
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.model.asPlaylistSummary
import me.yoganata.zyn.data.remote.ArtistBrowsePage
import me.yoganata.zyn.player.QueueSourceKey
import me.yoganata.zyn.ui.ExploreSearch
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.LocalCollectionPinActions
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.components.SectionEmptyState
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.coverImageRequest
import me.yoganata.zyn.ui.theme.LocalArtistPageLayout
import me.yoganata.zyn.ui.theme.LocalLiteMode
import me.yoganata.zyn.util.Formatters
import kotlin.math.roundToInt

/**
 * The full artist page: header facts, every top song, album and single
 * shelves, similar artists, and the About text. Opening a card replaces this
 * page; Back returns to it through the remote page stack in `ExploreSearch`.
 */
@Composable
internal fun ArtistRemoteDetail(
    viewModel: MainViewModel,
    state: ExploreSearch.RemotePlaylistState,
    isPreparing: Boolean,
    isSaved: Boolean,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: (Boolean) -> Unit,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onOpenArtist: (PlaylistSummary) -> Unit,
    onToggleSaved: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val page = state.artistPage
    val context = LocalContext.current
    val pinActions = LocalCollectionPinActions.current
    val pinned = isSaved && pinActions.isArtistPinned(state.summary.browseId)
    val togglePin: (() -> Unit)? = if (isSaved) {
        { pinActions.onToggleArtist(state.summary.browseId) }
    } else {
        null
    }
    val share = {
        shareRemoteCollection(context, state.summary, ExploreSearch.RemoteKind.ARTIST)
    }
    if (page == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArtistTopBar(
                onBack = onBack,
                isSaved = isSaved,
                onShare = share,
                onToggleSaved = onToggleSaved,
                backgroundAlpha = { 1f },
                pinned = pinned,
                onTogglePin = togglePin
            )
            if (state.isLoading) ArtistLoading() else ArtistFailed(onRetry)
        }
        return
    }
    ArtistBody(
        viewModel = viewModel,
        state = state,
        page = page,
        isPreparing = isPreparing,
        isSaved = isSaved,
        pinned = pinned,
        onTogglePin = togglePin,
        currentSongId = currentSongId,
        activeSourceKey = activeSourceKey,
        isPlaying = isPlaying,
        favoriteIds = favoriteIds,
        offlineIds = offlineIds,
        downloadProgress = downloadProgress,
        onBack = onBack,
        onShare = share,
        onToggleSaved = onToggleSaved,
        onPlay = onPlay,
        onOpenAlbum = onOpenAlbum,
        onOpenArtist = onOpenArtist,
        onAddToPlaylist = onAddToPlaylist
    )
}

@Composable
private fun ArtistTopBar(
    onBack: () -> Unit,
    isSaved: Boolean,
    onShare: () -> Unit,
    onToggleSaved: () -> Unit,
    backgroundAlpha: () -> Float,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
) {
    val background = MaterialTheme.colorScheme.background
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(background.copy(alpha = backgroundAlpha()))
            }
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
            text = stringResource(R.string.search_filter_artists),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = stringResource(R.string.content_share),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onToggleSaved, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = stringResource(
                    if (isSaved) R.string.library_remove_artist else R.string.library_save_artist
                ),
                tint = if (isSaved) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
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
}

@Composable
private fun ArtistLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
}

@Composable
private fun ArtistFailed(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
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
}

@Composable
private fun ArtistBody(
    viewModel: MainViewModel,
    state: ExploreSearch.RemotePlaylistState,
    page: ArtistBrowsePage,
    isPreparing: Boolean,
    isSaved: Boolean,
    pinned: Boolean,
    onTogglePin: (() -> Unit)?,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onToggleSaved: () -> Unit,
    onPlay: (Boolean) -> Unit,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onOpenArtist: (PlaylistSummary) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val songs = state.songs
    var showAllSongs by rememberSaveable { mutableStateOf(false) }
    val visibleSongs = if (showAllSongs) songs else songs.take(ARTIST_TOP_SONGS_PREVIEW)
    val sourceKey = QueueSourceKey.remoteArtist(state.summary.browseId)
    val bottomPadding = LocalBottomContentPadding.current
    val listState = rememberLazyListState()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val liteMode = LocalLiteMode.current
    val compact = LocalArtistPageLayout.current == ArtistPageLayout.COMPACT
    val heroWidthPx = with(density) {
        configuration.screenWidthDp.dp.roundToPx()
    }.coerceAtMost(if (liteMode) ARTIST_HERO_DECODE_LITE_PX else ARTIST_HERO_DECODE_PX)
    val heroHeightPx = (heroWidthPx / ARTIST_HERO_ASPECT).roundToInt()
    val coverUrl = remember(page.thumbnailUrl, heroWidthPx) {
        Formatters.thumbnailUrlFor(page.thumbnailUrl, heroWidthPx, heroHeightPx)
    }
    // The wide banner square-cropped cuts the subject, so the compact avatar
    // uses the square thumbnail from the search result when it is available.
    val avatarSource = state.summary.thumbnailUrl.ifBlank { page.thumbnailUrl }
    val avatarUrl = remember(avatarSource) {
        Formatters.thumbnailUrlFor(avatarSource, 226)
    }
    // The bar stays transparent over the artwork and turns solid as the hero
    // scrolls away, so the image can run to the top edge like the player.
    val heroLayoutHeightPx = with(density) {
        (configuration.screenWidthDp.dp / ARTIST_HERO_ASPECT).toPx()
    }.coerceAtLeast(1f)
    val barAlpha = {
        if (listState.firstVisibleItemIndex > 0) {
            1f
        } else {
            (listState.firstVisibleItemScrollOffset / heroLayoutHeightPx).coerceIn(0f, 1f)
        }
    }
    val content: LazyListScope.() -> Unit = {
        item(key = "artist_hero") {
            if (compact) {
                ArtistCompactHero(
                    name = page.name,
                    subtitle = page.subtitle,
                    avatarUrl = avatarUrl
                )
            } else {
                ArtistHero(
                    name = page.name,
                    subtitle = page.subtitle,
                    coverUrl = coverUrl,
                    decodePx = heroWidthPx
                )
            }
        }
        artistActions(
            viewModel = viewModel,
            songs = songs,
            isPreparing = isPreparing,
            activeSourceKey = activeSourceKey,
            sourceKey = sourceKey,
            isPlaying = isPlaying,
            onPlay = onPlay
        )
        artistTopSongs(
            viewModel = viewModel,
            songs = visibleSongs,
            canShowMore = songs.size > ARTIST_TOP_SONGS_PREVIEW,
            showAll = showAllSongs,
            onToggleShowAll = { showAllSongs = !showAllSongs },
            sourceLabel = page.name,
            sourceKey = sourceKey,
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            onAddToPlaylist = onAddToPlaylist
        )
        artistShelves(
            page = page,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist
        )
    }
    if (compact) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArtistTopBar(
                onBack = onBack,
                isSaved = isSaved,
                onShare = onShare,
                onToggleSaved = onToggleSaved,
                backgroundAlpha = { 1f },
                pinned = pinned,
                onTogglePin = onTogglePin
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp),
                content = content
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp),
                content = content
            )
            ArtistTopBar(
                onBack = onBack,
                isSaved = isSaved,
                onShare = onShare,
                onToggleSaved = onToggleSaved,
                backgroundAlpha = barAlpha,
                pinned = pinned,
                onTogglePin = onTogglePin
            )
        }
    }
}

/** Play, Shuffle, Download, and the preparation bar for one artist. */
private fun LazyListScope.artistActions(
    viewModel: MainViewModel,
    songs: List<Song>,
    isPreparing: Boolean,
    activeSourceKey: String?,
    sourceKey: String,
    isPlaying: Boolean,
    onPlay: (Boolean) -> Unit
) {
    item(key = "artist_actions") {
        DetailActionRow(
            playEnabled = songs.isNotEmpty() && !isPreparing,
            isActiveQueue = activeSourceKey == sourceKey,
            isPlaying = isPlaying,
            onPlayAll = { onPlay(false) },
            onShuffleAll = { onPlay(true) },
            onDownloadAll = if (songs.isNotEmpty()) {
                { viewModel.downloadRemotePlaylist() }
            } else {
                null
            },
            downloadEnabled = !isPreparing
            // No Save here: the header bookmark follows the artist. Copying
            // the top songs into a playlist named after the artist gave a
            // second, different Save with a misleading result message.
        )
    }
    if (isPreparing) {
        item(key = "artist_preparing") {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Top songs: the full list, or an empty note when the page has none. */
private fun LazyListScope.artistTopSongs(
    viewModel: MainViewModel,
    songs: List<Song>,
    canShowMore: Boolean,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    sourceLabel: String,
    sourceKey: String,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onAddToPlaylist: (Song) -> Unit
) {
    if (songs.isEmpty()) {
        item(key = "artist_songs_empty") {
            Box(modifier = Modifier.fillMaxWidth()) {
                SectionEmptyState(stringResource(R.string.search_playlist_empty))
            }
        }
        return
    }
    item(key = "artist_songs_header") {
        SectionHeader(
            title = stringResource(R.string.artist_top_songs),
            actionLabel = if (canShowMore) {
                stringResource(if (showAll) R.string.artist_show_less else R.string.artist_show_all)
            } else {
                null
            },
            onAction = if (canShowMore) onToggleShowAll else null,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
    items(items = songs, key = { "artist_song_${it.videoId}" }) { song ->
        SongRow(
            song = song,
            isCurrent = song.videoId == currentSongId,
            isFavorite = song.videoId in favoriteIds,
            isOffline = song.videoId in offlineIds,
            onPlayClick = {
                viewModel.playSongFromList(song, songs, sourceLabel, sourceKey)
            },
            onFavoriteClick = { viewModel.toggleFavorite(song) },
            onOfflineClick = { viewModel.toggleOfflineDownload(song) },
            onAddPlaylistClick = { onAddToPlaylist(song) },
            onPlayNextClick = { viewModel.playNextInQueue(song) },
            onAddToQueueClick = { viewModel.addToQueue(song) },
            downloadProgress = downloadProgress[song.videoId]
        )
    }
}

/** Album, single, similar-artist, and About rows in the order YouTube uses. */
private fun LazyListScope.artistShelves(
    page: ArtistBrowsePage,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onOpenArtist: (PlaylistSummary) -> Unit
) {
    if (page.albums.isNotEmpty()) {
        item(key = "artist_albums") {
            ArtistCollectionShelf(
                title = stringResource(R.string.artist_albums),
                collections = page.albums,
                round = false,
                onOpen = onOpenAlbum
            )
        }
    }
    if (page.singles.isNotEmpty()) {
        item(key = "artist_singles") {
            ArtistCollectionShelf(
                title = stringResource(R.string.artist_singles),
                collections = page.singles,
                round = false,
                onOpen = onOpenAlbum
            )
        }
    }
    if (page.similarArtists.isNotEmpty()) {
        item(key = "artist_similar") {
            ArtistCollectionShelf(
                title = stringResource(R.string.artist_similar),
                collections = page.similarArtists,
                round = true,
                onOpen = onOpenArtist
            )
        }
    }
    if (page.description.isNotBlank()) {
        item(key = "artist_about") {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                SectionHeader(title = stringResource(R.string.artist_about))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = page.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Compact artist header: circular avatar centered over the page background. */
@Composable
private fun ArtistCompactHero(
    name: String,
    subtitle: String,
    avatarUrl: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SongThumbnail(
            url = avatarUrl,
            size = 132.dp,
            cornerRadius = 66.dp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Full-width artist banner that fades into the page and carries the name. */
@Composable
private fun ArtistHero(
    name: String,
    subtitle: String,
    coverUrl: String,
    decodePx: Int
) {
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ARTIST_HERO_ASPECT)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = coverImageRequest(coverUrl, decodePx),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // The top bar floats on the artwork, so the top needs its own scrim.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Transparent
                    )
                )
        )
        // The banner ends inside the page color, never on a hard image edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.48f to Color.Transparent,
                        1f to background
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtistCollectionShelf(
    title: String,
    collections: List<CollectionSummary>,
    round: Boolean,
    onOpen: (PlaylistSummary) -> Unit
) {
    Column(modifier = Modifier.padding(top = 6.dp)) {
        SectionHeader(
            title = title,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = collections, key = { it.browseId }) { collection ->
                CollectionCard(
                    collection = collection,
                    round = round,
                    onClick = { onOpen(collection.asPlaylistSummary()) }
                )
            }
        }
    }
}

@Composable
internal fun CollectionCard(
    collection: CollectionSummary,
    round: Boolean,
    onClick: () -> Unit
) {
    val size = if (round) 108.dp else 136.dp
    Column(
        modifier = Modifier
            .width(size)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        SongThumbnail(
            url = collection.thumbnailUrl,
            size = size,
            cornerRadius = if (round) size / 2 else 12.dp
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

private const val ARTIST_TOP_SONGS_PREVIEW = 5

/** The artist header artwork is a 12:5 banner, so the page uses the same ratio. */
private const val ARTIST_HERO_ASPECT = 12f / 5f
private const val ARTIST_HERO_DECODE_PX = 1080
private const val ARTIST_HERO_DECODE_LITE_PX = 720

