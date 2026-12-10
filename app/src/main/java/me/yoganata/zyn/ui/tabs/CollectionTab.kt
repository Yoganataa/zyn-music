package me.yoganata.zyn.ui.tabs

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueSourceKey
import me.yoganata.zyn.ui.components.SectionEmptyState
import me.yoganata.zyn.ui.components.SongListState
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.playlistStatsText
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.SECTION_HUB
import me.yoganata.zyn.ui.SECTION_PLAYLISTS
import me.yoganata.zyn.ui.SECTION_FAVORITES
import me.yoganata.zyn.ui.SECTION_OFFLINE
import me.yoganata.zyn.ui.SECTION_HISTORY
import me.yoganata.zyn.ui.components.BrandHeader

@Composable
internal fun CollectionTab(
    viewModel: MainViewModel,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {},
    section: Int,
    selectedPlaylistId: Long,
    favorites: List<Song>,
    history: List<Song>,
    playlists: List<PlaylistWithSongs>,
    offlineSongs: List<Song>,
    currentSongId: String?,
    activeSourceKey: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onSectionChange: (Int) -> Unit,
    onBack: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val favoritesLabel = stringResource(R.string.tab_favorites)
    val offlineLabel = stringResource(R.string.tab_offline)
    val historyLabel = stringResource(R.string.tab_history)
    val songListState = SongListState(currentSongId, favoriteIds, offlineIds, downloadProgress)
    SectionTransition(section, selectedPlaylistId) {
        when (section) {
            SECTION_HUB -> CollectionHub(
                playlists = playlists,
                favorites = favorites,
                offlineSongs = offlineSongs,
                history = history,
                onOpenSection = onSectionChange,
                onOpenPlaylist = onSelectPlaylist,
                onNewPlaylist = onNewPlaylist,
                onOpenSettings = onOpenSettings,
                updateVersion = updateVersion,
                updateState = updateState,
                onOpenUpdate = onOpenUpdate
            )
            SECTION_PLAYLISTS -> {
                val active = playlists.firstOrNull { it.playlist.playlistId == selectedPlaylistId }
                if (active == null) {
                    PlaylistListContent(
                        playlists = playlists,
                        onBack = onBack,
                        onOpenPlaylist = onSelectPlaylist,
                        onNewPlaylist = onNewPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist
                    )
                } else {
                    val sourceKey = QueueSourceKey.localPlaylist(active.playlist.playlistId)
                    PlaylistDetailContent(
                        playlist = active,
                        state = songListState,
                        isActiveQueue = activeSourceKey == sourceKey,
                        isPlaying = isPlaying,
                        onBack = { onSelectPlaylist(-1L) },
                        onPlayAll = { songs ->
                            viewModel.playAll(songs, active.playlist.name, sourceKey)
                        },
                        onPlayAllShuffled = { songs ->
                            viewModel.playAllShuffled(songs, active.playlist.name, sourceKey)
                        },
                        onDownloadAll = viewModel::downloadAllSongs,
                        onPlaySong = { song, songs ->
                            viewModel.playSongFromList(song, songs, active.playlist.name, sourceKey)
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleOffline = viewModel::toggleOfflineDownload,
                        onAddToPlaylist = onAddToPlaylist,
                        onPlayNext = viewModel::playNextInQueue,
                        onAddToQueue = viewModel::addToQueue,
                        onDelete = {
                            viewModel.deletePlaylist(active.playlist.playlistId)
                            onSelectPlaylist(-1L)
                        }
                    )
                }
            }
            SECTION_FAVORITES -> SongCollectionDetailSection(
                viewModel = viewModel,
                title = favoritesLabel,
                songs = favorites,
                emptyText = stringResource(R.string.empty_favorites),
                state = songListState,
                sourceKey = QueueSourceKey.FAVORITES,
                isActiveQueue = activeSourceKey == QueueSourceKey.FAVORITES,
                isPlaying = isPlaying,
                onDownloadAll = viewModel::downloadAllSongs,
                onBack = onBack,
                onAddToPlaylist = onAddToPlaylist
            )
            SECTION_OFFLINE -> SongCollectionDetailSection(
                viewModel = viewModel,
                title = offlineLabel,
                songs = offlineSongs,
                emptyText = stringResource(R.string.empty_offline),
                state = songListState,
                sourceKey = QueueSourceKey.OFFLINE,
                isActiveQueue = activeSourceKey == QueueSourceKey.OFFLINE,
                isPlaying = isPlaying,
                onDownloadAll = null,
                onBack = onBack,
                onAddToPlaylist = onAddToPlaylist
            )
            else -> SongCollectionDetailSection(
                viewModel = viewModel,
                title = historyLabel,
                songs = history,
                emptyText = stringResource(R.string.empty_history),
                state = songListState,
                sourceKey = QueueSourceKey.HISTORY,
                isActiveQueue = activeSourceKey == QueueSourceKey.HISTORY,
                isPlaying = isPlaying,
                onDownloadAll = null,
                onBack = onBack,
                onAddToPlaylist = onAddToPlaylist
            )
        }
    }
}

/** Favorites, Offline, and History share one detail layout and its queue key. */
@Composable
private fun SongCollectionDetailSection(
    viewModel: MainViewModel,
    title: String,
    songs: List<Song>,
    emptyText: String,
    state: SongListState,
    sourceKey: String,
    isActiveQueue: Boolean,
    isPlaying: Boolean,
    onDownloadAll: ((List<Song>) -> Unit)?,
    onBack: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    SongCollectionDetail(
        title = title,
        songs = songs,
        emptyText = emptyText,
        state = state,
        showDownload = onDownloadAll != null,
        isActiveQueue = isActiveQueue,
        isPlaying = isPlaying,
        onBack = onBack,
        onPlayAll = { viewModel.playAll(it, title, sourceKey) },
        onPlayAllShuffled = { viewModel.playAllShuffled(it, title, sourceKey) },
        onDownloadAll = onDownloadAll,
        onPlaySong = { song, list ->
            viewModel.playSongFromList(song, list, title, sourceKey)
        },
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleOffline = viewModel::toggleOfflineDownload,
        onAddToPlaylist = onAddToPlaylist,
        onPlayNext = viewModel::playNextInQueue,
        onAddToQueue = viewModel::addToQueue
    )
}

/**
 * Fades and shifts the incoming collection section, then hands composition to
 * [content]. Only the incoming section is composed; a crossfade of both would
 * double the layout work on low-end devices.
 */
@Composable
private fun SectionTransition(
    section: Int,
    playlistId: Long,
    content: @Composable () -> Unit
) {
    val motion = LocalMotion.current
    val states = rememberSaveableStateHolder()
    var lastSection by remember { mutableIntStateOf(section) }
    val forward = section > lastSection ||
        (section == SECTION_PLAYLISTS && playlistId >= 0)
    val slidePx = with(LocalDensity.current) { motion.slide.dp.roundToPx() }
    val progress = remember(section, playlistId) {
        Animatable(if (motion.enabled) 0f else 1f)
    }
    LaunchedEffect(section, playlistId) {
        if (motion.enabled) progress.animateTo(1f, motion.spec(motion.medium))
        lastSection = section
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val value = progress.value
                alpha = if (motion.lite) 1f else 0.35f + 0.65f * value
                translationX = (1f - value) * slidePx * if (forward) 1 else -1
            }
    ) {
        states.SaveableStateProvider("$section-$playlistId") { content() }
    }
}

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
private fun CollectionHub(
    playlists: List<PlaylistWithSongs>,
    favorites: List<Song>,
    offlineSongs: List<Song>,
    history: List<Song>,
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
    val historyCountText = pluralStringResource(R.plurals.playlist_song_count, history.size, history.size)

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
        item(key = "collection_cards_top") {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
        }
        item(key = "collection_cards_bottom") {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CollectionCard(
                    title = stringResource(R.string.tab_offline),
                    countText = offlineCountText,
                    icon = Icons.Default.DownloadDone,
                    colors = OfflineGradient,
                    onClick = { onOpenSection(SECTION_OFFLINE) },
                    modifier = Modifier.weight(1f)
                )
                CollectionCard(
                    title = stringResource(R.string.tab_history),
                    countText = historyCountText,
                    icon = Icons.Default.History,
                    colors = HistoryGradient,
                    onClick = { onOpenSection(SECTION_HISTORY) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "collection_playlists_header") {
            SectionHeader(
                title = stringResource(R.string.tab_playlists),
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

@Composable
private fun PlaylistListContent(
    playlists: List<PlaylistWithSongs>,
    onBack: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit
) {
    val bottomPadding = LocalBottomContentPadding.current
    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = stringResource(R.string.tab_playlists),
            subtitle = pluralStringResource(R.plurals.collection_playlist_count, playlists.size, playlists.size),
            onBack = onBack,
            onAdd = onNewPlaylist
        )
        if (playlists.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.collection_no_playlists),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onNewPlaylist) {
                    Text(stringResource(R.string.playlist_create))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding),
                cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
            ) {
                items(
                    items = playlists,
                    key = { it.playlist.playlistId }
                ) { playlist ->
                    PlaylistRow(
                        playlist = playlist,
                        onClick = { onOpenPlaylist(playlist.playlist.playlistId) },
                        onDelete = { onDeletePlaylist(playlist.playlist.playlistId) },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    playlist: PlaylistWithSongs,
    state: SongListState,
    isActiveQueue: Boolean,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onPlayAllShuffled: (List<Song>) -> Unit,
    onDownloadAll: (List<Song>) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onDelete: () -> Unit
) {
    val songs = remember(playlist.songs) { playlist.songs.map { it.toSong() } }
    val totalSeconds = remember(songs) { songs.sumOf { it.durationSec } }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = playlist.playlist.name,
            subtitle = playlistStatsText(songs.size, totalSeconds),
            onBack = onBack,
            onDelete = onDelete
        )
        DetailActionRow(
            playEnabled = songs.isNotEmpty(),
            isActiveQueue = isActiveQueue,
            isPlaying = isPlaying,
            onPlayAll = { onPlayAll(songs) },
            onShuffleAll = { onPlayAllShuffled(songs) },
            onDownloadAll = if (songs.isNotEmpty()) {
                { onDownloadAll(songs) }
            } else {
                null
            }
        )
        SongListContent(
            songs = songs,
            state = state,
            emptyText = stringResource(R.string.empty_playlist),
            onPlaySong = { song -> onPlaySong(song, songs) },
            onToggleFavorite = onToggleFavorite,
            onToggleOffline = onToggleOffline,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SongCollectionDetail(
    title: String,
    songs: List<Song>,
    emptyText: String,
    state: SongListState,
    showDownload: Boolean,
    isActiveQueue: Boolean,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onPlayAllShuffled: (List<Song>) -> Unit,
    onDownloadAll: ((List<Song>) -> Unit)?,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit
) {
    val visibleSongs = remember(songs) { songs.distinctBy { it.videoId } }
    val totalSeconds = remember(visibleSongs) { visibleSongs.sumOf { it.durationSec } }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = title,
            subtitle = playlistStatsText(visibleSongs.size, totalSeconds),
            onBack = onBack
        )
        DetailActionRow(
            playEnabled = visibleSongs.isNotEmpty(),
            isActiveQueue = isActiveQueue,
            isPlaying = isPlaying,
            onPlayAll = { onPlayAll(visibleSongs) },
            onShuffleAll = { onPlayAllShuffled(visibleSongs) },
            onDownloadAll = if (showDownload && visibleSongs.isNotEmpty()) {
                { onDownloadAll?.invoke(visibleSongs) }
            } else {
                null
            }
        )
        SongListContent(
            songs = visibleSongs,
            state = state,
            emptyText = emptyText,
            onPlaySong = { song -> onPlaySong(song, visibleSongs) },
            onToggleFavorite = onToggleFavorite,
            onToggleOffline = onToggleOffline,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            modifier = Modifier.weight(1f)
        )
    }
}

/* ------------------------------------------------------------------ */
/* Shared components                                                   */
/* ------------------------------------------------------------------ */

@Composable
private fun PlaylistRow(
    playlist: PlaylistWithSongs,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(PlaylistGradient)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.playlist.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(R.plurals.playlist_song_count, playlist.songs.size, playlist.songs.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 8.dp, end = 2.dp)
                .size(18.dp)
        )
        if (onDelete != null) {
            var showMenu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.player_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_delete)) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun DetailHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onAdd: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.content_back)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onAdd != null) {
            IconButton(onClick = onAdd, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.playlist_create),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.content_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun DetailActionRow(
    playEnabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onDownloadAll: (() -> Unit)?,
    isActiveQueue: Boolean = false,
    isPlaying: Boolean = false,
    downloadEnabled: Boolean = true
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onPlayAll,
            enabled = playEnabled,
            shape = RoundedCornerShape(50)
        ) {
            Icon(
                imageVector = if (isActiveQueue && isPlaying) {
                    Icons.Default.Pause
                } else {
                    Icons.Default.PlayArrow
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(
                    when {
                        isActiveQueue && isPlaying -> R.string.collection_pause
                        isActiveQueue -> R.string.collection_resume
                        else -> R.string.collection_play_all
                    }
                )
            )
        }
        OutlinedButton(
            onClick = onShuffleAll,
            enabled = playEnabled,
            shape = RoundedCornerShape(50)
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.collection_shuffle))
        }
        if (onDownloadAll != null) {
            OutlinedButton(
                onClick = onDownloadAll,
                enabled = downloadEnabled,
                shape = RoundedCornerShape(50)
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.playlist_download_all))
            }
        }
    }
}

@Composable
private fun SongListContent(
    songs: List<Song>,
    state: SongListState,
    emptyText: String,
    onPlaySong: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val bottomPadding = LocalBottomContentPadding.current
    if (songs.isEmpty()) {
        Box(modifier = modifier.fillMaxSize()) {
            SectionEmptyState(emptyText)
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        // Precompose about two rows ahead so the first scroll stays smooth.
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        items(items = songs, key = { it.videoId }) { song ->
            SongRow(
                song = song,
                isCurrent = song.videoId == state.currentSongId,
                isFavorite = song.videoId in state.favoriteIds,
                isOffline = song.videoId in state.offlineIds,
                onPlayClick = { onPlaySong(song) },
                onFavoriteClick = { onToggleFavorite(song) },
                onOfflineClick = { onToggleOffline(song) },
                onAddPlaylistClick = { onAddToPlaylist(song) },
                onPlayNextClick = { onPlayNext(song) },
                onAddToQueueClick = { onAddToQueue(song) },
                downloadProgress = state.downloadProgress[song.videoId]
            )
        }
    }
}
