package me.yoganata.zyn.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import me.yoganata.zyn.BuildConfig
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.HiddenRecommendationType
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.components.LocalSongActions
import me.yoganata.zyn.ui.components.SongActions
import me.yoganata.zyn.ui.components.SongSubtitleText
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.copySongLink
import me.yoganata.zyn.ui.components.shareSong
import me.yoganata.zyn.ui.sheets.AddToPlaylistSheet
import me.yoganata.zyn.ui.sheets.SleepTimerSheet
import me.yoganata.zyn.ui.sheets.SongCreditsSheet
import me.yoganata.zyn.ui.sheets.ArtistPickerSheet
import me.yoganata.zyn.ui.sheets.CreatePlaylistDialog
import me.yoganata.zyn.ui.sheets.GenrePickerSheet
import me.yoganata.zyn.ui.sheets.OfflineManagerSheet
import me.yoganata.zyn.ui.sheets.OnboardingSheet
import me.yoganata.zyn.ui.sheets.PlayerScreen
import me.yoganata.zyn.ui.sheets.RecapScreen
import me.yoganata.zyn.ui.sheets.SettingsScreen
import me.yoganata.zyn.ui.sheets.UpdateSheet
import me.yoganata.zyn.ui.theme.LocalCoverQuality
import me.yoganata.zyn.ui.theme.LocalLiteMode
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.ui.theme.Motion
import me.yoganata.zyn.ui.theme.AppColors
import me.yoganata.zyn.ui.tabs.HomeTab
import me.yoganata.zyn.ui.tabs.ExploreTab
import me.yoganata.zyn.ui.tabs.CollectionTab

/**
 * Bottom padding for tab lists so the last row can scroll above the floating
 * playback dock instead of stopping behind it.
 */
internal val LocalBottomContentPadding = staticCompositionLocalOf { 8.dp }

private val NavRowHeight = 64.dp

/** 64 dp row plus the 2 dp progress line that doubles as the dock seam. */
private val MiniPlayerSectionHeight = 66.dp
private val ChromeSideMargin = 20.dp
private val ChromeBottomMargin = 16.dp
private val BottomContentGap = 12.dp

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val recap by viewModel.recap.state.collectAsState()
    val homeSongs by viewModel.homeSongs.collectAsState()
    val homeChips by viewModel.homeChips.collectAsState()
    val selectedChip by viewModel.selectedChip.collectAsState()
    val chipSongs by viewModel.chipSongs.collectAsState()
    val isLoadingChip by viewModel.isLoadingChip.collectAsState()
    val exploreSongs by viewModel.exploreSongs.collectAsState()
    val exploreVideos by viewModel.exploreVideos.collectAsState()
    val exploreAlbums by viewModel.exploreAlbums.collectAsState()
    val exploreArtists by viewModel.exploreArtists.collectAsState()
    val explorePlaylists by viewModel.explorePlaylists.collectAsState()
    val exploreFeatured by viewModel.exploreFeatured.collectAsState()
    val exploreFilter by viewModel.exploreFilter.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val isLoadingMoreSearch by viewModel.isLoadingMoreSearch.collectAsState()
    val canLoadMoreSearch by viewModel.canLoadMoreSearch.collectAsState()
    val remotePlaylist by viewModel.remotePlaylist.collectAsState()
    val isPreparingPlaylist by viewModel.isPreparingPlaylist.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val chartTitle by viewModel.chartTitle.collectAsState()
    val chartSongs by viewModel.chartSongs.collectAsState()
    val isLoadingChart by viewModel.isLoadingChart.collectAsState()
    val exploreGenres by viewModel.exploreGenres.collectAsState()
    val selectedExploreGenre by viewModel.selectedExploreGenre.collectAsState()
    val exploreGenreSongs by viewModel.exploreGenreSongs.collectAsState()
    val isLoadingExploreGenreSongs by viewModel.isLoadingExploreGenreSongs.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val history by viewModel.history.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val offlineSongs by viewModel.offlineSongs.collectAsState()
    val localSongs by viewModel.localSongs.collectAsState()
    val isScanningLocalLibrary by viewModel.isScanningLocalLibrary.collectAsState()
    val offlineIds by viewModel.offlineIds.collectAsState()
    val libraryAlbums by viewModel.libraryCollection.albums.collectAsState()
    val libraryArtists by viewModel.libraryCollection.artists.collectAsState()
    val savedAlbumIds by viewModel.libraryCollection.albumIds.collectAsState()
    val savedArtistIds by viewModel.libraryCollection.artistIds.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val offlineStorage by viewModel.offlineStorage.collectAsState()
    val activeDownloads by viewModel.activeDownloads.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val explicitFilter = playerState.explicitFilter
    val blockAiArtists = viewModel.blockAiArtists

    fun visibleSongs(songs: List<Song>): List<Song> = songs.filter { song ->
        explicitFilter.allows(song.isExplicit) &&
            (!blockAiArtists || !viewModel.isAiBlockedArtist(song.artist))
    }

    val visibleHomeSongs = remember(homeSongs, explicitFilter, blockAiArtists) {
        visibleSongs(homeSongs)
    }
    val visibleChipSongs = remember(chipSongs, explicitFilter, blockAiArtists) {
        visibleSongs(chipSongs)
    }
    val visibleExploreSongs = remember(exploreSongs, explicitFilter, blockAiArtists) {
        visibleSongs(exploreSongs)
    }
    val visibleExploreVideos = remember(exploreVideos, explicitFilter, blockAiArtists) {
        visibleSongs(exploreVideos)
    }
    val statusMessage by viewModel.statusMessage.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()
    val relatedSongs by viewModel.relatedSongs.collectAsState()
    val visibleRelatedSongs = remember(relatedSongs, explicitFilter, blockAiArtists) {
        visibleSongs(relatedSongs)
    }
    val isLoadingRelated by viewModel.isLoadingRelated.collectAsState()
    val queueUndo by viewModel.queueUndo.collectAsState()
    val imageCacheBytes by viewModel.imageCacheBytes.collectAsState()
    val personalRows by viewModel.personalRows.collectAsState()
    val isLoadingPersonal by viewModel.isLoadingPersonal.collectAsState()
    val showOnboarding by viewModel.showOnboarding.collectAsState()
    val showArtistPicker by viewModel.showArtistPicker.collectAsState()
    val showGenrePicker by viewModel.showGenrePicker.collectAsState()
    val genreArtistSuggestions by viewModel.genreArtistSuggestions.collectAsState()
    val isLoadingGenreArtists by viewModel.isLoadingGenreArtists.collectAsState()
    val isLoadingMoreArtists by viewModel.isLoadingMoreArtists.collectAsState()
    val canLoadMoreArtists by viewModel.canLoadMoreArtists.collectAsState()
    val artistSearchResults by viewModel.artistSearchResults.collectAsState()
    val isSearchingArtist by viewModel.isSearchingArtist.collectAsState()
    val hiddenArtists by viewModel.hiddenArtists.collectAsState()
    val hiddenUndo by viewModel.hiddenUndo.collectAsState()
    val playlistRemoval by viewModel.playlistRemoval.collectAsState()
    val songCreditsState by viewModel.songCreditsState.collectAsState()
    val searchSuggestions by viewModel.searchSuggestions.collectAsState()
    val discoverPage by viewModel.discoverPage.collectAsState()
    val newReleasesState by viewModel.newReleasesState.collectAsState()
    val chartsState by viewModel.chartsState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val updateSheetVisible by viewModel.updateSheetVisible.collectAsState()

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
    var showSleepTimer by remember { mutableStateOf(false) }
    var showOfflineManager by remember { mutableStateOf(false) }
    var showRecap by remember { mutableStateOf(false) }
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

    LaunchedEffect(selectedTab) {
        if (selectedTab == TAB_EXPLORE) viewModel.loadExplore()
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

    LaunchedEffect(showRecap) {
        if (showRecap) viewModel.recap.load()
    }

    LaunchedEffect(playlistRemoval) {
        if (playlistRemoval == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = resources.getString(R.string.playlist_song_removed),
            actionLabel = resources.getString(R.string.action_undo),
            withDismissAction = true,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoPlaylistRemoval()
        } else {
            viewModel.clearPlaylistRemoval()
        }
    }

    val motion = when {
        !playerState.animationsEnabled -> Motion.Off
        playerState.liteMode -> Motion.Lite
        else -> Motion.Full
    }
    val slidePx = with(LocalDensity.current) { motion.slide.dp.roundToPx() }
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val miniPlayerVisible = playerState.currentSong != null
    // Typing a query hides the tab row, as YouTube Music does, so the field and
    // its suggestions keep a usable strip above the mini player on short screens.
    val searchTyping = selectedTab == TAB_EXPLORE &&
        remotePlaylist == null &&
        discoverPage == ExploreDiscover.Page.NONE &&
        exploreQuery.isNotBlank() &&
        exploreQuery != submittedQuery
    val navigationVisible = !searchTyping
    val chromeHeight = (if (navigationVisible) NavRowHeight else 0.dp) +
        ChromeBottomMargin + navBarInset +
        if (miniPlayerVisible) MiniPlayerSectionHeight else 0.dp
    val contentBottomPadding by animateDpAsState(
        targetValue = chromeHeight + BottomContentGap,
        animationSpec = motion.spec(motion.medium),
        label = "bottom-content-padding"
    )
    val tabStateHolder = rememberSaveableStateHolder()
    var lastTab by remember { mutableIntStateOf(selectedTab) }
    val forward = selectedTab > lastTab
    val tabProgress = remember(selectedTab) { Animatable(if (motion.enabled) 0f else 1f) }
    val songActions = remember(viewModel, activity) {
        SongActions(
            startRadio = viewModel::startRadio,
            share = { song -> activity?.let { shareSong(it, song) } },
            copyLink = { song -> activity?.let { copySongLink(it, song) } },
            goToArtist = { song ->
                showPlayer = false
                selectedTab = TAB_EXPLORE
                viewModel.openArtistByName(song.artist)
            },
            goToAlbum = { song ->
                showPlayer = false
                selectedTab = TAB_EXPLORE
                viewModel.openAlbumByName(song.title, song.artist)
            },
            credits = viewModel::openSongCredits
        )
    }
    LaunchedEffect(selectedTab) {
        if (motion.enabled) tabProgress.animateTo(1f, motion.spec(motion.medium))
        lastTab = selectedTab
    }

    CompositionLocalProvider(
        LocalLiteMode provides playerState.liteMode,
        LocalMotion provides motion,
        LocalCoverQuality provides playerState.coverQuality,
        LocalBottomContentPadding provides contentBottomPadding,
        LocalSongActions provides songActions
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val progress = tabProgress.value
                                alpha = if (motion.lite) 1f else 0.35f + 0.65f * progress
                                translationX = (1f - progress) * slidePx * if (forward) 1 else -1
                            }
                    ) {
                        tabStateHolder.SaveableStateProvider(selectedTab) {
                            when (selectedTab) {
                                TAB_HOME -> HomeTab(
                                    viewModel = viewModel,
                                    contentLanguage = playerState.appLanguage.code,
                                    homeSongs = visibleHomeSongs,
                                    homeChips = homeChips,
                                    selectedChip = selectedChip,
                                    chipSongs = visibleChipSongs,
                                    isLoadingChip = isLoadingChip,
                                    chartTitle = chartTitle,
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
                                    onAddToPlaylist = { songForPlaylistDialog = it },
                                    updateVersion = availableUpdate?.versionName,
                                    updateState = updateState,
                                    onOpenUpdate = viewModel::showUpdateSheet
                                )
                                TAB_EXPLORE -> ExploreTab(
                                    viewModel = viewModel,
                                    songs = visibleExploreSongs,
                                    videos = visibleExploreVideos,
                                    albums = exploreAlbums,
                                    artists = exploreArtists,
                                    searchPlaylists = explorePlaylists,
                                    featuredPlaylists = exploreFeatured,
                                    recentSearches = recentSearches,
                                    query = exploreQuery,
                                    submittedQuery = submittedQuery,
                                    isLoading = isSearching,
                                    isLoadingMoreSearch = isLoadingMoreSearch,
                                    canLoadMoreSearch = canLoadMoreSearch,
                                    searchFilter = exploreFilter,
                                    remotePlaylist = remotePlaylist,
                                    isPreparingPlaylist = isPreparingPlaylist,
                                    savedAlbumIds = savedAlbumIds,
                                    savedArtistIds = savedArtistIds,
                                    chartTitle = chartTitle,
                                    chartSongs = chartSongs,
                                    isLoadingChart = isLoadingChart,
                                    discoverPage = discoverPage,
                                    newReleasesState = newReleasesState,
                                    chartsState = chartsState,
                                    searchSuggestions = searchSuggestions,
                                    genres = exploreGenres,
                                    selectedGenre = selectedExploreGenre,
                                    genreSongs = exploreGenreSongs,
                                    isLoadingGenreSongs = isLoadingExploreGenreSongs,
                                    currentSongId = playerState.currentSong?.videoId,
                                    activeSourceKey = playerState.sourceKey,
                                    isPlaying = playerState.isPlaying,
                                    favoriteIds = favoriteIds,
                                    offlineIds = offlineIds,
                                    downloadProgress = downloadProgress,
                                    onQueryChange = { value ->
                                        exploreQuery = value
                                        viewModel.loadSearchSuggestions(value)
                                    },
                                    onSearch = { query ->
                                        val trimmed = query.trim()
                                        exploreQuery = trimmed
                                        submittedQuery = trimmed
                                        viewModel.search(trimmed)
                                    },
                                    onSearchFilterChange = viewModel::setSearchFilter,
                                    onLoadMoreSearch = viewModel::loadMoreSearch,
                                    onOpenRemotePlaylist = viewModel::openRemotePlaylist,
                                    onOpenRemoteAlbum = viewModel::openRemoteAlbum,
                                    onOpenRemoteArtist = viewModel::openRemoteArtist,
                                    onCloseRemotePlaylist = viewModel::closeRemotePlaylist,
                                    onLoadMoreRemotePlaylist = viewModel::loadMoreRemotePlaylist,
                                    onPlayRemotePlaylist = viewModel::playRemotePlaylist,
                                    onToggleSavedAlbum = viewModel::toggleSavedAlbum,
                                    onToggleSavedArtist = viewModel.libraryCollection::toggleArtist,
                                    onClearRecentSearches = viewModel::clearRecentSearches,
                                    onOpenNewReleases = viewModel::openNewReleases,
                                    onOpenCharts = viewModel::openCharts,
                                    onCloseDiscoverPage = viewModel::closeDiscoverPage,
                                    onRetryNewReleases = viewModel::retryNewReleases,
                                    onRetryCharts = viewModel::retryCharts,
                                    onSelectChartCountry = viewModel::selectChartCountry,
                                    onRemoveRecentSearch = viewModel::removeRecentSearch,
                                    onSelectGenre = viewModel::selectExploreGenre,
                                    onOpenSettings = { showSettings = true },
                                    onAddToPlaylist = { songForPlaylistDialog = it },
                                    updateVersion = availableUpdate?.versionName,
                                    updateState = updateState,
                                    onOpenUpdate = viewModel::showUpdateSheet
                                )
                                else -> CollectionTab(
                                    viewModel = viewModel,
                                    section = collectionSection,
                                    selectedPlaylistId = selectedPlaylistId,
                                    favorites = favorites,
                                    history = history,
                                    playlists = playlists,
                                    offlineSongs = offlineSongs,
                                    localSongs = localSongs,
                                    localLibraryGranted = viewModel.localLibraryGranted,
                                    isScanningLocalLibrary = isScanningLocalLibrary,
                                    albums = libraryAlbums,
                                    artists = libraryArtists,
                                    remotePlaylist = remotePlaylist,
                                    isPreparingPlaylist = isPreparingPlaylist,
                                    savedAlbumIds = savedAlbumIds,
                                    savedArtistIds = savedArtistIds,
                                    currentSongId = playerState.currentSong?.videoId,
                                    activeSourceKey = playerState.sourceKey,
                                    isPlaying = playerState.isPlaying,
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
                                    onAddToPlaylist = { songForPlaylistDialog = it },
                                    onOpenRemoteAlbum = viewModel::openRemoteAlbum,
                                    onOpenRemoteArtist = viewModel::openRemoteArtist,
                                    onCloseRemotePlaylist = viewModel::closeRemotePlaylist,
                                    onLoadMoreRemotePlaylist = viewModel::loadMoreRemotePlaylist,
                                    onPlayRemotePlaylist = viewModel::playRemotePlaylist,
                                    onToggleSavedAlbum = viewModel::toggleSavedAlbum,
                                    onToggleSavedArtist = viewModel.libraryCollection::toggleArtist,
                                    updateVersion = availableUpdate?.versionName,
                                    updateState = updateState,
                                    onOpenUpdate = viewModel::showUpdateSheet,
                                    onOpenDownloadManager = { showOfflineManager = true }
                                )
                            }
                        }
                    }
                    BottomChrome(
                        currentSong = playerState.currentSong,
                        isPlaying = playerState.isPlaying,
                        isBuffering = playerState.isBuffering,
                        favoriteIds = favoriteIds,
                        positionProvider = viewModel::currentPositionMs,
                        durationMs = playerState.durationMs,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onNext = { viewModel.playNext(false) },
                        onOpenPlayer = { showPlayer = true },
                        selectedTab = selectedTab,
                        shadowDp = viewModel.deviceProfile.navShadowDp,
                        onSelectTab = { tab ->
                            collectionFromHome = false
                            if (tab != selectedTab) {
                                viewModel.closeRemotePlaylistStack()
                                viewModel.closeDiscoverPage()
                            }
                            selectedTab = tab
                        },
                        showNavigation = navigationVisible,
                        motion = motion,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            BackHandler(
                enabled = selectedTab != TAB_HOME ||
                    remotePlaylist != null ||
                    discoverPage != ExploreDiscover.Page.NONE
            ) {
                when {
                    remotePlaylist != null -> viewModel.closeRemotePlaylist()
                    discoverPage != ExploreDiscover.Page.NONE -> viewModel.closeDiscoverPage()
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
            val isCurrentSongInPlaylist = remember(currentSong?.videoId, playlists) {
                currentSong?.let { song ->
                    playlists.any { playlist ->
                        playlist.songs.any { it.videoId == song.videoId }
                    }
                } ?: false
            }
            AnimatedVisibility(
                visible = showPlayer && currentSong != null,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInVertically(motion.spec(motion.medium)) { it / 4 } +
                    scaleIn(
                        animationSpec = motion.spec(motion.long),
                        initialScale = motion.scale
                    ),
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutVertically(motion.spec(motion.short)) { it / 4 } +
                    scaleOut(
                        animationSpec = motion.spec(motion.medium),
                        targetScale = motion.scale
                    )
            ) {
                if (currentSong != null) {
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
                            isInPlaylist = isCurrentSongInPlaylist,
                            downloadProgress = downloadProgress[currentSong.videoId],
                            lyricsState = lyricsState,
                            relatedSongs = visibleRelatedSongs,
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
                            onOpenSleepTimer = { showSleepTimer = true },
                            onLoadLyrics = viewModel::loadLyricsForCurrent,
                            onTranslateLyrics = viewModel::translateLyricsForCurrent,
                            onRomanizeLyrics = viewModel::romanizeLyricsForCurrent,
                            lyricsDisplayMode = viewModel.lyricsDisplayMode,
                            onSelectLyricsMode = viewModel::setLyricsMode,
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
                                viewModel.playSongFromList(song, visibleRelatedSongs, relatedLabel)
                            },
                            onClose = { showPlayer = false }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showSettings,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInHorizontally(motion.spec(motion.medium)) { it / 8 },
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutHorizontally(motion.spec(motion.short)) { it / 8 }
            ) {
                SettingsScreen(
                    state = playerState,
                    deviceProfile = viewModel.deviceProfile,
                    imageCacheBytes = imageCacheBytes,
                    imageCacheMaxBytes = viewModel.imageCacheMaxBytes,
                    hiddenArtists = hiddenArtists,
                    onToggleLiteMode = viewModel::setLiteMode,
                    onToggleAnimations = viewModel::setAnimationsEnabled,
                    onToggleKaraoke = viewModel::setKaraokeEnabled,
                    onToggleSkipSilence = viewModel::setSkipSilenceEnabled,
                    onSelectExplicitFilter = viewModel::setExplicitFilter,
                    lyricsAiBaseUrl = viewModel.lyricsAiBaseUrl,
                    lyricsAiModel = viewModel.lyricsAiModel,
                    lyricsAiApiKey = viewModel.lyricsAiApiKey,
                    lyricsTranslationLanguage = viewModel.lyricsTranslationLanguage,
                    onSaveLyricsAiSettings = viewModel::setLyricsAiSettings,
                    localLibraryGranted = viewModel.localLibraryGranted,
                    onRequestLocalLibrary = viewModel::requestLocalLibrary,
                    autoDownloadOnLike = viewModel.autoDownloadOnLike,
                    autoDownloadSavedCollections = viewModel.autoDownloadSavedCollections,
                    onToggleAutoDownloadOnLike = viewModel::setAutoDownloadOnLike,
                    onToggleAutoDownloadSavedCollections = viewModel::setAutoDownloadSavedCollections,
                    blockAiArtists = viewModel.blockAiArtists,
                    onToggleBlockAiArtists = viewModel::setBlockAiArtists,
                    onSelectCoverQuality = viewModel::setCoverQuality,
                    onSelectQuality = viewModel::setAudioQuality,
                    onSelectTransition = viewModel::setTransitionMode,
                    onSelectLanguage = { language ->
                        viewModel.setAppLanguage(language)
                        activity?.recreate()
                    },
                    onTogglePersonalization = viewModel::setPersonalizationEnabled,
                    onSelectDiscovery = viewModel::setDiscoveryLevel,
                    onOpenArtistPicker = viewModel::openArtistPicker,
                    onOpenGenrePicker = viewModel::openGenrePicker,
                    onRemoveHiddenArtist = viewModel::removeHiddenArtist,
                    onClearPersonalization = viewModel::clearPersonalSignals,
                    onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                    onClearImageCache = viewModel::clearImageCache,
                    onCheckUpdate = viewModel::checkForUpdates,
                    onOpenRecap = { showRecap = true },
                    onBackupLibrary = viewModel::exportBackup,
                    onRestoreLibrary = viewModel::importBackup,
                    onClose = { showSettings = false }
                )
            }

            AnimatedVisibility(
                visible = showRecap,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInVertically(motion.spec(motion.medium)) { it / 8 },
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutVertically(motion.spec(motion.short)) { it / 8 }
            ) {
                RecapScreen(
                    state = recap,
                    onClose = { showRecap = false }
                )
            }

            AnimatedVisibility(
                visible = showArtistPicker,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInVertically(motion.spec(motion.medium)) { it / 6 },
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutVertically(motion.spec(motion.short)) { it / 6 }
            ) {
                ArtistPickerSheet(
                    initialArtists = playerState.favoriteArtists,
                    suggestions = if (playerState.favoriteGenres.isEmpty()) {
                        artistSuggestions(
                            homeSongs = homeSongs,
                            history = history,
                            favorites = favorites
                        )
                    } else {
                        genreArtistSuggestions
                    },
                    hasGenres = playerState.favoriteGenres.isNotEmpty(),
                    isLoading = isLoadingGenreArtists && playerState.favoriteGenres.isNotEmpty(),
                    isLoadingMore = isLoadingMoreArtists,
                    canLoadMore = canLoadMoreArtists,
                    onLoadMore = viewModel::loadMoreArtists,
                    onDismiss = viewModel::closeArtistPicker,
                    onSave = viewModel::saveFavoriteArtists,
                    searchResults = artistSearchResults,
                    isSearchingArtist = isSearchingArtist,
                    onSearchArtists = viewModel::searchArtists
                )
            }

            AnimatedVisibility(
                visible = showGenrePicker,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInVertically(motion.spec(motion.medium)) { it / 6 },
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutVertically(motion.spec(motion.short)) { it / 6 }
            ) {
                GenrePickerSheet(
                    initialGenres = playerState.favoriteGenres,
                    onDismiss = viewModel::closeGenrePicker,
                    onSave = viewModel::saveFavoriteGenres
                )
            }

            AnimatedVisibility(
                visible = showOnboarding,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInVertically(motion.spec(motion.medium)) { it / 6 },
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutVertically(motion.spec(motion.short)) { it / 6 }
            ) {
                OnboardingSheet(
                    deviceProfile = viewModel.deviceProfile,
                    initialArtists = playerState.favoriteArtists,
                    initialGenres = playerState.favoriteGenres,
                    initialDiscovery = playerState.discoveryLevel,
                    suggestions = artistSuggestions(
                        homeSongs = homeSongs,
                        history = history,
                        favorites = favorites
                    ),
                    genreSuggestions = genreArtistSuggestions,
                    isLoadingGenreSuggestions = isLoadingGenreArtists,
                    isLoadingMoreArtists = isLoadingMoreArtists,
                    canLoadMoreArtists = canLoadMoreArtists,
                    onLoadMoreArtists = viewModel::loadMoreArtists,
                    onRequestArtistSuggestions = viewModel::suggestArtists,
                    onFinish = viewModel::completeOnboarding,
                    artistSearchResults = artistSearchResults,
                    isSearchingArtist = isSearchingArtist,
                    onSearchArtists = viewModel::searchArtists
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

            val targetSong = songForPlaylistDialog
            if (targetSong != null) {
                AddToPlaylistSheet(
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

            songCreditsState?.let { credits ->
                SongCreditsSheet(
                    state = credits,
                    onRetry = viewModel::retrySongCredits,
                    onDismissRequest = viewModel::closeSongCredits
                )
            }

            if (showOfflineManager) {
                OfflineManagerSheet(
                    songs = offlineSongs,
                    storage = offlineStorage,
                    active = activeDownloads,
                    progress = downloadProgress,
                    onRemoveSongs = viewModel::removeOfflineSongs,
                    onRemoveAll = viewModel::removeAllOfflineDownloads,
                    onDismiss = { showOfflineManager = false }
                )
            }

            if (showSleepTimer) {
                SleepTimerSheet(
                    minutesLeft = playerState.sleepMinutesLeft,
                    atEndOfSong = playerState.sleepAtEndOfSong,
                    onSetMinutes = { viewModel.setSleepTimer(it) },
                    onSetEndOfSong = { viewModel.setSleepAtEndOfSong(true) },
                    onClear = {
                        viewModel.setSleepTimer(null)
                        viewModel.setSleepAtEndOfSong(false)
                    },
                    onDismiss = { showSleepTimer = false }
                )
            }

            if (BuildConfig.HAS_UPDATER && updateSheetVisible) {
                UpdateSheet(
                    state = updateState,
                    onDismissRequest = viewModel::hideUpdateSheet,
                    onDownload = viewModel::downloadUpdate,
                    onInstall = viewModel::installUpdate,
                    onRetry = viewModel::retryUpdate,
                    onCancelDownload = viewModel::cancelUpdateDownload,
                    onLater = viewModel::hideUpdateSheet,
                    onIgnoreVersion = viewModel::ignoreUpdateVersion
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = contentBottomPadding)
            )

        }
    }
}

@Composable
private fun BottomChrome(
    currentSong: Song?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    favoriteIds: Set<String>,
    positionProvider: () -> Long,
    durationMs: Long,
    onToggleFavorite: (Song) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    selectedTab: Int,
    shadowDp: Int,
    showNavigation: Boolean,
    onSelectTab: (Int) -> Unit,
    motion: Motion,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = ChromeSideMargin,
                end = ChromeSideMargin,
                bottom = ChromeBottomMargin
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .then(
                    if (shadowDp > 0) {
                        Modifier.shadow(shadowDp.dp, shape)
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(AppColors.SurfaceElevated)
                .then(
                    if (shadowDp == 0) {
                        Modifier.border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            shape = shape
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            AnimatedVisibility(
                visible = currentSong != null,
                enter = fadeIn(motion.spec(motion.medium)) +
                    slideInVertically(motion.spec(motion.medium)) { it / 2 } +
                    expandVertically(
                        animationSpec = motion.spec(motion.medium),
                        expandFrom = Alignment.Bottom
                    ),
                exit = fadeOut(motion.spec(motion.short)) +
                    slideOutVertically(motion.spec(motion.short)) { it / 2 } +
                    shrinkVertically(
                        animationSpec = motion.spec(motion.short),
                        shrinkTowards = Alignment.Bottom
                    )
            ) {
                AnimatedContent(
                    targetState = currentSong,
                    contentKey = { it?.videoId },
                    modifier = Modifier.fillMaxWidth(),
                    transitionSpec = {
                        fadeIn(motion.spec(motion.short)) togetherWith
                            fadeOut(motion.spec(motion.short))
                    },
                    label = "mini-player"
                ) { current ->
                    if (current != null) {
                        MiniPlayerSection(
                            song = current,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            isFavorite = current.videoId in favoriteIds,
                            positionProvider = positionProvider,
                            durationMs = durationMs,
                            onToggleFavorite = { onToggleFavorite(current) },
                            onTogglePlayPause = onTogglePlayPause,
                            onNext = onNext,
                            onClick = onOpenPlayer
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = showNavigation,
                enter = fadeIn(motion.spec(motion.short)) +
                    expandVertically(
                        animationSpec = motion.spec(motion.short),
                        expandFrom = Alignment.Bottom
                    ),
                exit = fadeOut(motion.spec(motion.short)) +
                    shrinkVertically(
                        animationSpec = motion.spec(motion.short),
                        shrinkTowards = Alignment.Bottom
                    )
            ) {
                BottomNavigationBar(
                    selectedTab = selectedTab,
                    onSelect = onSelectTab
                )
            }
        }
    }
}

@Composable
private fun BottomNavigationBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(NavRowHeight)
            .padding(horizontal = 6.dp),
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
private fun MiniPlayerSection(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isFavorite: Boolean,
    positionProvider: () -> Long,
    durationMs: Long,
    onToggleFavorite: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // At 320 dp the fixed actions leave only ~68 dp for the song name.
        // The full player already has the favorite action, so drop it on
        // compact docks and keep the title readable instead.
        val showFavorite = maxWidth >= 300.dp
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onClick)
                        .padding(end = 8.dp),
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
                        SongSubtitleText(text = song.artist)
                    }
                }
                if (showFavorite) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (isFavorite) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = stringResource(R.string.content_favorite),
                            tint = if (isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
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
                            imageVector = if (isPlaying) Icons.Default.Pause
                            else Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.content_play_pause),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.content_next),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp)
                    )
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

/**
 * Artist suggestions come from the loaded feed, history, and favorites, so the
 * onboarding list follows the user's content region instead of a fixed list.
 */
private fun artistSuggestions(
    homeSongs: List<Song>,
    history: List<Song>,
    favorites: List<Song>
): List<ArtistSuggestion> {
    val fromData = (favorites + history + homeSongs)
        .map { it.artist.trim() }
        .filter { it.isNotEmpty() }
    return fromData
        .distinctBy { it.lowercase() }
        .map { ArtistSuggestion(it) }
}
