package me.yoganata.zyn.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.yoganata.zyn.BuildConfig
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.HiddenRecommendationType
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.HomeChipMapper
import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.PersonalRowIds
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.components.SectionEmptyState
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.BrandLogo
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.sheets.AddToPlaylistDialog
import me.yoganata.zyn.ui.sheets.CreatePlaylistDialog
import me.yoganata.zyn.ui.sheets.OnboardingSheet
import me.yoganata.zyn.ui.sheets.PlayerScreen
import me.yoganata.zyn.ui.sheets.SettingsScreen
import me.yoganata.zyn.ui.sheets.UpdateDialog
import me.yoganata.zyn.ui.theme.LocalCoverQuality
import me.yoganata.zyn.ui.theme.LocalLiteMode
import me.yoganata.zyn.ui.theme.LocalAnimations
import me.yoganata.zyn.ui.theme.AppColors
import java.util.Calendar

private const val TAB_HOME = 0
private const val TAB_EXPLORE = 1
private const val TAB_COLLECTION = 2

private const val SECTION_HUB = 0
private const val SECTION_PLAYLISTS = 1
private const val SECTION_FAVORITES = 2
private const val SECTION_OFFLINE = 3
private const val SECTION_HISTORY = 4

private val FavoriteGradient = listOf(Color(0xFF4A1D3F), Color(0xFF8B2F5C))
private val MixGradient = listOf(Color(0xFF33264A), Color(0xFF5A4380))
private val OfflineGradient = listOf(Color(0xFF14332D), Color(0xFF23584B))
private val PopGradient = listOf(Color(0xFF3B2417), Color(0xFF6E4226))
private val PlaylistGradient = listOf(Color(0xFF242B45), Color(0xFF3C4A75))
private val HistoryGradient = listOf(Color(0xFF2E2238), Color(0xFF4C3A5E))

/**
 * Main app shell: three tabs (Home, Explore, Collection), the mini-player dock,
 * the full player, and the settings screen.
 */
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val homeSongs by viewModel.homeSongs.collectAsState()
    val homeChips by viewModel.homeChips.collectAsState()
    val selectedChip by viewModel.selectedChip.collectAsState()
    val chipSongs by viewModel.chipSongs.collectAsState()
    val isLoadingChip by viewModel.isLoadingChip.collectAsState()
    val exploreSongs by viewModel.exploreSongs.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val canLoadMoreExplore by viewModel.canLoadMoreExplore.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val history by viewModel.history.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val offlineSongs by viewModel.offlineSongs.collectAsState()
    val offlineIds by viewModel.offlineIds.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()
    val relatedSongs by viewModel.relatedSongs.collectAsState()
    val isLoadingRelated by viewModel.isLoadingRelated.collectAsState()
    val queueUndo by viewModel.queueUndo.collectAsState()
    val imageCacheBytes by viewModel.imageCacheBytes.collectAsState()
    val personalRows by viewModel.personalRows.collectAsState()
    val isLoadingPersonal by viewModel.isLoadingPersonal.collectAsState()
    val showOnboarding by viewModel.showOnboarding.collectAsState()
    val hiddenArtists by viewModel.hiddenArtists.collectAsState()
    val hiddenUndo by viewModel.hiddenUndo.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    val resources = LocalResources.current
    val activity = LocalActivity.current

    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var collectionSection by rememberSaveable { mutableIntStateOf(SECTION_HUB) }
    var collectionFromHome by rememberSaveable { mutableStateOf(false) }
    var selectedPlaylistId by rememberSaveable { mutableLongStateOf(-1L) }
    var exploreQuery by rememberSaveable { mutableStateOf("") }
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    var showPlayer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val relatedLabel = stringResource(R.string.player_tab_related)

    LaunchedEffect(statusMessage) {
        statusMessage?.let { message ->
            val text = resources.getString(message.resId, *message.args.toTypedArray())
            snackbarHostState.showSnackbar(text)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(hiddenUndo) {
        val undo = hiddenUndo ?: return@LaunchedEffect
        val message = resources.getString(
            if (undo.type == HiddenRecommendationType.ARTIST) {
                R.string.personal_hidden_artist
            } else {
                R.string.personal_hidden_song
            }
        )
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = resources.getString(R.string.personal_undo),
            withDismissAction = true,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoHide()
        } else {
            viewModel.clearHiddenUndo()
        }
    }

    LaunchedEffect(showSettings) {
        if (showSettings) viewModel.refreshImageCacheSize()
    }

    val animationsEnabled = playerState.animationsEnabled && !playerState.liteMode

    CompositionLocalProvider(
        LocalLiteMode provides playerState.liteMode,
        LocalAnimations provides animationsEnabled,
        LocalCoverQuality provides playerState.coverQuality
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp)
                            .padding(bottom = 8.dp)
                    ) {
                        playerState.currentSong?.let { current ->
                            MiniPlayerCard(
                                song = current,
                                isPlaying = playerState.isPlaying,
                                isBuffering = playerState.isBuffering,
                                isFavorite = current.videoId in favoriteIds,
                                positionProvider = viewModel::currentPositionMs,
                                durationMs = playerState.durationMs,
                                onToggleFavorite = { viewModel.toggleFavorite(current) },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onClick = { showPlayer = true }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        BottomNavigationBar(
                            selectedTab = selectedTab,
                            onSelect = { tab ->
                                collectionFromHome = false
                                selectedTab = tab
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        TAB_HOME -> HomeTab(
                            viewModel = viewModel,
                            contentLanguage = playerState.appLanguage.code,
                            homeSongs = homeSongs,
                            homeChips = homeChips,
                            selectedChip = selectedChip,
                            chipSongs = chipSongs,
                            isLoadingChip = isLoadingChip,
                            history = history,
                            isLoading = isLoading,
                            personalRows = personalRows,
                            isLoadingPersonal = isLoadingPersonal,
                            personalizationEnabled = playerState.personalizationEnabled,
                            currentSongId = playerState.currentSong?.videoId,
                            favoriteIds = favoriteIds,
                            offlineIds = offlineIds,
                            downloadProgress = downloadProgress,
                            onOpenSettings = { showSettings = true },
                            onOpenExplore = { selectedTab = TAB_EXPLORE },
                            onOpenCollection = { section ->
                                collectionFromHome = true
                                selectedTab = TAB_COLLECTION
                                collectionSection = section
                                selectedPlaylistId = -1L
                            },
                            onAddToPlaylist = { songForPlaylistDialog = it }
                        )
                        TAB_EXPLORE -> ExploreTab(
                            viewModel = viewModel,
                            songs = exploreSongs,
                            query = exploreQuery,
                            submittedQuery = submittedQuery,
                            isLoading = isLoading,
                            isLoadingMore = isLoadingMore,
                            canLoadMore = canLoadMoreExplore,
                            currentSongId = playerState.currentSong?.videoId,
                            favoriteIds = favoriteIds,
                            offlineIds = offlineIds,
                            downloadProgress = downloadProgress,
                            onQueryChange = { exploreQuery = it },
                            onSearch = { query ->
                                submittedQuery = query.trim()
                                viewModel.search(query)
                            },
                            onOpenSettings = { showSettings = true },
                            onAddToPlaylist = { songForPlaylistDialog = it }
                        )
                        else -> CollectionTab(
                            viewModel = viewModel,
                            section = collectionSection,
                            selectedPlaylistId = selectedPlaylistId,
                            favorites = favorites,
                            history = history,
                            playlists = playlists,
                            offlineSongs = offlineSongs,
                            currentSongId = playerState.currentSong?.videoId,
                            favoriteIds = favoriteIds,
                            offlineIds = offlineIds,
                            downloadProgress = downloadProgress,
                            onSectionChange = { section ->
                                collectionFromHome = false
                                collectionSection = section
                                selectedPlaylistId = -1L
                            },
                            onBack = {
                                val returnHome = collectionFromHome
                                collectionFromHome = false
                                selectedPlaylistId = -1L
                                collectionSection = SECTION_HUB
                                if (returnHome) selectedTab = TAB_HOME
                            },
                            onSelectPlaylist = { id ->
                                collectionSection = SECTION_PLAYLISTS
                                selectedPlaylistId = id
                            },
                            onNewPlaylist = { showNewPlaylistDialog = true },
                            onOpenSettings = { showSettings = true },
                            onAddToPlaylist = { songForPlaylistDialog = it }
                        )
                    }
                }
            }

            BackHandler(enabled = selectedTab != TAB_HOME) {
                when {
                    selectedTab != TAB_COLLECTION -> selectedTab = TAB_HOME
                    selectedPlaylistId != -1L -> selectedPlaylistId = -1L
                    collectionSection != SECTION_HUB -> {
                        val returnHome = collectionFromHome
                        collectionFromHome = false
                        collectionSection = SECTION_HUB
                        if (returnHome) selectedTab = TAB_HOME
                    }
                    else -> selectedTab = TAB_HOME
                }
            }

            val currentSong = playerState.currentSong
            if (showPlayer && currentSong != null) {
                // The player is hosted outside the Scaffold, so it must set the
                // content color itself; the default is black on the artwork
                // gradient.
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onBackground
                ) {
                    PlayerScreen(
                        song = currentSong,
                        state = playerState,
                        positionProvider = viewModel::currentPositionMs,
                        isFavorite = currentSong.videoId in favoriteIds,
                        isOffline = currentSong.videoId in offlineIds,
                        downloadProgress = downloadProgress[currentSong.videoId],
                        lyricsState = lyricsState,
                        relatedSongs = relatedSongs,
                        isLoadingRelated = isLoadingRelated,
                        queueUndo = queueUndo,
                        onSeek = viewModel::seekTo,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onPrevious = viewModel::playPrevious,
                        onNext = { viewModel.playNext(false) },
                        onToggleFavorite = { viewModel.toggleFavorite(currentSong) },
                        onToggleOffline = { viewModel.toggleOfflineDownload(currentSong) },
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onSetSleepTimer = viewModel::setSleepTimer,
                        onLoadLyrics = viewModel::loadLyricsForCurrent,
                        onLoadRelated = viewModel::loadRelated,
                        onJumpQueue = viewModel::jumpToQueueIndex,
                        onRemoveQueue = viewModel::removeQueueItems,
                        onUndoRemove = viewModel::undoQueueRemoval,
                        onClearUndo = viewModel::clearQueueUndo,
                        onMoveQueue = viewModel::moveQueueItem,
                        onAddToPlaylist = { songForPlaylistDialog = currentSong },
                        onDislikeSong = { viewModel.hideSong(currentSong) },
                        onHideArtist = { viewModel.hideArtist(currentSong.artist) },
                        onPlayRelated = { song ->
                            viewModel.playSongFromList(song, relatedSongs, relatedLabel)
                        },
                        onClose = { showPlayer = false }
                    )
                }
            }

            if (showSettings) {
                SettingsScreen(
                    state = playerState,
                    imageCacheBytes = imageCacheBytes,
                    imageCacheMaxBytes = viewModel.imageCacheMaxBytes,
                    hiddenArtists = hiddenArtists,
                    onToggleLiteMode = viewModel::setLiteMode,
                    onToggleAnimations = viewModel::setAnimationsEnabled,
                    onToggleKaraoke = viewModel::setKaraokeEnabled,
                    onSelectCoverQuality = viewModel::setCoverQuality,
                    onSelectQuality = viewModel::setAudioQuality,
                    onSelectTransition = viewModel::setTransitionMode,
                    onSelectLanguage = { language ->
                        viewModel.setAppLanguage(language)
                        activity?.recreate()
                    },
                    onTogglePersonalization = viewModel::setPersonalizationEnabled,
                    onSelectDiscovery = viewModel::setDiscoveryLevel,
                    onOpenArtistPicker = viewModel::openOnboarding,
                    onRemoveHiddenArtist = viewModel::removeHiddenArtist,
                    onClearPersonalization = viewModel::clearPersonalSignals,
                    onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                    onClearImageCache = viewModel::clearImageCache,
                    onCheckUpdate = viewModel::checkForUpdates,
                    onClose = { showSettings = false }
                )
            }

            if (showOnboarding) {
                OnboardingSheet(
                    initialArtists = playerState.favoriteArtists,
                    suggestions = artistSuggestions(
                        homeSongs = homeSongs,
                        history = history,
                        favorites = favorites
                    ),
                    onDismiss = viewModel::dismissOnboarding,
                    onSave = viewModel::completeOnboarding
                )
            }

            if (showNewPlaylistDialog) {
                CreatePlaylistDialog(
                    onDismiss = { showNewPlaylistDialog = false },
                    onCreate = { name ->
                        viewModel.createPlaylist(name)
                        showNewPlaylistDialog = false
                    }
                )
            }

            songForPlaylistDialog?.let { targetSong ->
                AddToPlaylistDialog(
                    song = targetSong,
                    playlists = playlists,
                    onDismiss = { songForPlaylistDialog = null },
                    onPickPlaylist = { playlistId ->
                        viewModel.addSongToPlaylist(playlistId, targetSong)
                        songForPlaylistDialog = null
                    },
                    onCreateNew = { name ->
                        viewModel.createPlaylist(name, targetSong)
                        songForPlaylistDialog = null
                    }
                )
            }

            if (BuildConfig.HAS_UPDATER) {
                UpdateDialog(
                    state = updateState,
                    onDismiss = viewModel::dismissUpdate,
                    onDownload = viewModel::downloadUpdate,
                    onInstall = viewModel::installUpdate,
                    onRetry = viewModel::retryUpdate
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Home                                                                */
/* ------------------------------------------------------------------ */

@Composable
private fun HomeTab(
    viewModel: MainViewModel,
    contentLanguage: String,
    homeSongs: List<Song>,
    homeChips: List<HomeChip>,
    selectedChip: HomeChip?,
    chipSongs: List<Song>,
    isLoadingChip: Boolean,
    history: List<Song>,
    isLoading: Boolean,
    personalRows: List<PersonalRow>,
    isLoadingPersonal: Boolean,
    personalizationEnabled: Boolean,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onOpenSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenCollection: (Int) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val animations = LocalAnimations.current
    val picksLabel = stringResource(R.string.home_picks_title)
    val recentLabel = stringResource(R.string.home_recent_title)
    val mixTitle = selectedChip?.let {
        stringResource(R.string.home_mix_title, it.label)
    }

    val recent = remember(history) { history.distinctBy { it.videoId }.take(8) }
    val picks = remember(homeSongs) { homeSongs.distinctBy { it.videoId }.take(10) }
    val mixSongs = remember(chipSongs) { chipSongs.distinctBy { it.videoId }.take(10) }
    val fallbackMoods = listOf(
        HomeChip(
            id = "chill",
            label = stringResource(R.string.mood_chill),
            query = HomeChipMapper.chillQuery(contentLanguage)
        ),
        HomeChip(
            id = "energetic",
            label = stringResource(R.string.mood_energetic),
            query = HomeChipMapper.energeticQuery(contentLanguage)
        ),
        HomeChip(
            id = "heartbreak",
            label = stringResource(R.string.mood_heartbreak),
            query = HomeChipMapper.heartbreakQuery(contentLanguage)
        ),
        HomeChip(
            id = "focus",
            label = stringResource(R.string.mood_focus),
            query = HomeChipMapper.focusQuery(contentLanguage)
        ),
        HomeChip(
            id = "trending",
            label = stringResource(R.string.mood_trending),
            query = HomeChipMapper.trendingQuery(contentLanguage)
        )
    )
    val moods = if (homeChips.isEmpty()) fallbackMoods else homeChips

    val greeting = stringResource(
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> R.string.home_greeting_morning
            in 11..14 -> R.string.home_greeting_afternoon
            in 15..18 -> R.string.home_greeting_evening
            else -> R.string.home_greeting_night
        }
    )

    fun openMix(chip: HomeChip) {
        viewModel.loadQuickMix(chip)
        scope.launch {
            if (animations) listState.animateScrollToItem(0) else listState.scrollToItem(0)
        }
    }

    val chillChip = HomeChip(
        id = "chill",
        label = stringResource(R.string.mood_chill),
        query = HomeChipMapper.chillQuery(contentLanguage)
    )
    val trendingChip = HomeChip(
        id = "trending",
        label = stringResource(R.string.mood_trending),
        query = HomeChipMapper.trendingQuery(contentLanguage)
    )
    val quickItems = listOf(
        QuickAccessItem(
            title = stringResource(R.string.home_quick_favorites),
            icon = Icons.Default.Favorite,
            colors = FavoriteGradient
        ) { onOpenCollection(SECTION_FAVORITES) },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_mix),
            icon = Icons.Default.AutoAwesome,
            colors = MixGradient
        ) {
            openMix(chillChip)
        },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_offline),
            icon = Icons.Default.DownloadDone,
            colors = OfflineGradient
        ) { onOpenCollection(SECTION_OFFLINE) },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_pop),
            icon = Icons.Default.LocalFireDepartment,
            colors = PopGradient
        ) {
            openMix(trendingChip)
        },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_playlist),
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            colors = PlaylistGradient
        ) { onOpenCollection(SECTION_PLAYLISTS) },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_history),
            icon = Icons.Default.History,
            colors = HistoryGradient
        ) { onOpenCollection(SECTION_HISTORY) }
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "home_header") {
            BrandHeader(onSearch = onOpenExplore, onSettings = onOpenSettings)
        }
        if (isLoading && homeSongs.isEmpty()) {
            item(key = "home_loading") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent
                )
            }
        }
        item(key = "home_greeting") {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        item(key = "home_moods") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = moods, key = { it.id }) { chip ->
                    FilterPill(
                        label = chip.label,
                        selected = selectedChip?.id == chip.id,
                        onClick = { viewModel.selectHomeChip(chip) }
                    )
                }
            }
        }

        item(key = "home_quick") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickItems.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { item ->
                            QuickAccessCard(
                                item = item,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (selectedChip != null && mixTitle != null) {
            item(key = "home_mix_header") {
                SectionHeader(
                    title = mixTitle,
                    actionLabel = if (mixSongs.isNotEmpty()) {
                        stringResource(R.string.home_mix_play)
                    } else {
                        null
                    },
                    onAction = if (mixSongs.isNotEmpty()) {
                        {
                            viewModel.playAll(mixSongs, mixTitle)
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
            if (isLoadingChip) {
                item(key = "home_mix_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.home_mix_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (mixSongs.isEmpty()) {
                item(key = "home_mix_empty") {
                    InlineEmptyState(stringResource(R.string.home_empty_picks))
                }
            } else {
                item(key = "home_mix_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(items = mixSongs, key = { "mix_${it.videoId}" }) { song ->
                            RecentSongCard(
                                song = song,
                                onClick = {
                                    viewModel.playSongFromList(song, mixSongs, mixTitle)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (personalizationEnabled && personalRows.isEmpty() && isLoadingPersonal) {
            item(key = "home_personal_loading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = stringResource(R.string.personal_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        personalRows.forEach { row ->
            item(key = "personal_header_${row.id}_${row.artist.orEmpty()}") {
                val rowTitle = personalRowTitle(row)
                SectionHeader(
                    title = rowTitle,
                    actionLabel = if (row.songs.isNotEmpty()) {
                        stringResource(R.string.personal_play)
                    } else {
                        null
                    },
                    onAction = if (row.songs.isNotEmpty()) {
                        { viewModel.playAll(row.songs, rowTitle) }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
            item(key = "personal_row_${row.id}_${row.artist.orEmpty()}") {
                val rowTitle = personalRowTitle(row)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = row.songs, key = { "personal_${row.id}_${it.videoId}" }) { song ->
                        PersonalSongCard(
                            song = song,
                            onClick = {
                                viewModel.playSongFromList(song, row.songs, rowTitle)
                            },
                            onDislike = { viewModel.hideSong(song) },
                            onHideArtist = { viewModel.hideArtist(song.artist) }
                        )
                    }
                }
            }
        }

        item(key = "home_recent_header") {
            SectionHeader(
                title = stringResource(R.string.home_recent_title),
                actionLabel = stringResource(R.string.home_see_all),
                onAction = { onOpenCollection(SECTION_HISTORY) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        item(key = "home_recent_row") {
            if (recent.isEmpty()) {
                InlineEmptyState(stringResource(R.string.home_empty_recent))
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = recent, key = { "recent_${it.videoId}" }) { song ->
                        RecentSongCard(
                            song = song,
                            onClick = {
                                viewModel.playSongFromList(
                                    song,
                                    recent,
                                    recentLabel
                                )
                            }
                        )
                    }
                }
            }
        }

        item(key = "home_picks_header") {
            SectionHeader(
                title = picksLabel,
                actionLabel = stringResource(R.string.home_see_all),
                onAction = onOpenExplore,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        if (picks.isEmpty()) {
            item(key = "home_picks_empty") {
                InlineEmptyState(
                    if (isLoading) {
                        stringResource(R.string.empty_loading)
                    } else {
                        stringResource(R.string.home_empty_picks)
                    }
                )
            }
        } else {
            items(items = picks, key = { "pick_${it.videoId}" }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentSongId,
                    isFavorite = song.videoId in favoriteIds,
                    isOffline = song.videoId in offlineIds,
                    onPlayClick = {
                        viewModel.playSongFromList(song, picks, picksLabel)
                    },
                    onFavoriteClick = { viewModel.toggleFavorite(song) },
                    onOfflineClick = { viewModel.toggleOfflineDownload(song) },
                    onAddPlaylistClick = { onAddToPlaylist(song) },
                    onPlayNextClick = { viewModel.playNextInQueue(song) },
                    onAddToQueueClick = { viewModel.addToQueue(song) },
                    onDislikeClick = { viewModel.hideSong(song) },
                    onHideArtistClick = { viewModel.hideArtist(song.artist) },
                    downloadProgress = downloadProgress[song.videoId]
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Explore                                                             */
/* ------------------------------------------------------------------ */

@Composable
private fun ExploreTab(
    viewModel: MainViewModel,
    songs: List<Song>,
    query: String,
    submittedQuery: String,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val sourceLabel = if (submittedQuery.isBlank()) {
        stringResource(R.string.explore_recommended)
    } else {
        stringResource(R.string.explore_results_title, submittedQuery)
    }
    val visibleSongs = remember(songs) { songs.distinctBy { it.videoId } }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "explore_header") {
            BrandHeader(onSettings = onOpenSettings)
        }
        item(key = "explore_title") {
            Text(
                text = stringResource(R.string.tab_explore),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        item(key = "explore_search") {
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
        item(key = "explore_results_header") {
            SectionHeader(
                title = sourceLabel,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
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
        if (visibleSongs.isEmpty() && !isLoading) {
            item(key = "explore_empty") {
                InlineEmptyState(
                    if (submittedQuery.isBlank()) {
                        stringResource(R.string.empty_search_hint)
                    } else {
                        stringResource(R.string.empty_search_no_result)
                    }
                )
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
                    downloadProgress = downloadProgress[song.videoId]
                )
            }
        }
        if (canLoadMore && visibleSongs.isNotEmpty()) {
            item(key = "explore_load_more") {
                LoadMoreFooter(
                    songCount = visibleSongs.size,
                    isLoadingMore = isLoadingMore,
                    onLoadMore = viewModel::loadMoreExplore
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Collection                                                          */
/* ------------------------------------------------------------------ */

@Composable
private fun CollectionTab(
    viewModel: MainViewModel,
    section: Int,
    selectedPlaylistId: Long,
    favorites: List<Song>,
    history: List<Song>,
    playlists: List<PlaylistWithSongs>,
    offlineSongs: List<Song>,
    currentSongId: String?,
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

    when (section) {
        SECTION_HUB -> CollectionHub(
            playlists = playlists,
            favorites = favorites,
            offlineSongs = offlineSongs,
            history = history,
            onOpenSection = onSectionChange,
            onOpenPlaylist = onSelectPlaylist,
            onNewPlaylist = onNewPlaylist,
            onOpenSettings = onOpenSettings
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
                PlaylistDetailContent(
                    playlist = active,
                    currentSongId = currentSongId,
                    favoriteIds = favoriteIds,
                    offlineIds = offlineIds,
                    downloadProgress = downloadProgress,
                    onBack = { onSelectPlaylist(-1L) },
                    onPlayAll = { songs ->
                        viewModel.playAll(songs, active.playlist.name)
                    },
                    onDownloadAll = viewModel::downloadAllSongs,
                    onPlaySong = { song, songs ->
                        viewModel.playSongFromList(song, songs, active.playlist.name)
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
        SECTION_FAVORITES -> SongCollectionDetail(
            title = favoritesLabel,
            songs = favorites,
            emptyText = stringResource(R.string.empty_favorites),
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            showDownload = true,
            onBack = onBack,
            onPlayAll = { songs -> viewModel.playAll(songs, favoritesLabel) },
            onDownloadAll = viewModel::downloadAllSongs,
            onPlaySong = { song, songs ->
                viewModel.playSongFromList(song, songs, favoritesLabel)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleOffline = viewModel::toggleOfflineDownload,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = viewModel::playNextInQueue,
            onAddToQueue = viewModel::addToQueue
        )
        SECTION_OFFLINE -> SongCollectionDetail(
            title = offlineLabel,
            songs = offlineSongs,
            emptyText = stringResource(R.string.empty_offline),
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            showDownload = false,
            onBack = onBack,
            onPlayAll = { songs -> viewModel.playAll(songs, offlineLabel) },
            onDownloadAll = null,
            onPlaySong = { song, songs ->
                viewModel.playSongFromList(song, songs, offlineLabel)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleOffline = viewModel::toggleOfflineDownload,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = viewModel::playNextInQueue,
            onAddToQueue = viewModel::addToQueue
        )
        else -> SongCollectionDetail(
            title = historyLabel,
            songs = history,
            emptyText = stringResource(R.string.empty_history),
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
            showDownload = false,
            onBack = onBack,
            onPlayAll = { songs -> viewModel.playAll(songs, historyLabel) },
            onDownloadAll = null,
            onPlaySong = { song, songs ->
                viewModel.playSongFromList(song, songs, historyLabel)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleOffline = viewModel::toggleOfflineDownload,
            onAddToPlaylist = onAddToPlaylist,
            onPlayNext = viewModel::playNextInQueue,
            onAddToQueue = viewModel::addToQueue
        )
    }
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
    onOpenSettings: () -> Unit
) {
    val playlistCountText = pluralStringResource(R.plurals.collection_playlist_count, playlists.size, playlists.size)
    val songCountText = pluralStringResource(R.plurals.playlist_song_count, favorites.size, favorites.size)
    val offlineCountText = pluralStringResource(R.plurals.playlist_song_count, offlineSongs.size, offlineSongs.size)
    val historyCountText = pluralStringResource(R.plurals.playlist_song_count, history.size, history.size)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "collection_header") {
            BrandHeader(onSettings = onOpenSettings)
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
                contentPadding = PaddingValues(bottom = 8.dp),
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
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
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

    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = playlist.playlist.name,
            subtitle = pluralStringResource(R.plurals.playlist_song_count, songs.size, songs.size),
            onBack = onBack,
            onDelete = onDelete
        )
        DetailActionRow(
            playEnabled = songs.isNotEmpty(),
            onPlayAll = { onPlayAll(songs) },
            onDownloadAll = if (songs.isNotEmpty()) {
                { onDownloadAll(songs) }
            } else {
                null
            }
        )
        SongListContent(
            songs = songs,
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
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
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    showDownload: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onDownloadAll: ((List<Song>) -> Unit)?,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit
) {
    val visibleSongs = remember(songs) { songs.distinctBy { it.videoId } }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailHeader(
            title = title,
            subtitle = pluralStringResource(R.plurals.playlist_song_count, visibleSongs.size, visibleSongs.size),
            onBack = onBack
        )
        DetailActionRow(
            playEnabled = visibleSongs.isNotEmpty(),
            onPlayAll = { onPlayAll(visibleSongs) },
            onDownloadAll = if (showDownload && visibleSongs.isNotEmpty()) {
                { onDownloadAll?.invoke(visibleSongs) }
            } else {
                null
            }
        )
        SongListContent(
            songs = visibleSongs,
            currentSongId = currentSongId,
            favoriteIds = favoriteIds,
            offlineIds = offlineIds,
            downloadProgress = downloadProgress,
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
private fun BrandHeader(
    onSettings: () -> Unit,
    onSearch: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BrandLogo(size = 30.dp)
            Text(
                text = stringResource(R.string.app_header_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        }
        if (onSearch != null) {
            HeaderIcon(
                icon = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.content_search),
                onClick = onSearch
            )
        }
        HeaderIcon(
            icon = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.content_settings),
            onClick = onSettings
        )
    }
}

@Composable
private fun HeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun BottomNavigationBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomNavigationItem(
            label = stringResource(R.string.tab_home),
            icon = Icons.Default.Home,
            selected = selectedTab == TAB_HOME,
            onClick = { onSelect(TAB_HOME) },
            modifier = Modifier.weight(1f)
        )
        BottomNavigationItem(
            label = stringResource(R.string.tab_explore),
            icon = Icons.Default.Explore,
            selected = selectedTab == TAB_EXPLORE,
            onClick = { onSelect(TAB_EXPLORE) },
            modifier = Modifier.weight(1f)
        )
        BottomNavigationItem(
            label = stringResource(R.string.tab_collection),
            icon = Icons.Default.LibraryMusic,
            selected = selectedTab == TAB_COLLECTION,
            onClick = { onSelect(TAB_COLLECTION) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BottomNavigationItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (selected) AppColors.SurfaceStrong else Color.Transparent
                )
                .indication(
                    interactionSource = interactionSource,
                    indication = ripple(color = AppColors.Primary.copy(alpha = 0.28f))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun MiniPlayerCard(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isFavorite: Boolean,
    positionProvider: () -> Long,
    durationMs: Long,
    onToggleFavorite: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AppColors.SurfaceElevated)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SongThumbnail(url = song.thumbnailUrl, size = 44.dp, cornerRadius = 10.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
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
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = stringResource(R.string.content_favorite),
                    tint = if (isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.content_play_pause),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        MiniPlayerProgress(
            songId = song.videoId,
            isPlaying = isPlaying,
            durationMs = durationMs,
            positionProvider = positionProvider
        )
    }
}

@Composable
private fun MiniPlayerProgress(
    songId: String,
    isPlaying: Boolean,
    durationMs: Long,
    positionProvider: () -> Long
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Poll the position only in this small composable so the main screen does not recompose.
    LaunchedEffect(songId, isPlaying, durationMs, lifecycleOwner) {
        positionMs = positionProvider()
        if (!isPlaying) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                positionMs = positionProvider()
                delay(1_000L)
            }
        }
    }

    val progress = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(2.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.outline
    )
}

@Composable
private fun RecentSongCard(song: Song, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        SongThumbnail(url = song.thumbnailUrl, size = 132.dp, cornerRadius = 16.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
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
}

@Composable
private fun personalRowTitle(row: PersonalRow): String = when (row.id) {
    PersonalRowIds.FOR_YOU -> stringResource(R.string.personal_for_you)
    PersonalRowIds.TOP -> stringResource(R.string.personal_top)
    PersonalRowIds.FORGOTTEN -> stringResource(R.string.personal_forgotten)
    PersonalRowIds.ARTIST -> stringResource(
        R.string.personal_artist,
        row.artist ?: stringResource(R.string.player_playing_from_unknown)
    )
    else -> stringResource(R.string.personal_for_you)
}

@Composable
private fun PersonalSongCard(
    song: Song,
    onClick: () -> Unit,
    onDislike: () -> Unit,
    onHideArtist: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Box(modifier = Modifier.width(132.dp)) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
        ) {
            SongThumbnail(url = song.thumbnailUrl, size = 132.dp, cornerRadius = 16.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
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
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable { showMenu = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.content_more),
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.personal_dislike_song)) },
                leadingIcon = { Icon(Icons.Default.ThumbDown, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onDislike()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.personal_dislike_artist)) },
                leadingIcon = { Icon(Icons.Default.PersonOff, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onHideArtist()
                }
            )
        }
    }
}

private data class QuickAccessItem(
    val title: String,
    val icon: ImageVector,
    val colors: List<Color>,
    val onClick: () -> Unit
)

@Composable
private fun QuickAccessCard(
    item: QuickAccessItem,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = item.onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(Brush.linearGradient(item.colors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        )
    }
}

@Composable
private fun CollectionCard(
    title: String,
    countText: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.OnBackground.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: PlaylistWithSongs,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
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
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.content_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .size(20.dp)
            )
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
                maxLines = 1,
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
private fun DetailActionRow(
    playEnabled: Boolean,
    onPlayAll: () -> Unit,
    onDownloadAll: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onPlayAll,
            enabled = playEnabled,
            shape = RoundedCornerShape(50)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.collection_play_all))
        }
        if (onDownloadAll != null) {
            OutlinedButton(
                onClick = onDownloadAll,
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
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    emptyText: String,
    onPlaySong: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onToggleOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (songs.isEmpty()) {
        Box(modifier = modifier.fillMaxSize()) {
            SectionEmptyState(emptyText)
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        // Precompose about two rows ahead so the first scroll stays smooth.
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        items(items = songs, key = { it.videoId }) { song ->
            SongRow(
                song = song,
                isCurrent = song.videoId == currentSongId,
                isFavorite = song.videoId in favoriteIds,
                isOffline = song.videoId in offlineIds,
                onPlayClick = { onPlaySong(song) },
                onFavoriteClick = { onToggleFavorite(song) },
                onOfflineClick = { onToggleOffline(song) },
                onAddPlaylistClick = { onAddToPlaylist(song) },
                onPlayNextClick = { onPlayNext(song) },
                onAddToQueueClick = { onAddToQueue(song) },
                downloadProgress = downloadProgress[song.videoId]
            )
        }
    }
}

/**
 * Explore list footer: loads the next page automatically when visible, with a
 * manual button as a fallback when the request fails.
 */
@Composable
private fun LoadMoreFooter(
    songCount: Int,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit
) {
    // Auto-load once per list size; on failure, the manual button prevents retry bursts.
    var autoLoaded by remember(songCount) { mutableStateOf(false) }
    LaunchedEffect(songCount, isLoadingMore) {
        if (!isLoadingMore && !autoLoaded) {
            autoLoaded = true
            onLoadMore()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoadingMore) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onLoadMore) {
                Text(stringResource(R.string.load_more))
            }
        }
    }
}

@Composable
private fun InlineEmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Artist suggestions come from the loaded feed, history, and favorites, so the
 * onboarding list follows the user's content region instead of a fixed list.
 */
private fun artistSuggestions(
    homeSongs: List<Song>,
    history: List<Song>,
    favorites: List<Song>
): List<String> {
    val fromData = (favorites + history + homeSongs)
        .map { it.artist.trim() }
        .filter { it.isNotEmpty() }
    return fromData
        .distinctBy { it.lowercase() }
        .take(32)
}
