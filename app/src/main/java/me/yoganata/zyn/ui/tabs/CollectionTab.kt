package me.yoganata.zyn.ui.tabs

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.local.LibraryPinEntity
import me.yoganata.zyn.data.local.LibraryPins
import me.yoganata.zyn.data.local.PlaylistSongEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.orderedSongs
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.player.QueueSourceKey
import me.yoganata.zyn.ui.components.CollectionEmptyNote
import me.yoganata.zyn.ui.components.CollectionHero
import me.yoganata.zyn.ui.components.CollectionHeroChrome
import me.yoganata.zyn.ui.components.InlineSearchField
import me.yoganata.zyn.ui.components.PlaylistMosaic
import me.yoganata.zyn.ui.components.SongListState
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.playlistStatsText
import me.yoganata.zyn.ui.components.rememberCollectionHeroChrome
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.LocalCollectionPinActions
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.ExploreSearch
import me.yoganata.zyn.ui.CollectionSortOrder
import me.yoganata.zyn.ui.SECTION_HUB
import me.yoganata.zyn.ui.SECTION_PLAYLISTS
import me.yoganata.zyn.ui.SECTION_FAVORITES
import me.yoganata.zyn.ui.SECTION_OFFLINE
import me.yoganata.zyn.ui.SECTION_HISTORY
import me.yoganata.zyn.ui.SECTION_ALBUMS
import me.yoganata.zyn.ui.SECTION_ARTISTS
import me.yoganata.zyn.ui.SECTION_LOCAL
import me.yoganata.zyn.ui.sortAlbums
import me.yoganata.zyn.ui.sortArtists
import me.yoganata.zyn.ui.sortPlaylists
import me.yoganata.zyn.ui.sortSongs
import me.yoganata.zyn.ui.sheets.AppBottomSheet
import me.yoganata.zyn.ui.sheets.PlaylistDetailDialogs
import me.yoganata.zyn.ui.sheets.SheetHeader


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
    localSongs: List<Song>,
    localLibraryGranted: Boolean,
    isScanningLocalLibrary: Boolean,
    albums: List<LibraryAlbumEntity>,
    artists: List<LibraryArtistEntity>,
    pins: List<LibraryPinEntity>,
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
    onSectionChange: (Int) -> Unit,
    onBack: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenRemoteAlbum: (PlaylistSummary) -> Unit,
    onOpenRemoteArtist: (PlaylistSummary) -> Unit,
    onCloseRemotePlaylist: () -> Unit,
    onLoadMoreRemotePlaylist: () -> Unit,
    onPlayRemotePlaylist: (Boolean) -> Unit,
    onToggleSavedAlbum: (PlaylistSummary) -> Unit,
    onToggleSavedArtist: (PlaylistSummary) -> Unit,
    onOpenDownloadManager: () -> Unit
) {
    val favoritesLabel = stringResource(R.string.tab_favorites)
    val offlineLabel = stringResource(R.string.tab_offline)
    val historyLabel = stringResource(R.string.tab_history)
    val songListState = SongListState(currentSongId, favoriteIds, offlineIds, downloadProgress)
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
            onOpenPlaylist = {},
            onOpenAlbum = onOpenRemoteAlbum,
            onOpenArtist = onOpenRemoteArtist,
            onClosePlaylist = onCloseRemotePlaylist,
            onLoadMorePlaylist = onLoadMoreRemotePlaylist,
            onPlayPlaylist = onPlayRemotePlaylist,
            onToggleSavedAlbum = onToggleSavedAlbum,
            onToggleSavedArtist = onToggleSavedArtist,
            onAddToPlaylist = onAddToPlaylist
        )
        return
    }
    SectionTransition(section, selectedPlaylistId) {
        CollectionSection(
            viewModel = viewModel,
            section = section,
            selectedPlaylistId = selectedPlaylistId,
            favorites = favorites,
            history = history,
            playlists = playlists,
            offlineSongs = offlineSongs,
            localSongs = localSongs,
            localLibraryGranted = localLibraryGranted,
            isScanningLocalLibrary = isScanningLocalLibrary,
            albums = albums,
            artists = artists,
            pins = pins,
            songListState = songListState,
            activeSourceKey = activeSourceKey,
            isPlaying = isPlaying,
            onSectionChange = onSectionChange,
            onBack = onBack,
            onSelectPlaylist = onSelectPlaylist,
            onNewPlaylist = onNewPlaylist,
            onOpenSettings = onOpenSettings,
            onAddToPlaylist = onAddToPlaylist,
            updateVersion = updateVersion,
            updateState = updateState,
            onOpenUpdate = onOpenUpdate,
            onOpenRemoteAlbum = onOpenRemoteAlbum,
            onOpenRemoteArtist = onOpenRemoteArtist,
            onOpenDownloadManager = onOpenDownloadManager
        )
    }
}

/** Routes one collection section; the shell above only owns the remote overlay. */
@Composable
private fun CollectionSection(
    viewModel: MainViewModel,
    section: Int,
    selectedPlaylistId: Long,
    favorites: List<Song>,
    history: List<Song>,
    playlists: List<PlaylistWithSongs>,
    offlineSongs: List<Song>,
    localSongs: List<Song>,
    localLibraryGranted: Boolean,
    isScanningLocalLibrary: Boolean,
    albums: List<LibraryAlbumEntity>,
    artists: List<LibraryArtistEntity>,
    pins: List<LibraryPinEntity>,
    songListState: SongListState,
    activeSourceKey: String?,
    isPlaying: Boolean,
    onSectionChange: (Int) -> Unit,
    onBack: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    updateVersion: String?,
    updateState: UpdateUiState,
    onOpenUpdate: () -> Unit,
    onOpenRemoteAlbum: (PlaylistSummary) -> Unit,
    onOpenRemoteArtist: (PlaylistSummary) -> Unit,
    onOpenDownloadManager: () -> Unit
) {
    val favoritesLabel = stringResource(R.string.tab_favorites)
    val offlineLabel = stringResource(R.string.tab_offline)
    val historyLabel = stringResource(R.string.tab_history)
    when (section) {
        SECTION_HUB -> CollectionHub(
            playlists = playlists,
            favorites = favorites,
            offlineSongs = offlineSongs,
            localSongs = localSongs,
            history = history,
            albums = albums,
            artists = artists,
            pins = pins,
            onOpenSection = onSectionChange,
            onOpenPin = { pin ->
                when (pin.kind) {
                    LibraryPins.PLAYLIST -> pin.targetId.toLongOrNull()?.let(onSelectPlaylist)
                    LibraryPins.ALBUM -> albums
                        .firstOrNull { it.browseId == pin.targetId }
                        ?.let { onOpenRemoteAlbum(it.toRemoteSummary()) }
                    LibraryPins.ARTIST -> artists
                        .firstOrNull { it.browseId == pin.targetId }
                        ?.let { onOpenRemoteArtist(it.toRemoteSummary()) }
                }
            },
            onPlayRecent = { song ->
                viewModel.playSongFromList(
                    song,
                    history,
                    historyLabel,
                    QueueSourceKey.HISTORY
                )
            },
            onOpenSettings = onOpenSettings,
            updateVersion = updateVersion,
            updateState = updateState,
            onOpenUpdate = onOpenUpdate
        )
        SECTION_LOCAL -> LocalLibrarySection(
            viewModel = viewModel,
            songs = localSongs,
            granted = localLibraryGranted,
            isScanning = isScanningLocalLibrary,
            state = songListState,
            isActiveQueue = activeSourceKey == QueueSourceKey.LOCAL_LIBRARY,
            isPlaying = isPlaying,
            onBack = onBack,
            onAddToPlaylist = onAddToPlaylist
        )
        SECTION_ALBUMS -> LibraryAlbumList(
            albums = albums,
            onBack = onBack,
            onOpenAlbum = { onOpenRemoteAlbum(it.toRemoteSummary()) }
        )
        SECTION_ARTISTS -> LibraryArtistList(
            artists = artists,
            onBack = onBack,
            onOpenArtist = { onOpenRemoteArtist(it.toRemoteSummary()) }
        )
        SECTION_PLAYLISTS -> PlaylistSection(
            viewModel = viewModel,
            playlists = playlists,
            selectedPlaylistId = selectedPlaylistId,
            state = songListState,
            activeSourceKey = activeSourceKey,
            isPlaying = isPlaying,
            onBack = onBack,
            onSelectPlaylist = onSelectPlaylist,
            onNewPlaylist = onNewPlaylist,
            onAddToPlaylist = onAddToPlaylist
        )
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
            onAddToPlaylist = onAddToPlaylist,
            sortable = true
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
            onAddToPlaylist = onAddToPlaylist,
            onManage = onOpenDownloadManager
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

/** Local playlist list or one open playlist. */
@Composable
private fun PlaylistSection(
    viewModel: MainViewModel,
    playlists: List<PlaylistWithSongs>,
    selectedPlaylistId: Long,
    state: SongListState,
    activeSourceKey: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val active = playlists.firstOrNull { it.playlist.playlistId == selectedPlaylistId }
    if (active == null) {
        PlaylistListContent(
            playlists = playlists,
            onBack = onBack,
            onOpenPlaylist = onSelectPlaylist,
            onNewPlaylist = onNewPlaylist,
            onDeletePlaylist = viewModel::deletePlaylist
        )
        return
    }
    val sourceKey = QueueSourceKey.localPlaylist(active.playlist.playlistId)
    PlaylistDetailContent(
        playlist = active,
        state = state,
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
        },
        onRename = { name ->
            viewModel.renamePlaylist(active.playlist.playlistId, name)
        },
        onReorder = { ids ->
            viewModel.reorderPlaylist(active.playlist.playlistId, ids)
        },
        onRemoveSong = { song, position ->
            viewModel.removeSongFromPlaylist(
                active.playlist.playlistId,
                song,
                position
            )
        }
    )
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
    onAddToPlaylist: (Song) -> Unit,
    onManage: (() -> Unit)? = null,
    sortable: Boolean = false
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
        onAddToQueue = viewModel::addToQueue,
        onManage = onManage,
        sortable = sortable
    )
}

/**
 * Device-local audio section: picked imports plus the MediaStore scan.
 * Local rows play by content URI and never enter YouTube history or stats.
 */
@Composable
private fun LocalLibrarySection(
    viewModel: MainViewModel,
    songs: List<Song>,
    granted: Boolean,
    isScanning: Boolean,
    state: SongListState,
    isActiveQueue: Boolean,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importLocalFiles(uris)
    }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { hasPermission ->
        if (hasPermission) viewModel.requestLocalLibrary()
    }
    val title = stringResource(R.string.tab_local)
    SongCollectionDetail(
        title = title,
        songs = songs,
        emptyText = if (granted || songs.isNotEmpty()) {
            stringResource(R.string.empty_local)
        } else {
            stringResource(R.string.local_empty_grant)
        },
        state = state,
        showDownload = false,
        isActiveQueue = isActiveQueue,
        isPlaying = isPlaying,
        onBack = onBack,
        onPlayAll = { viewModel.playAll(it, title, QueueSourceKey.LOCAL_LIBRARY) },
        onPlayAllShuffled = {
            viewModel.playAllShuffled(it, title, QueueSourceKey.LOCAL_LIBRARY)
        },
        onDownloadAll = null,
        onPlaySong = { song, list ->
            viewModel.playSongFromList(song, list, title, QueueSourceKey.LOCAL_LIBRARY)
        },
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleOffline = { /* Local files need no download. */ },
        onAddToPlaylist = onAddToPlaylist,
        onPlayNext = viewModel::playNextInQueue,
        onAddToQueue = viewModel::addToQueue,
        sortable = true,
        headerActions = {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { importLauncher.launch("audio/*") },
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.local_import))
                }
                OutlinedButton(
                    onClick = {
                        if (granted) {
                            viewModel.refreshLocalLibrary()
                        } else {
                            permissionLauncher.launch(
                                if (android.os.Build.VERSION.SDK_INT >= 33) {
                                    android.Manifest.permission.READ_MEDIA_AUDIO
                                } else {
                                    android.Manifest.permission.READ_EXTERNAL_STORAGE
                                }
                            )
                        }
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (isScanning) R.string.local_scanning else R.string.local_scan
                        )
                    )
                }
            }
        }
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
private fun PlaylistListContent(
    playlists: List<PlaylistWithSongs>,
    onBack: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onNewPlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit
) {
    val bottomPadding = LocalBottomContentPadding.current
    var pendingDelete by remember { mutableStateOf<PlaylistWithSongs?>(null) }
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    val sortOrder = CollectionSortOrder.entries[sortIndex]
    val sortedPlaylists = remember(playlists, sortIndex) {
        sortPlaylists(playlists, CollectionSortOrder.entries[sortIndex])
    }
    // One cover per playlist keeps the strip a summary of the list itself
    // instead of a collage of whichever songs happen to be inside them.
    val covers = remember(sortedPlaylists) {
        sortedPlaylists.mapNotNull { playlist ->
            playlist.songs.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl
        }
    }
    val listState = rememberLazyListState()
    val chrome = rememberCollectionHeroChrome()
    val pinActions = LocalCollectionPinActions.current
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
        ) {
            item(key = "hero") {
                CollectionHero(
                    title = stringResource(R.string.tab_playlists),
                    subtitle = pluralStringResource(
                        R.plurals.collection_playlist_count,
                        playlists.size,
                        playlists.size
                    ),
                    covers = covers,
                    chrome = chrome
                )
            }
            if (playlists.isEmpty()) {
                item(key = "empty") {
                    PlaylistEmptyNote(onNewPlaylist = onNewPlaylist)
                }
            } else {
                items(
                    items = sortedPlaylists,
                    key = { it.playlist.playlistId }
                ) { playlist ->
                    PlaylistRow(
                        playlist = playlist,
                        pinned = pinActions.isPlaylistPinned(playlist.playlist.playlistId),
                        onClick = { onOpenPlaylist(playlist.playlist.playlistId) },
                        onTogglePin = {
                            pinActions.onTogglePlaylist(playlist.playlist.playlistId)
                        },
                        onDelete = { pendingDelete = playlist },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }
        }
        DetailHeader(
            title = stringResource(R.string.tab_playlists),
            subtitle = "",
            onBack = onBack,
            onAdd = onNewPlaylist,
            sortOrder = sortOrder,
            onSortChange = { sortIndex = it.ordinal },
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundAlpha = chrome.backgroundAlpha(listState),
            titleAlpha = chrome.titleAlpha(listState)
        )
    }
    pendingDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.playlist_delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.playlist_delete_confirm_text,
                        playlist.playlist.name
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeletePlaylist(playlist.playlist.playlistId)
                    }
                ) {
                    Text(stringResource(R.string.playlist_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

/** Empty playlists keep the create action close to the list, below the hero. */
@Composable
private fun PlaylistEmptyNote(onNewPlaylist: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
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
    onDelete: () -> Unit,
    onRename: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    onRemoveSong: (Song, Int) -> Unit
) {
    val ordered = remember(playlist.songs) { playlist.orderedSongs() }
    val songs = remember(ordered) { ordered.map { it.toSong() } }
    val totalSeconds = remember(songs) { songs.sumOf { it.durationSec } }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var reorderMode by rememberSaveable { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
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
    val context = LocalContext.current
    val closeSearch = {
        searchOpen = false
        query = ""
    }
    val toggleSearch = {
        searchOpen = !searchOpen
        if (!searchOpen) query = ""
    }
    val startRename = {
        showRename = true
        searchOpen = false
        query = ""
    }
    val share = {
        sharePlaylist(context, playlist.playlist.name, songs)
        searchOpen = false
        query = ""
    }
    val enterReorder = {
        reorderMode = true
        searchOpen = false
        query = ""
    }
    if (reorderMode) {
        PlaylistReorderPage(
            playlistName = playlist.playlist.name,
            songs = songs,
            state = state,
            onReorder = onReorder,
            onBack = onBack,
            onToggleSearch = toggleSearch,
            onDoneReorder = { reorderMode = false },
            onRename = startRename,
            onSort = { showSort = true },
            onShare = share,
            onReorderMode = enterReorder,
            onDelete = { confirmDelete = true }
        )
    } else {
        PlaylistSongPage(
            playlistName = playlist.playlist.name,
            playlistId = playlist.playlist.playlistId,
            songs = songs,
            visible = visible,
            ordered = ordered,
            state = state,
            query = query,
            totalSeconds = totalSeconds,
            searchOpen = searchOpen,
            isActiveQueue = isActiveQueue,
            isPlaying = isPlaying,
            onBack = onBack,
            onToggleSearch = toggleSearch,
            onRename = startRename,
            onSort = { showSort = true },
            onShare = share,
            onReorderMode = enterReorder,
            onDelete = { confirmDelete = true },
            onQueryChange = { query = it },
            onCloseSearch = closeSearch,
            onPlayAll = { onPlayAll(songs) },
            onShuffleAll = { onPlayAllShuffled(songs) },
            onDownloadAll = { onDownloadAll(songs) },
            onPlaySong = onPlaySong,
            onToggleFavorite = onToggleFavorite,
            onToggleOffline = onToggleOffline,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onRemoveSong = onRemoveSong
        )
    }
    if (showSort || showRename || confirmDelete) {
        PlaylistDetailDialogs(
            playlistName = playlist.playlist.name,
            ordered = ordered,
            showSort = showSort,
            showRename = showRename,
            confirmDelete = confirmDelete,
            onSort = { ids ->
                onReorder(ids)
                showSort = false
            },
            onRename = { name ->
                onRename(name)
                showRename = false
            },
            onDelete = {
                confirmDelete = false
                onDelete()
            },
            onDismissSort = { showSort = false },
            onDismissRename = { showRename = false },
            onDismissDelete = { confirmDelete = false }
        )
    }
}

/** Reorder mode: a solid bar above the fixed-height drag rows. */
@Composable
private fun PlaylistReorderPage(
    playlistName: String,
    songs: List<Song>,
    state: SongListState,
    onReorder: (List<String>) -> Unit,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onDoneReorder: () -> Unit,
    onRename: () -> Unit,
    onSort: () -> Unit,
    onShare: () -> Unit,
    onReorderMode: () -> Unit,
    onDelete: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PlaylistDetailHeader(
            title = playlistName,
            searchOpen = false,
            reorderMode = true,
            onBack = onBack,
            onToggleSearch = onToggleSearch,
            onDoneReorder = onDoneReorder,
            onRename = onRename,
            onSort = onSort,
            onShare = onShare,
            onReorderMode = onReorderMode,
            onDelete = onDelete
        )
        ReorderablePlaylistSongs(
            songs = songs,
            state = state,
            onReorder = { next -> onReorder(next.map { it.videoId }) },
            modifier = Modifier.weight(1f)
        )
    }
}

/** The normal local playlist view: hero, rows, and the floating bar. */
@Composable
private fun PlaylistSongPage(
    playlistName: String,
    playlistId: Long,
    songs: List<Song>,
    visible: List<Song>,
    ordered: List<PlaylistSongEntity>,
    state: SongListState,
    query: String,
    totalSeconds: Long,
    searchOpen: Boolean,
    isActiveQueue: Boolean,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onRename: () -> Unit,
    onSort: () -> Unit,
    onShare: () -> Unit,
    onReorderMode: () -> Unit,
    onDelete: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onDownloadAll: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveSong: (Song, Int) -> Unit
) {
    val listState = rememberLazyListState()
    val chrome = rememberCollectionHeroChrome()
    val pinActions = LocalCollectionPinActions.current
    val pinned = pinActions.isPlaylistPinned(playlistId)
    // The search field lives in the hero, so a tap on the bar brings the hero
    // back into view instead of opening a field above the visible rows.
    LaunchedEffect(searchOpen) {
        if (searchOpen) listState.animateScrollToItem(0)
    }
    Box(modifier = Modifier.fillMaxSize()) {
        PlaylistSongList(
            songs = visible,
            state = state,
            emptyText = if (songs.isEmpty()) {
                stringResource(R.string.empty_playlist)
            } else {
                stringResource(R.string.playlist_search_no_match)
            },
            onPlaySong = { song -> onPlaySong(song, visible) },
            onToggleFavorite = onToggleFavorite,
            onToggleOffline = onToggleOffline,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onRemoveSong = { song ->
                onRemoveSong(song, ordered.indexOfFirst { it.videoId == song.videoId })
            },
            modifier = Modifier.fillMaxSize(),
            listState = listState,
            header = {
                item(key = "hero") {
                    PlaylistHero(
                        playlistName = playlistName,
                        songs = songs,
                        visibleCount = visible.size,
                        query = query,
                        totalSeconds = totalSeconds,
                        searchOpen = searchOpen,
                        isActiveQueue = isActiveQueue,
                        isPlaying = isPlaying,
                        chrome = chrome,
                        onQueryChange = onQueryChange,
                        onCloseSearch = onCloseSearch,
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                        onDownloadAll = onDownloadAll
                    )
                }
            }
        )
        PlaylistDetailHeader(
            title = playlistName,
            searchOpen = searchOpen,
            reorderMode = false,
            pinned = pinned,
            onTogglePin = { pinActions.onTogglePlaylist(playlistId) },
            onBack = onBack,
            onToggleSearch = onToggleSearch,
            onDoneReorder = {},
            onRename = onRename,
            onSort = onSort,
            onShare = onShare,
            onReorderMode = onReorderMode,
            onDelete = onDelete,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundAlpha = chrome.backgroundAlpha(listState),
            titleAlpha = chrome.titleAlpha(listState)
        )
    }
}

/** Strip, name, stats, search field, and actions of one local playlist. */
@Composable
private fun PlaylistHero(
    playlistName: String,
    songs: List<Song>,
    visibleCount: Int,
    query: String,
    totalSeconds: Long,
    searchOpen: Boolean,
    isActiveQueue: Boolean,
    isPlaying: Boolean,
    chrome: CollectionHeroChrome,
    onQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onDownloadAll: () -> Unit
) {
    val covers = remember(songs) { songs.map { it.thumbnailUrl } }
    CollectionHero(
        title = playlistName,
        subtitle = if (query.isBlank()) {
            playlistStatsText(songs.size, totalSeconds)
        } else {
            pluralStringResource(R.plurals.playlist_search_count, visibleCount, visibleCount)
        },
        covers = covers,
        chrome = chrome
    ) {
        if (searchOpen) {
            InlineSearchField(
                query = query,
                placeholder = stringResource(R.string.playlist_search_hint),
                onQueryChange = onQueryChange,
                onClose = onCloseSearch
            )
        }
        if (songs.isNotEmpty()) {
            DetailActionRow(
                playEnabled = true,
                isActiveQueue = isActiveQueue,
                isPlaying = isPlaying,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll,
                onDownloadAll = onDownloadAll
            )
        }
    }
}

/** Top bar of one local playlist with search, rename, sort, share, reorder, and delete. */
@Composable
private fun PlaylistDetailHeader(
    title: String,
    searchOpen: Boolean,
    reorderMode: Boolean,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onDoneReorder: () -> Unit,
    onRename: () -> Unit,
    onSort: () -> Unit,
    onShare: () -> Unit,
    onReorderMode: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundAlpha: (() -> Float)? = null,
    titleAlpha: (() -> Float)? = null,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    val barColor = MaterialTheme.colorScheme.background
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (backgroundAlpha == null) {
                    Modifier
                } else {
                    Modifier.drawBehind {
                        drawRect(barColor.copy(alpha = backgroundAlpha().coerceIn(0f, 1f)))
                    }
                }
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.content_back)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = titleAlpha?.invoke() ?: 1f }
        )
        if (reorderMode) {
            TextButton(onClick = onDoneReorder) {
                Text(stringResource(R.string.playlist_reorder_done))
            }
        } else {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = stringResource(R.string.playlist_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.player_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (onTogglePin != null) {
                        PlaylistMenuItem(
                            label = stringResource(
                                if (pinned) R.string.collection_unpin
                                else R.string.collection_pin
                            ),
                            icon = Icons.Default.PushPin,
                            onClick = {
                                showMenu = false
                                onTogglePin()
                            }
                        )
                    }
                    PlaylistMenuItem(
                        label = stringResource(R.string.playlist_reorder),
                        icon = Icons.Default.DragHandle,
                        onClick = {
                            showMenu = false
                            onReorderMode()
                        }
                    )
                    PlaylistMenuItem(
                        label = stringResource(R.string.playlist_rename),
                        icon = Icons.Default.Edit,
                        onClick = {
                            showMenu = false
                            onRename()
                        }
                    )
                    PlaylistMenuItem(
                        label = stringResource(R.string.playlist_sort),
                        icon = Icons.Default.Sort,
                        onClick = {
                            showMenu = false
                            onSort()
                        }
                    )
                    PlaylistMenuItem(
                        label = stringResource(R.string.playlist_share),
                        icon = Icons.Default.Share,
                        onClick = {
                            showMenu = false
                            onShare()
                        }
                    )
                    PlaylistMenuItem(
                        label = stringResource(R.string.playlist_delete),
                        icon = Icons.Default.DeleteOutline,
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistMenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        onClick = onClick
    )
}

/** Playlist rows with search filtering and swipe-to-remove with Undo. */
@Composable
private fun PlaylistSongList(
    songs: List<Song>,
    state: SongListState,
    emptyText: String,
    onPlaySong: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState,
    header: (LazyListScope.() -> Unit)? = null
) {
    val bottomPadding = LocalBottomContentPadding.current
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        header?.invoke(this)
        if (songs.isEmpty()) {
            item(key = "empty") {
                CollectionEmptyNote(emptyText)
            }
        } else {
            items(items = songs, key = { it.videoId }) { song ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            onRemoveSong(song)
                            true
                        } else {
                            false
                        }
                    }
                )
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.playlist_remove_song),
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                ) {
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
                        onRemoveFromPlaylist = { onRemoveSong(song) },
                        downloadProgress = state.downloadProgress[song.videoId]
                    )
                }
            }
        }
    }
}

private val ReorderRowHeight = 60.dp

/** A simple fixed-height row with a drag handle; the finger moves it live. */
@Composable
private fun ReorderablePlaylistSongs(
    songs: List<Song>,
    state: SongListState,
    onReorder: (List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    var local by remember(songs) { mutableStateOf(songs) }
    val commit = rememberUpdatedState(onReorder)
    val rowHeightPx = with(LocalDensity.current) { ReorderRowHeight.toPx() }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomContentPadding.current),
        cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
    ) {
        items(items = local, key = { it.videoId }) { song ->
            ReorderSongRow(
                song = song,
                isCurrent = song.videoId == state.currentSongId,
                rowHeightPx = rowHeightPx,
                onMoveBy = { steps ->
                    val from = local.indexOfFirst { it.videoId == song.videoId }
                    if (from >= 0) {
                        val to = (from + steps).coerceIn(0, local.lastIndex)
                        if (to != from) {
                            local = local.toMutableList().apply { add(to, removeAt(from)) }
                        }
                    }
                },
                onDragEnd = { commit.value(local) }
            )
        }
    }
}

@Composable
private fun ReorderSongRow(
    song: Song,
    isCurrent: Boolean,
    rowHeightPx: Float,
    onMoveBy: (Int) -> Unit,
    onDragEnd: () -> Unit
) {
    val moveBy = rememberUpdatedState(onMoveBy)
    val endDrag = rememberUpdatedState(onDragEnd)
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ReorderRowHeight)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongThumbnail(url = song.thumbnailUrl, size = 40.dp, cornerRadius = 8.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = stringResource(R.string.playlist_reorder_handle),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(44.dp)
                .pointerInput(song.videoId) {
                    var remainder = 0f
                    detectDragGestures(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragCancel = {
                            remainder = 0f
                            endDrag.value()
                        },
                        onDragEnd = {
                            remainder = 0f
                            endDrag.value()
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            remainder += amount.y
                            val steps = (remainder / rowHeightPx).toInt()
                            if (steps != 0) {
                                moveBy.value(steps)
                                remainder -= steps * rowHeightPx
                            }
                        }
                    )
                }
        )
    }
}

/** Shares the playlist as a readable list with YouTube Music links. */
private fun sharePlaylist(context: android.content.Context, name: String, songs: List<Song>) {
    if (songs.isEmpty()) return
    val text = buildString {
        append(name)
        append("\n\n")
        songs.forEach { song ->
            append(song.title).append(" — ").append(song.artist).append('\n')
            append("https://music.youtube.com/watch?v=").append(song.videoId)
            append("\n\n")
        }
    }
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, text.trim())
    }
    context.startActivity(android.content.Intent.createChooser(send, null))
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
    onAddToQueue: (Song) -> Unit,
    onManage: (() -> Unit)? = null,
    sortable: Boolean = false,
    headerActions: (@Composable () -> Unit)? = null
) {
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    val visibleSongs = remember(songs, sortIndex) {
        sortSongs(
            songs.distinctBy { it.videoId },
            CollectionSortOrder.entries[sortIndex]
        )
    }
    val totalSeconds = remember(visibleSongs) { visibleSongs.sumOf { it.durationSec } }
    val covers = remember(visibleSongs) { visibleSongs.map { it.thumbnailUrl } }
    val listState = rememberLazyListState()
    val chrome = rememberCollectionHeroChrome()
    val bottomPadding = LocalBottomContentPadding.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            // Precompose about two rows ahead so the first scroll stays smooth.
            cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
        ) {
            item(key = "hero") {
                CollectionHero(
                    title = title,
                    subtitle = playlistStatsText(visibleSongs.size, totalSeconds),
                    covers = covers,
                    chrome = chrome
                ) {
                    if (headerActions != null) headerActions()
                    if (visibleSongs.isNotEmpty()) {
                        DetailActionRow(
                            playEnabled = true,
                            isActiveQueue = isActiveQueue,
                            isPlaying = isPlaying,
                            onPlayAll = { onPlayAll(visibleSongs) },
                            onShuffleAll = { onPlayAllShuffled(visibleSongs) },
                            onDownloadAll = if (showDownload) {
                                { onDownloadAll?.invoke(visibleSongs) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
            if (visibleSongs.isEmpty()) {
                item(key = "empty") { CollectionEmptyNote(emptyText) }
            } else {
                items(items = visibleSongs, key = { it.videoId }) { song ->
                    SongRow(
                        song = song,
                        isCurrent = song.videoId == state.currentSongId,
                        isFavorite = song.videoId in state.favoriteIds,
                        isOffline = song.videoId in state.offlineIds,
                        onPlayClick = { onPlaySong(song, visibleSongs) },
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
        // The bar names the page and keeps its title hidden while the hero
        // title is visible; the two hand over as the hero scrolls away.
        DetailHeader(
            title = title,
            subtitle = "",
            onBack = onBack,
            onManage = onManage,
            sortOrder = if (sortable) CollectionSortOrder.entries[sortIndex] else null,
            onSortChange = if (sortable) {
                { sortIndex = it.ordinal }
            } else {
                null
            },
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundAlpha = chrome.backgroundAlpha(listState),
            titleAlpha = chrome.titleAlpha(listState)
        )
    }
}

/* ------------------------------------------------------------------ */
/* Shared components                                                   */
/* ------------------------------------------------------------------ */

@Composable
internal fun PlaylistRow(
    playlist: PlaylistWithSongs,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null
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
        PlaylistMosaic(
            thumbnails = playlist.songs.map { it.thumbnailUrl },
            size = 44.dp,
            decodeSizePx = 120,
            cornerRadius = 12.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = playlist.playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (pinned) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = stringResource(R.string.collection_pinned),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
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
        if (onDelete != null || onTogglePin != null) {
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
                    if (onTogglePin != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (pinned) R.string.collection_unpin
                                        else R.string.collection_pin
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                showMenu = false
                                onTogglePin()
                            }
                        )
                    }
                    if (onDelete != null) {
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
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
internal fun DetailHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onAdd: (() -> Unit)? = null,
    onManage: (() -> Unit)? = null,
    sortOrder: CollectionSortOrder? = null,
    onSortChange: ((CollectionSortOrder) -> Unit)? = null,
    modifier: Modifier = Modifier,
    backgroundAlpha: (() -> Float)? = null,
    titleAlpha: (() -> Float)? = null
) {
    val barColor = MaterialTheme.colorScheme.background
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (backgroundAlpha == null) {
                    Modifier
                } else {
                    Modifier.drawBehind {
                        drawRect(barColor.copy(alpha = backgroundAlpha().coerceIn(0f, 1f)))
                    }
                }
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.content_back)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = titleAlpha?.invoke() ?: 1f }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (sortOrder != null && onSortChange != null) {
            var sortExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { sortExpanded = true },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = stringResource(R.string.content_sort),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = sortExpanded,
                    onDismissRequest = { sortExpanded = false }
                ) {
                    CollectionSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(stringResource(order.labelRes)) },
                            leadingIcon = {
                                if (order == sortOrder) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            onClick = {
                                sortExpanded = false
                                onSortChange(order)
                            }
                        )
                    }
                }
            }
        }
        if (onManage != null) {
            IconButton(onClick = onManage, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.offline_manage),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
    downloadEnabled: Boolean = true,
    onSaveAll: (() -> Unit)? = null,
    saveEnabled: Boolean = true
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact pill row: one filled Play with its label, everything else a
        // quiet labelled chip so the row reads at a glance without wrapping.
        Button(
            onClick = onPlayAll,
            enabled = playEnabled,
            shape = RoundedCornerShape(50),
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Icon(
                imageVector = if (isActiveQueue && isPlaying) {
                    Icons.Default.Pause
                } else {
                    Icons.Default.PlayArrow
                },
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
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
            shape = RoundedCornerShape(50),
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.collection_shuffle))
        }
        if (onSaveAll != null) {
            IconButton(
                onClick = onSaveAll,
                enabled = saveEnabled,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LibraryAdd,
                    contentDescription = stringResource(R.string.playlist_save_to_library),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (onDownloadAll != null) {
            IconButton(
                onClick = onDownloadAll,
                enabled = downloadEnabled,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = stringResource(R.string.playlist_download_all),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
