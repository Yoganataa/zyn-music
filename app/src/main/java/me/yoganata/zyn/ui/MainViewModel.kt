package me.yoganata.zyn.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yoganata.zyn.MusicApplication
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppLanguage
import me.yoganata.zyn.data.local.AudioQuality
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.HiddenRecommendationEntity
import me.yoganata.zyn.data.local.HiddenRecommendationType
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.ArtistPageLayout
import me.yoganata.zyn.data.local.PlayerLayout
import me.yoganata.zyn.data.local.TransitionMode
import me.yoganata.zyn.data.local.toFavoriteEntity
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.ArtistSuggestions
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.LyricsDisplayMode
import me.yoganata.zyn.data.model.ExplicitFilter
import me.yoganata.zyn.data.model.GenreCatalog
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.HomeChipMapper
import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.personalization.PersonalHomeCoordinator
import me.yoganata.zyn.data.remote.ContentLocale
import me.yoganata.zyn.data.update.UpdateInfo
import me.yoganata.zyn.player.PlaybackCommandBus
import me.yoganata.zyn.player.PlaybackService
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.QueueRemoval
import me.yoganata.zyn.player.QueueSourceKey
import me.yoganata.zyn.player.RepeatOption
import me.yoganata.zyn.util.hasNetwork

/**
 * Audio player display state observed by the Compose UI.
 * Playback position is intentionally not stored here so the UI does not recompose every second.
 */
@Immutable
data class PlayerUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val queue: List<Song> = emptyList(),
    val queueOrigins: List<QueueOrigin> = emptyList(),
    /** Video ids of the songs actually played before the current one. */
    val queueHistory: List<String> = emptyList(),
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val repeatOption: RepeatOption = RepeatOption.OFF,
    val transitionMode: TransitionMode = TransitionMode.GAPLESS,
    val audioQuality: AudioQuality = AudioQuality.NORMAL,
    val appLanguage: AppLanguage = AppLanguage.INDONESIAN,
    val liteMode: Boolean = false,
    val lowRamDevice: Boolean = false,
    val animationsEnabled: Boolean = true,
    val karaokeEnabled: Boolean = true,
    val coverQuality: CoverQuality = CoverQuality.MEDIUM,
    /** Artwork treatment: full-bleed cover or the rounded card. */
    val playerLayout: PlayerLayout = PlayerLayout.FULL_BLEED,
    /** Artist page header: wide banner or compact avatar. */
    val artistPageLayout: ArtistPageLayout = ArtistPageLayout.BANNER,
    val sourceLabel: String? = null,
    /** Stable identity of the list this queue came from, for Play toggle decisions. */
    val sourceKey: String? = null,
    val sleepMinutesLeft: Int? = null,
    val sleepAtEndOfSong: Boolean = false,
    val personalizationEnabled: Boolean = true,
    val discoveryLevel: DiscoveryLevel = DiscoveryLevel.BALANCED,
    val favoriteArtists: List<String> = emptyList(),
    val favoriteGenres: List<String> = emptyList(),
    val dynamicColorEnabled: Boolean = true,
    /** Skip confirmed silent passages during playback. */
    val skipSilenceEnabled: Boolean = false,
    /** Which explicit tracks lists and queues show. */
    val explicitFilter: ExplicitFilter = ExplicitFilter.ALL
)

/** Last negative feedback, used by the "Undo" snackbar in the UI. */
@Immutable
data class HiddenUndo(
    val type: String,
    val key: String,
    val label: String
)

/**
 * Main ViewModel coordinating InnerTube search, Room storage, offline downloads,
 * and [MediaController] control of [PlaybackService].
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MusicApplication
    private val prefs = app.preferences
    val deviceProfile: DeviceProfile = prefs.deviceProfile
    private val innerTube = app.innerTube
    private val favoriteDao = app.database.favoriteDao()
    private val historyDao = app.database.historyDao()
    private val songStatsDao = app.database.songStatsDao()
    private val hiddenDao = app.database.hiddenRecommendationDao()
    private val playlistDao = app.database.playlistDao()
    private val offlineDao = app.database.offlineDao()
    private val offlineManager = app.offlineManager
    private val backup = BackupController(app, app.database, viewModelScope) { _statusMessage.value = it }
    private val localLibrary = app.localLibrary

    /** Imported device files plus the MediaStore scan, merged for the section. */
    val localSongs: StateFlow<List<Song>> = combine(
        localLibrary.imported,
        localLibrary.deviceSongs
    ) { imported, device ->
        (imported + device).distinctBy { it.videoId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isScanningLocalLibrary: StateFlow<Boolean> = localLibrary.isScanning
    private val statsRecorder = app.statsRecorder
    private val personalHome = PersonalHomeCoordinator(app, prefs, innerTube, deviceProfile)
    private val artistSearch = ArtistSearch(innerTube, viewModelScope) { app.hasNetwork() }
    private val artistSetup = ArtistSetup(
        innerTube = innerTube,
        scope = viewModelScope,
        hasNetwork = { app.hasNetwork() },
        language = { prefs.appLanguage.code }
    )
    private val exploreSearch = ExploreSearch(
        innerTube = innerTube,
        scope = viewModelScope,
        hasNetwork = { app.hasNetwork() },
        onStatus = { _statusMessage.value = it }
    )
    private val exploreGenreState = ExploreGenres(
        innerTube = innerTube,
        scope = viewModelScope,
        hasNetwork = { app.hasNetwork() },
        onStatus = { _statusMessage.value = it }
    )
    private val localPlaylists = LocalPlaylists(
        database = app.database,
        dao = playlistDao,
        scope = viewModelScope,
        onStatus = { _statusMessage.value = it }
    )
    val libraryCollection = LibraryCollection(app.database.libraryDao(), viewModelScope)
    val recap = Recap(songStatsDao, viewModelScope)
    private val creditsController = SongCredits(
        innerTube = innerTube,
        scope = viewModelScope,
        hasNetwork = { app.hasNetwork() },
        onStatus = { _statusMessage.value = it }
    )
    private val suggestions = SearchSuggestions(
        innerTube = innerTube,
        scope = viewModelScope,
        hasNetwork = { app.hasNetwork() }
    )
    private val discover = ExploreDiscover(
        innerTube = innerTube,
        scope = viewModelScope,
        hasNetwork = { app.hasNetwork() }
    )

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _homeSongs = MutableStateFlow<List<Song>>(emptyList())
    val homeSongs: StateFlow<List<Song>> = _homeSongs.asStateFlow()

    private val _homeChips = MutableStateFlow<List<HomeChip>>(emptyList())
    val homeChips: StateFlow<List<HomeChip>> = _homeChips.asStateFlow()

    private val _selectedChip = MutableStateFlow<HomeChip?>(null)
    val selectedChip: StateFlow<HomeChip?> = _selectedChip.asStateFlow()

    private val _chipSongs = MutableStateFlow<List<Song>>(emptyList())
    val chipSongs: StateFlow<List<Song>> = _chipSongs.asStateFlow()

    private val _isLoadingChip = MutableStateFlow(false)
    val isLoadingChip: StateFlow<Boolean> = _isLoadingChip.asStateFlow()

    private val _chartTitle = MutableStateFlow<String?>(null)
    val chartTitle: StateFlow<String?> = _chartTitle.asStateFlow()

    private val _chartSongs = MutableStateFlow<List<Song>>(emptyList())
    val chartSongs: StateFlow<List<Song>> = _chartSongs.asStateFlow()

    private val _isLoadingChart = MutableStateFlow(false)
    val isLoadingChart: StateFlow<Boolean> = _isLoadingChart.asStateFlow()

    val exploreGenres: StateFlow<List<HomeChip>> = exploreGenreState.genres
    val selectedExploreGenre: StateFlow<HomeChip?> = exploreGenreState.selected
    val exploreGenreSongs: StateFlow<List<Song>> = exploreGenreState.songs
    val isLoadingExploreGenreSongs: StateFlow<Boolean> = exploreGenreState.isLoadingSongs

    private var chartLoadedAt = 0L
    private var chartJob: Job? = null

    val exploreSongs: StateFlow<List<Song>> = exploreSearch.songs
    val exploreVideos: StateFlow<List<Song>> = exploreSearch.videos
    val exploreAlbums: StateFlow<List<CollectionSummary>> = exploreSearch.albums
    val exploreArtists: StateFlow<List<CollectionSummary>> = exploreSearch.artists
    val explorePlaylists: StateFlow<List<PlaylistSummary>> = exploreSearch.playlists
    val exploreFeatured: StateFlow<List<PlaylistSummary>> = exploreSearch.featured
    val exploreFilter: StateFlow<ExploreSearch.Filter> = exploreSearch.filter

    private val _recentSearches = MutableStateFlow(prefs.recentSearches)
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    /** Last song removed from a local playlist, for the snackbar's Undo. */
    val playlistRemoval: StateFlow<PlaylistRemoval?> = localPlaylists.removal
    val isSearching: StateFlow<Boolean> = exploreSearch.isLoading
    val isLoadingMoreSearch: StateFlow<Boolean> = exploreSearch.isLoadingMore
    val canLoadMoreSearch: StateFlow<Boolean> = exploreSearch.canLoadMore
    val remotePlaylist: StateFlow<ExploreSearch.RemotePlaylistState?> = exploreSearch.remotePlaylist
    val isPreparingPlaylist: StateFlow<Boolean> = exploreSearch.isPreparingPlaylist
    val songCreditsState: StateFlow<SongCredits.State?> = creditsController.state
    val searchSuggestions: StateFlow<List<String>> = suggestions.items
    val discoverPage: StateFlow<ExploreDiscover.Page> = discover.page
    val newReleasesState: StateFlow<ExploreDiscover.NewReleasesState> = discover.newReleases
    val chartsState: StateFlow<ExploreDiscover.ChartsState> = discover.charts

    // In-memory chip feed cache; only the last chip feed is persisted.
    private val chipCache = object : LinkedHashMap<String, List<Song>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Song>>?): Boolean =
            size > CHIP_CACHE_MAX
    }
    private var homeJob: Job? = null
    private var chipJob: Job? = null

    private val _relatedSongs = MutableStateFlow<List<Song>>(emptyList())
    val relatedSongs: StateFlow<List<Song>> = _relatedSongs.asStateFlow()

    private val _isLoadingRelated = MutableStateFlow(false)
    val isLoadingRelated: StateFlow<Boolean> = _isLoadingRelated.asStateFlow()

    private val relatedCache = object : LinkedHashMap<String, List<Song>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Song>>?): Boolean =
            size > RELATED_CACHE_MAX
    }
    private var relatedJob: Job? = null

    private val _personalRows = MutableStateFlow<List<PersonalRow>>(emptyList())
    val personalRows: StateFlow<List<PersonalRow>> = _personalRows.asStateFlow()

    private val _isLoadingPersonal = MutableStateFlow(false)
    val isLoadingPersonal: StateFlow<Boolean> = _isLoadingPersonal.asStateFlow()

    private val _showOnboarding = MutableStateFlow(!prefs.onboardingDone)
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    val genreArtistSuggestions: StateFlow<List<ArtistSuggestion>> = artistSetup.suggestions
    val isLoadingGenreArtists: StateFlow<Boolean> = artistSetup.isLoading
    val isLoadingMoreArtists: StateFlow<Boolean> = artistSetup.isLoadingMore
    val canLoadMoreArtists: StateFlow<Boolean> = artistSetup.canLoadMore

    val artistSearchResults: StateFlow<List<ArtistSuggestion>> = artistSearch.results
    val isSearchingArtist: StateFlow<Boolean> = artistSearch.isSearching


    private val _showArtistPicker = MutableStateFlow(false)
    val showArtistPicker: StateFlow<Boolean> = _showArtistPicker.asStateFlow()

    private val _showGenrePicker = MutableStateFlow(false)
    val showGenrePicker: StateFlow<Boolean> = _showGenrePicker.asStateFlow()

    private val _hiddenArtists = MutableStateFlow<List<String>>(emptyList())
    val hiddenArtists: StateFlow<List<String>> = _hiddenArtists.asStateFlow()

    private val _hiddenUndo = MutableStateFlow<HiddenUndo?>(null)
    val hiddenUndo: StateFlow<HiddenUndo?> = _hiddenUndo.asStateFlow()

    private var personalJob: Job? = null
    private var lastPersonalAttemptMs = 0L
    private var playsSincePersonalRefresh = 0
    private var personalRefreshPending = false
    private val hiddenSongIds = HashSet<String>()

    private val _imageCacheBytes = MutableStateFlow(0L)
    val imageCacheBytes: StateFlow<Long> = _imageCacheBytes.asStateFlow()
    val imageCacheMaxBytes: Long by lazy { app.imageCacheMaxBytes() }

    private val _statusMessage = MutableStateFlow<UiMessage?>(null)
    val statusMessage: StateFlow<UiMessage?> = _statusMessage.asStateFlow()

    private val update = UpdateController(app, viewModelScope, prefs) { _statusMessage.value = it }
    val updateState: StateFlow<UpdateUiState> = update.state
    val availableUpdate: StateFlow<UpdateInfo?> = update.availableUpdate
    val updateSheetVisible: StateFlow<Boolean> = update.sheetVisible

    private val _lyricsState = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val playback = PlaybackCoordinator(
        app = app,
        scope = viewModelScope,
        prefs = prefs,
        onStatus = { _statusMessage.value = it },
        onLyricsReset = {
            lyricsTranslationJob?.cancel()
            _lyricsState.value = LyricsState.Idle
        },
        onRelatedReset = {
            relatedJob?.cancel()
            _isLoadingRelated.value = false
            _relatedSongs.value = emptyList()
        },
        onPlayRecorded = ::maybeRefreshPersonalAfterPlay
    )
    val playerState: StateFlow<PlayerUiState> = playback.state
    val queueUndo: StateFlow<QueueRemoval?> = playback.queueUndo

    val favorites: StateFlow<List<Song>> = favoriteDao.observeAll()
        .map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<String>> = favoriteDao.observeIds()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val history: StateFlow<List<Song>> = historyDao.observeRecent()
        .map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithSongs>> = playlistDao.observeAllWithSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val offlineSongs: StateFlow<List<Song>> = offlineDao.observeAll()
        .map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val offlineIds: StateFlow<Set<String>> = offlineDao.observeIds()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _offlineStorage = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** Download sizes per `videoId`; refreshed whenever a file is added or removed. */
    val offlineStorage: StateFlow<Map<String, Long>> = _offlineStorage.asStateFlow()

    /** Offline download progress per `videoId` (0f–1f) for list indicators. */
    private val offlineDownloads = OfflineDownloads(
        manager = offlineManager,
        scope = viewModelScope,
        offlineIds = offlineIds,
        targetBitrate = { playback.state.value.audioQuality.targetBps },
        onStatus = { _statusMessage.value = it },
        onLibraryChanged = { _offlineStorage.value = offlineManager.storageByVideoId() }
    )
    val downloadProgress: StateFlow<Map<String, Float>> = offlineDownloads.progress
    val activeDownloads: StateFlow<List<Song>> = offlineDownloads.active

    init {
        app.localLibraryStatus = { _statusMessage.value = it }
        if (prefs.localLibraryGranted) {
            localLibrary.scanDeviceLibrary()
        }
        loadHomeQuickPicks()
        viewModelScope.launch { _offlineStorage.value = offlineManager.storageByVideoId() }
        // Personalization must not compete with the first frame for IO/CPU.
        viewModelScope.launch {
            delay(800)
            loadPersonalState()
        }
        // Silent update check: once per day, no dialog, no auto-download.
        viewModelScope.launch {
            delay(3_000)
            update.checkSilently()
        }
        // Android Auto playback requests travel through the same queue.
        viewModelScope.launch {
            PlaybackCommandBus.playRequests.collect { request ->
                playAutoRequest(request)
            }
        }
        // Notification buttons travel through the service; this queue owns the logic.
        viewModelScope.launch {
            PlaybackCommandBus.commands.collect { command ->
                when (command) {
                    PlaybackCommandBus.Command.NEXT -> playback.playNext()
                    PlaybackCommandBus.Command.PREVIOUS -> playback.playPrevious()
                    PlaybackCommandBus.Command.TOGGLE_FAVORITE -> {
                        playback.state.value.currentSong?.let { toggleFavorite(it) }
                    }
                    PlaybackCommandBus.Command.CYCLE_REPEAT -> playback.cycleRepeatMode()
                }
            }
        }
        // Keep the notification heart and repeat icon in step with the app state.
        viewModelScope.launch {
            combine(
                playback.state
                    .map { it.currentSong?.videoId to it.repeatOption }
                    .distinctUntilChanged(),
                favoriteIds
            ) { (videoId, repeat), ids ->
                (videoId != null && videoId in ids) to repeat
            }
                .distinctUntilChanged()
                .collect { (favorite, repeat) ->
                    playback.publishNotificationState(favorite, repeat)
                }
        }
        // Flush a deferred personalization refresh once audio pauses.
        viewModelScope.launch {
            playback.state
                .map { it.isPlaying }
                .distinctUntilChanged()
                .collect { playing ->
                    if (!playing && personalRefreshPending) {
                        personalRefreshPending = false
                        loadPersonalHome(force = true)
                    }
                }
        }
    }

    private fun loadHomeQuickPicks() {
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            _isLoading.value = true
            var hasFreshCache = false
            try {
                // Show the cache first so the list fills immediately, then refresh from the network.
                val cached = withContext(Dispatchers.IO) { app.homeFeedCache.load() }
                if (cached != null && _homeSongs.value.isEmpty()) {
                    _homeSongs.value = cached.songs
                    _homeChips.value = cached.chips
                    _selectedChip.value = cached.chips.firstOrNull { it.id == cached.selectedChipId }
                    _chipSongs.value = cached.chipSongs
                    hasFreshCache = cached.isFresh(HOME_CACHE_TTL_MS) &&
                        cached.contentLocale == ContentLocale.cacheKey(prefs.appLanguage.code) &&
                        cached.songs.isNotEmpty() &&
                        cached.chips.isNotEmpty()
                }
                if (hasFreshCache) return@launch

                val feed = innerTube.fetchHome()
                if (feed.songs.isNotEmpty()) {
                    _homeSongs.value = feed.songs
                }
                if (feed.chips.isNotEmpty()) {
                    _homeChips.value = HomeChipMapper.forDisplay(feed.chips)
                }
                if (_homeSongs.value.isEmpty()) {
                    _homeSongs.value = localQuickPicks()
                }
                saveHomeCache()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load Home", e)
                // Keep local and offline collections working normally
            } finally {
                _isLoading.value = false
            }
        }
    }

    /** Selects or clears a mood chip, then loads its feed. */
    fun selectHomeChip(chip: HomeChip) {
        if (_selectedChip.value?.id == chip.id) {
            _selectedChip.value = null
            _chipSongs.value = emptyList()
            chipJob?.cancel()
            _isLoadingChip.value = false
            saveHomeCache()
            return
        }
        _selectedChip.value = chip
        val cached = chipCache[chip.id]
        if (cached != null) {
            _chipSongs.value = cached
            saveHomeCache()
            return
        }
        loadChipFeed(chip)
    }

    private fun loadChipFeed(chip: HomeChip) {
        chipJob?.cancel()
        if (!app.hasNetwork()) {
            _statusMessage.value = UiMessage(R.string.error_offline)
            return
        }
        chipJob = viewModelScope.launch {
            _isLoadingChip.value = true
            try {
                var songs = innerTube.fetchHomeChipFeed(chip)
                if (songs.isEmpty() && !chip.query.isNullOrBlank()) {
                    songs = innerTube.searchSongs(chip.query)
                }
                if (songs.isEmpty()) {
                    songs = innerTube.searchSongs(chip.label)
                }
                songs = songs.distinctBy { it.videoId }.take(CHIP_FEED_LIMIT)
                if (songs.isEmpty()) {
                    songs = localQuickPicks()
                }
                if (_selectedChip.value?.id == chip.id) {
                    _chipSongs.value = songs
                    if (songs.isNotEmpty()) {
                        chipCache[chip.id] = songs
                        saveHomeCache()
                    } else {
                        _statusMessage.value = UiMessage(R.string.error_search)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load chip ${chip.label}", e)
                if (_selectedChip.value?.id == chip.id) {
                    _statusMessage.value = UiMessage(R.string.error_search)
                }
            } finally {
                if (_selectedChip.value?.id == chip.id) _isLoadingChip.value = false
            }
        }
    }

    /** Loads a quick mix from a Home shortcut (for example, Indonesian Pop). */
    fun loadQuickMix(chip: HomeChip) {
        _selectedChip.value = chip
        if (chip.id == HomeChipMapper.CHARTS_CHIP_ID) {
            loadChart()
            return
        }
        val cached = chipCache[chip.id]
        if (cached != null) {
            _chipSongs.value = cached
            saveHomeCache()
        } else {
            loadChipFeed(chip)
        }
    }

    /**
     * Local fallback for Home when the YouTube feed has no songs. Play counts
     * come first; recent history covers a fresh install without aggregates.
     */
    private suspend fun localQuickPicks(): List<Song> {
        val top = withContext(Dispatchers.IO) { songStatsDao.top(HOME_FALLBACK_LIMIT) }
            .map { it.toSong() }
        val songs = top.ifEmpty { history.value }
        return songs.distinctBy { it.videoId }.take(HOME_FALLBACK_LIMIT)
    }

    private fun saveHomeCache() {
        val selected = _selectedChip.value
        val cached = me.yoganata.zyn.data.local.CachedHome(
            songs = _homeSongs.value.take(HOME_CACHE_SONG_LIMIT),
            chips = _homeChips.value,
            selectedChipId = selected?.id?.takeIf { it != HomeChipMapper.CHARTS_CHIP_ID },
            chipSongs = _chipSongs.value.take(CHIP_FEED_LIMIT),
            savedAt = System.currentTimeMillis(),
            contentLocale = ContentLocale.cacheKey(prefs.appLanguage.code)
        )
        viewModelScope.launch(Dispatchers.IO) { app.homeFeedCache.save(cached) }
    }

    /* ------------------------------------------------------------------ */
    /* Local personalization                                               */
    /* ------------------------------------------------------------------ */

    private fun loadPersonalState() {
        viewModelScope.launch {
            val hidden = withContext(Dispatchers.IO) { hiddenDao.all() }
            _hiddenArtists.value = hidden
                .filter { it.type == HiddenRecommendationType.ARTIST }
                .map { it.label ?: it.itemKey }
                .distinct()
            val hiddenSongs = hidden
                .filter { it.type == HiddenRecommendationType.SONG }
                .mapTo(HashSet()) { it.itemKey }
            hiddenSongIds.clear()
            hiddenSongIds.addAll(hiddenSongs)
            val hiddenArtistKeys = hidden
                .filter { it.type == HiddenRecommendationType.ARTIST }
                .mapTo(HashSet()) { it.itemKey.lowercase() }
            val cached = withContext(Dispatchers.IO) { personalHome.cachedRows() }
            if (cached != null && prefs.personalizationEnabled) {
                _personalRows.value = personalHome.filterHiddenRows(
                    rows = cached.rows,
                    hiddenSongs = hiddenSongs,
                    hiddenArtistKeys = hiddenArtistKeys
                )
            }
            // Setup is already visible from the first frame on a fresh install.
            // Do not build personal rows behind it; finishing setup refreshes them.
            if (!prefs.onboardingDone) return@launch
            if (!prefs.personalizationEnabled) return@launch
            delay(1_500)
            loadPersonalHome()
        }
    }

    /**
     * Recomputes personal rows from local history and the YouTube radio graph.
     * The cache is used first so the UI does not wait for the network.
     */
    private fun loadPersonalHome(force: Boolean = false) {
        if (!prefs.personalizationEnabled) {
            personalJob?.cancel()
            _personalRows.value = emptyList()
            _isLoadingPersonal.value = false
            return
        }
        val startedAt = System.currentTimeMillis()
        if (!force && startedAt - lastPersonalAttemptMs < PERSONAL_REFRESH_COOLDOWN_MS) return
        lastPersonalAttemptMs = startedAt
        personalJob?.cancel()
        personalJob = viewModelScope.launch {
            _isLoadingPersonal.value = true
            try {
                val snapshot = personalHome.load(
                    force = force,
                    startedAt = startedAt,
                    fallbackSongs = _homeSongs.value
                )
                _personalRows.value = snapshot.rows
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load personal recommendations", e)
            } finally {
                _isLoadingPersonal.value = false
            }
        }
    }

    /** Drops cached personal rows and refreshes after a taste change. */
    private fun refreshTaste() {
        personalHome.clearTasteCaches()
        app.personalHomeCache.clear()
        _personalRows.value = emptyList()
        lastPersonalAttemptMs = 0L
        if (prefs.personalizationEnabled) loadPersonalHome(force = true)
    }

    /**
     * Refreshes recommendations after several new plays. The network work is
     * deferred while audio is playing so a radio burst cannot starve ExoPlayer
     * on a low-RAM device.
     */
    private fun maybeRefreshPersonalAfterPlay() {
        if (!prefs.personalizationEnabled) return
        playsSincePersonalRefresh += 1
        if (playsSincePersonalRefresh < PERSONAL_REFRESH_PLAYS) return
        playsSincePersonalRefresh = 0
        if (playback.state.value.isPlaying) {
            personalRefreshPending = true
        } else {
            loadPersonalHome()
        }
    }

    /** Opens the optional artist picker from Settings. */
    fun openArtistPicker() {
        _showArtistPicker.value = true
        suggestArtists(prefs.favoriteGenres)
    }

    /** Closes the artist picker without saving. */
    fun closeArtistPicker() {
        _showArtistPicker.value = false
        artistSearch.clear()
    }

    /**
     * Searches YouTube Music for an artist outside the loaded genre list, so
     * the picker's field can find any name instead of only filtering the
     * suggestions already on screen. Typing again cancels the previous call.
     */
    fun searchArtists(query: String) {
        artistSearch.search(query)
    }

    /** Opens the optional genre picker from Settings. */
    fun openGenrePicker() {
        _showGenrePicker.value = true
    }

    /** Closes the genre picker without saving. */
    fun closeGenrePicker() {
        _showGenrePicker.value = false
    }

    fun suggestArtists(genres: List<String>) {
        artistSearch.clear()
        artistSetup.load(genres)
    }

    /** Appends one more artist-search page per selected genre. */
    fun loadMoreArtists() = artistSetup.loadMore()

    /**
     * Finishes the first-run setup. The device step is already complete; the
     * genre and artist pages may be empty because both are optional.
     */
    fun completeOnboarding(
        artists: List<String>,
        genres: List<String>,
        discovery: DiscoveryLevel
    ) {
        val cleanedArtists = cleanArtists(artists)
        val cleanedGenres = GenreCatalog.sanitize(genres)
        prefs.favoriteArtists = cleanedArtists
        prefs.favoriteGenres = cleanedGenres
        prefs.discoveryLevel = discovery
        prefs.onboardingDone = true
        playback.updateState {
            it.copy(
                favoriteArtists = cleanedArtists,
                favoriteGenres = cleanedGenres,
                discoveryLevel = discovery
            )
        }
        _showOnboarding.value = false
        artistSetup.clear()
        artistSearch.clear()
        refreshAfterArtistChange(cleanedArtists)
    }

    /** Saves artist choices from Settings without touching setup completion. */
    fun saveFavoriteArtists(artists: List<String>) {
        val cleaned = cleanArtists(artists)
        prefs.favoriteArtists = cleaned
        playback.updateState { it.copy(favoriteArtists = cleaned) }
        _showArtistPicker.value = false
        artistSearch.clear()
        refreshAfterArtistChange(cleaned)
    }

    /** Saves genre choices from Settings and rebuilds personal rows. */
    fun saveFavoriteGenres(genres: List<String>) {
        val cleaned = GenreCatalog.sanitize(genres)
        prefs.favoriteGenres = cleaned
        playback.updateState { it.copy(favoriteGenres = cleaned) }
        _showGenrePicker.value = false
        refreshTaste()
    }

    private fun cleanArtists(artists: List<String>): List<String> = artists
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(MAX_FAVORITE_ARTISTS)

    private fun refreshAfterArtistChange(cleaned: List<String>) {
        viewModelScope.launch {
            // An artist picked again must not stay blocked.
            cleaned.forEach { artist ->
                hiddenDao.remove(HiddenRecommendationType.ARTIST, artist)
            }
            _hiddenArtists.update { hidden ->
                hidden.filterNot { blocked ->
                    cleaned.any { it.equals(blocked, ignoreCase = true) }
                }
            }
            relatedCache.clear()
            refreshTaste()
        }
    }

    /** Enables/disables local personalization. */
    fun setPersonalizationEnabled(enabled: Boolean) {
        prefs.personalizationEnabled = enabled
        playback.updateState { it.copy(personalizationEnabled = enabled) }
        if (!enabled) {
            personalJob?.cancel()
            playback.clearActiveSession()
            _personalRows.value = emptyList()
            _isLoadingPersonal.value = false
            playsSincePersonalRefresh = 0
            personalRefreshPending = false
        } else {
            loadPersonalHome(force = true)
        }
    }

    /** Changes the recommendation exploration level. */
    fun setDiscoveryLevel(level: DiscoveryLevel) {
        prefs.discoveryLevel = level
        playback.updateState { it.copy(discoveryLevel = level) }
        if (prefs.personalizationEnabled) loadPersonalHome(force = true)
    }

    /** Enables Android 12+ dynamic accent color (lavender fallback on older versions). */
    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.dynamicColorEnabled = enabled
        playback.updateState { it.copy(dynamicColorEnabled = enabled) }
    }

    /** Hides one song from future recommendations. */
    fun hideSong(song: Song) {
        viewModelScope.launch {
            hiddenDao.insert(
                HiddenRecommendationEntity(
                    type = HiddenRecommendationType.SONG,
                    itemKey = song.videoId,
                    label = song.title
                )
            )
            hiddenSongIds.add(song.videoId)
            _personalRows.update { rows ->
                rows.mapNotNull { row ->
                    val songs = row.songs.filterNot { it.videoId == song.videoId }
                    if (songs.isEmpty()) null else row.copy(songs = songs)
                }
            }
            _relatedSongs.update { songs -> songs.filterNot { it.videoId == song.videoId } }
            _hiddenUndo.value = HiddenUndo(
                type = HiddenRecommendationType.SONG,
                key = song.videoId,
                label = song.title
            )
        }
    }

    /** Hides every song by [artist] from future recommendations. */
    fun hideArtist(artist: String) {
        val clean = artist.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            hiddenDao.insert(
                HiddenRecommendationEntity(
                    type = HiddenRecommendationType.ARTIST,
                    itemKey = clean,
                    label = clean
                )
            )
            _hiddenArtists.update { list -> (list + clean).distinct() }
            _personalRows.update { rows ->
                rows.mapNotNull { row ->
                    if (row.artist?.equals(clean, ignoreCase = true) == true) return@mapNotNull null
                    val songs = row.songs.filterNot { it.artist.equals(clean, ignoreCase = true) }
                    if (songs.isEmpty()) null else row.copy(songs = songs)
                }
            }
            _relatedSongs.update { songs ->
                songs.filterNot { it.artist.equals(clean, ignoreCase = true) }
            }
            _hiddenUndo.value = HiddenUndo(
                type = HiddenRecommendationType.ARTIST,
                key = clean,
                label = clean
            )
        }
    }

    /** Restores the last negative feedback. */
    fun undoHide() {
        val undo = _hiddenUndo.value ?: return
        viewModelScope.launch {
            hiddenDao.remove(undo.type, undo.key)
            if (undo.type == HiddenRecommendationType.ARTIST) {
                _hiddenArtists.update { list -> list.filterNot { it.equals(undo.key, true) } }
            } else {
                hiddenSongIds.remove(undo.key)
            }
            relatedCache.clear()
            _hiddenUndo.value = null
            loadPersonalHome(force = true)
        }
    }

    fun clearHiddenUndo() {
        _hiddenUndo.value = null
    }

    /** Removes one artist from the block list (from Settings). */
    fun removeHiddenArtist(artist: String) {
        viewModelScope.launch {
            hiddenDao.remove(HiddenRecommendationType.ARTIST, artist)
            _hiddenArtists.update { list -> list.filterNot { it.equals(artist, true) } }
            relatedCache.clear()
            loadPersonalHome(force = true)
        }
    }

    /** Clears personalization stats and feedback; favorites/playlists remain. */
    fun clearPersonalSignals() {
        viewModelScope.launch {
            app.statsRecorder.clear()
            hiddenDao.clear()
            playback.clearActiveSession()
            hiddenSongIds.clear()
            relatedCache.clear()
            personalHome.clearTasteCaches()
            withContext(Dispatchers.IO) { app.personalHomeCache.clear() }
            _personalRows.value = emptyList()
            _hiddenArtists.value = emptyList()
            playsSincePersonalRefresh = 0
            personalRefreshPending = false
            _statusMessage.value = UiMessage(R.string.personal_cleared)
            loadPersonalHome(force = true)
        }
    }

    /** Searches through InnerTube; a blank query returns to Explore's default view. */
    fun search(query: String) {
        suggestions.clear()
        val term = query.trim()
        if (term.isNotEmpty()) {
            val next = (listOf(term) + _recentSearches.value.filterNot {
                it.equals(term, ignoreCase = true)
            }).take(8)
            _recentSearches.value = next
            prefs.recentSearches = next
        }
        exploreSearch.search(query)
        if (query.isBlank()) loadExplore()
    }

    /** Drops the saved search terms shown under the Explore search field. */
    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        prefs.recentSearches = emptyList()
    }

    /** Removes one saved search term. */
    fun removeRecentSearch(term: String) {
        val next = _recentSearches.value.filterNot { it.equals(term, ignoreCase = true) }
        _recentSearches.value = next
        prefs.recentSearches = next
    }

    fun setSearchFilter(filter: ExploreSearch.Filter) = exploreSearch.setFilter(filter)

    fun loadMoreSearch() = exploreSearch.loadMore()

    fun openRemotePlaylist(summary: PlaylistSummary) = exploreSearch.openPlaylist(summary)

    fun openRemoteAlbum(summary: PlaylistSummary) = exploreSearch.openAlbum(summary)

    fun openRemoteArtist(summary: PlaylistSummary) = exploreSearch.openArtist(summary)

    /** Opens the artist page that best matches [name], from the song menus. */
    fun openArtistByName(name: String) = exploreSearch.openArtistByName(name)

    /** Opens the album page that best matches a song's title and artist. */
    fun openAlbumByName(title: String, artist: String) =
        exploreSearch.openAlbumByName(title, artist)

    /** Starts a radio queue seeded by [song]. */
    fun startRadio(song: Song) = playback.playAll(
        list = listOf(song),
        sourceLabel = app.getString(R.string.song_radio_source, song.title),
        sourceKey = QueueSourceKey.radio(song.videoId)
    )

    /** Opens the credits sheet for [song]. */
    fun openSongCredits(song: Song) = creditsController.open(song)

    fun retrySongCredits() = creditsController.retry()

    fun closeSongCredits() = creditsController.close()

    /** Updates the Explore autocomplete list; blank input clears it. */
    fun loadSearchSuggestions(query: String) = suggestions.load(query)

    fun openNewReleases() = discover.openNewReleases()

    fun openCharts() = discover.openCharts()

    fun closeDiscoverPage() = discover.closePage()

    fun retryNewReleases() = discover.loadNewReleases(force = true)

    fun retryCharts() = discover.loadCharts(force = true)

    fun selectChartCountry(code: String) = discover.selectCountry(code)

    fun closeRemotePlaylist() = exploreSearch.closePlaylist()

    /** Closes the whole remote detail stack, for tab switches. */
    fun closeRemotePlaylistStack() = exploreSearch.closeAllPlaylist()

    fun loadMoreRemotePlaylist() = exploreSearch.loadMorePlaylist()

    /**
     * Loads the rest of the open playlist before starting it, so Play and
     * Shuffle do not silently stop at the first search page.
     */
    fun playRemotePlaylist(shuffled: Boolean) {
        if (exploreSearch.isPreparingPlaylist.value) return
        val state = exploreSearch.remotePlaylist.value ?: return
        val summary = state.summary
        viewModelScope.launch {
            exploreSearch.setPreparingPlaylist(true)
            try {
                val songs = exploreSearch.completePlaylistSongs()
                if (songs.isEmpty()) return@launch
                if (exploreSearch.remotePlaylist.value?.summary != summary) return@launch
                val sourceKey = if (state.kind == ExploreSearch.RemoteKind.ARTIST) {
                    QueueSourceKey.remoteArtist(summary.browseId)
                } else {
                    QueueSourceKey.remotePlaylist(summary.browseId)
                }
                if (shuffled) {
                    playback.playAllShuffled(songs, summary.title, sourceKey)
                } else {
                    playback.playAll(songs, summary.title, sourceKey = sourceKey)
                }
            } finally {
                exploreSearch.setPreparingPlaylist(false)
            }
        }
    }

    /**
     * Saves the open remote playlist, album, or artist as a local playlist.
     * Pulls the remaining pages first so the copy is complete.
     */
    fun saveRemoteCollectionToLibrary() {
        if (exploreSearch.isPreparingPlaylist.value) return
        val summary = exploreSearch.remotePlaylist.value?.summary ?: return
        if (playlists.value.any { it.playlist.name.equals(summary.title, ignoreCase = true) }) {
            _statusMessage.value = UiMessage(
                R.string.playlist_already_in_library,
                listOf(summary.title)
            )
            return
        }
        viewModelScope.launch {
            exploreSearch.setPreparingPlaylist(true)
            try {
                val songs = exploreSearch.completePlaylistSongs()
                if (songs.isEmpty()) return@launch
                localPlaylists.saveCollection(summary.title, songs)
            } finally {
                exploreSearch.setPreparingPlaylist(false)
            }
        }
    }

    /**
     * Downloads every song of the open remote playlist. Remaining continuation
     * pages are pulled first so a playlist longer than one search page is not
     * cut at the first 100 songs.
     */
    fun downloadRemotePlaylist() {
        if (exploreSearch.isPreparingPlaylist.value) return
        val summary = exploreSearch.remotePlaylist.value?.summary ?: return
        viewModelScope.launch {
            exploreSearch.setPreparingPlaylist(true)
            try {
                val songs = exploreSearch.completePlaylistSongs()
                if (songs.isEmpty()) return@launch
                if (exploreSearch.remotePlaylist.value?.summary != summary) return@launch
                downloadAllSongs(songs)
            } finally {
                exploreSearch.setPreparingPlaylist(false)
            }
        }
    }

    /** Saves an album into the library and, when enabled, downloads it. */
    fun toggleSavedAlbum(summary: PlaylistSummary) {
        val wasSaved = libraryCollection.albumIds.value.contains(summary.browseId)
        libraryCollection.toggleAlbum(summary)
        if (!wasSaved && prefs.autoDownloadSavedCollections) {
            viewModelScope.launch {
                val songs = runCatching {
                    var all = emptyList<Song>()
                    var token: String? = null
                    do {
                        val page = innerTube.fetchPlaylistSongsPage(summary.browseId, token)
                        all = (all + page.songs).distinctBy { it.videoId }
                        token = page.continuation
                    } while (!token.isNullOrBlank())
                    all
                }.getOrDefault(emptyList())
                if (songs.isNotEmpty()) downloadAllSongs(songs)
            }
        }
    }

    /** Loads Explore's YouTube rows: moods, chart, new releases, and charts. */
    fun loadExplore() {
        exploreGenreState.load()
        loadChart()
        discover.loadNewReleases()
        discover.loadCharts()
    }

    /** Loads or reuses the regional chart playlist. */
    fun loadChart(force: Boolean = false) {
        val fresh = chartLoadedAt > 0L &&
            System.currentTimeMillis() - chartLoadedAt <= CHART_CACHE_TTL_MS
        if (!force && fresh && _chartSongs.value.isNotEmpty()) {
            if (_selectedChip.value?.id == HomeChipMapper.CHARTS_CHIP_ID) {
                _chipSongs.value = _chartSongs.value
            }
            return
        }
        if (!app.hasNetwork()) {
            if (_chartSongs.value.isEmpty()) {
                _statusMessage.value = UiMessage(R.string.error_offline)
            }
            return
        }
        chartJob?.cancel()
        chartJob = viewModelScope.launch {
            _isLoadingChart.value = true
            if (_selectedChip.value?.id == HomeChipMapper.CHARTS_CHIP_ID) {
                _isLoadingChip.value = true
            }
            try {
                val feed = innerTube.fetchChartFeed()
                if (feed != null) {
                    _chartTitle.value = feed.title
                    _chartSongs.value = feed.songs.take(CHIP_FEED_LIMIT)
                    chartLoadedAt = System.currentTimeMillis()
                    if (_selectedChip.value?.id == HomeChipMapper.CHARTS_CHIP_ID) {
                        _chipSongs.value = _chartSongs.value
                    }
                } else if (_chartSongs.value.isEmpty()) {
                    _statusMessage.value = UiMessage(R.string.error_search)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load charts", e)
                if (_chartSongs.value.isEmpty()) {
                    _statusMessage.value = UiMessage(R.string.error_search)
                }
            } finally {
                _isLoadingChart.value = false
                if (_selectedChip.value?.id == HomeChipMapper.CHARTS_CHIP_ID) {
                    _isLoadingChip.value = false
                }
            }
        }
    }

    /** Selects a YouTube mood/genre in Explore and loads its song feed. */
    fun selectExploreGenre(chip: HomeChip) = exploreGenreState.select(chip)

    /**
     * Changes the display language, drops content cached in the old language,
     * and reloads Home and personal rows with the new `hl` value.
     */
    fun setAppLanguage(language: AppLanguage) {
        prefs.appLanguage = language
        homeJob?.cancel()
        chipJob?.cancel()
        app.homeFeedCache.clear()
        app.personalHomeCache.clear()
        chipCache.clear()
        _homeSongs.value = emptyList()
        _homeChips.value = emptyList()
        _selectedChip.value = null
        _chipSongs.value = emptyList()
        exploreSearch.clear()
        _personalRows.value = emptyList()
        _chartTitle.value = null
        _chartSongs.value = emptyList()
        chartLoadedAt = 0L
        exploreGenreState.clear()
        playback.updateState { it.copy(appLanguage = language) }
        loadHomeQuickPicks()
        loadPersonalHome(force = true)
        loadExplore()
    }

    private val lyricsTranslator = app.lyricsTranslator
    private var lyricsTranslationJob: Job? = null

    /** Fetches plain and synchronized lyrics from LRCLIB for the current song. */
    fun loadLyricsForCurrent() {
        val song = playback.state.value.currentSong ?: return
        if (_lyricsState.value !is LyricsState.Idle) return
        viewModelScope.launch {
            _lyricsState.value = LyricsState.Loading
            try {
                val lyrics = innerTube.fetchLyrics(song.title, song.artist)
                // Ignore the result if the user has changed songs.
                if (playback.state.value.currentSong?.videoId == song.videoId) {
                    _lyricsState.value = if (lyrics != null) {
                        LyricsState.Loaded(lyrics.plain, lyrics.lines)
                    } else {
                        LyricsState.NotFound
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load lyrics", e)
                if (playback.state.value.currentSong?.videoId == song.videoId) {
                    _lyricsState.value = LyricsState.Error
                }
            }
        }
    }

    /** Romanizes the loaded lyrics through the configured AI provider. */
    fun romanizeLyricsForCurrent() {
        val song = playback.state.value.currentSong ?: return
        val loaded = _lyricsState.value as? LyricsState.Loaded ?: return
        if (loaded.isTranslating) return
        val baseUrl = prefs.lyricsAiBaseUrl
        val model = prefs.lyricsAiModel
        val apiKey = prefs.lyricsAiApiKey
        if (apiKey.isBlank() && baseUrl.isBlank()) {
            _statusMessage.value = UiMessage(R.string.lyrics_translate_no_key)
            return
        }
        val sourceLines = if (loaded.lines.isNotEmpty()) {
            loaded.lines.map { it.text }
        } else {
            loaded.text.lines()
        }
        if (sourceLines.all { it.isBlank() }) return
        lyricsTranslationJob?.cancel()
        _lyricsState.value = loaded.copy(isTranslating = true)
        lyricsTranslationJob = viewModelScope.launch {
            try {
                val romanized = lyricsTranslator.romanizeLines(
                    lines = sourceLines,
                    baseUrl = baseUrl,
                    model = model,
                    apiKey = apiKey
                )
                if (playback.state.value.currentSong?.videoId != song.videoId) return@launch
                val current = _lyricsState.value as? LyricsState.Loaded ?: return@launch
                if (romanized == sourceLines) {
                    _lyricsState.value = current.copy(isTranslating = false)
                    _statusMessage.value = UiMessage(R.string.lyrics_translate_failed)
                    return@launch
                }
                val romanizedTimed = if (current.lines.isNotEmpty() &&
                    romanized.size == current.lines.size
                ) {
                    current.lines.mapIndexed { index, line ->
                        line.copy(text = romanized[index])
                    }
                } else {
                    emptyList()
                }
                _lyricsState.value = current.copy(
                    romanizedText = romanized.joinToString("\n"),
                    romanizedLines = romanizedTimed,
                    isTranslating = false
                )
                prefs.lyricsDisplayMode =
                    me.yoganata.zyn.data.model.LyricsDisplayMode.ROMANIZED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to romanize lyrics", e)
                val current = _lyricsState.value as? LyricsState.Loaded
                if (current != null) {
                    _lyricsState.value = current.copy(isTranslating = false)
                }
                _statusMessage.value = UiMessage(R.string.lyrics_translate_failed)
            }
        }
    }

    /** Translates the loaded lyrics through the configured AI provider. */
    fun translateLyricsForCurrent() {
        val song = playback.state.value.currentSong ?: return
        val loaded = _lyricsState.value as? LyricsState.Loaded ?: return
        if (loaded.isTranslating) return
        val baseUrl = prefs.lyricsAiBaseUrl
        val model = prefs.lyricsAiModel
        val apiKey = prefs.lyricsAiApiKey
        if (apiKey.isBlank() && baseUrl.isBlank()) {
            _statusMessage.value = UiMessage(R.string.lyrics_translate_no_key)
            return
        }
        val targetCode = prefs.lyricsTranslationLanguage.ifBlank {
            prefs.appLanguage.code
        }
        val targetName = lyricLanguageName(targetCode)
        val sourceLines = if (loaded.lines.isNotEmpty()) {
            loaded.lines.map { it.text }
        } else {
            loaded.text.lines()
        }
        if (sourceLines.all { it.isBlank() }) return
        lyricsTranslationJob?.cancel()
        _lyricsState.value = loaded.copy(isTranslating = true)
        lyricsTranslationJob = viewModelScope.launch {
            try {
                val translated = lyricsTranslator.translateLines(
                    lines = sourceLines,
                    baseUrl = baseUrl,
                    model = model,
                    apiKey = apiKey,
                    targetLanguageName = targetName
                )
                if (playback.state.value.currentSong?.videoId != song.videoId) return@launch
                val current = _lyricsState.value as? LyricsState.Loaded ?: return@launch
                if (translated == sourceLines) {
                    _lyricsState.value = current.copy(isTranslating = false)
                    _statusMessage.value = UiMessage(R.string.lyrics_translate_failed)
                    return@launch
                }
                val translatedTimed = if (current.lines.isNotEmpty() &&
                    translated.size == current.lines.size
                ) {
                    current.lines.mapIndexed { index, line ->
                        line.copy(text = translated[index])
                    }
                } else {
                    emptyList()
                }
                _lyricsState.value = current.copy(
                    translatedText = translated.joinToString("\n"),
                    translatedLines = translatedTimed,
                    isTranslating = false
                )
                prefs.lyricsDisplayMode =
                    me.yoganata.zyn.data.model.LyricsDisplayMode.TRANSLATED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to translate lyrics", e)
                val current = _lyricsState.value as? LyricsState.Loaded
                if (current != null) {
                    _lyricsState.value = current.copy(isTranslating = false)
                }
                _statusMessage.value = UiMessage(R.string.lyrics_translate_failed)
            }
        }
    }

    /** Human-readable language name sent to the translation provider. */
    private fun lyricLanguageName(code: String): String = when (code.lowercase()) {
        "id", "in" -> "Indonesian"
        "en" -> "English"
        else -> code.ifBlank { "English" }
    }

    /** Saves the AI lyrics provider settings. The key never enters a backup. */
    fun setLyricsAiSettings(baseUrl: String, model: String, apiKey: String, language: String) {
        prefs.lyricsAiBaseUrl = baseUrl
        prefs.lyricsAiModel = model
        prefs.lyricsAiApiKey = apiKey
        prefs.lyricsTranslationLanguage = language
    }

    /**
     * Loads "Related" recommendations for the active song. Results are capped at
     * 25 songs, seed songs and duplicates are removed, then cached per videoId.
     */
    fun loadRelated() {
        val song = playback.state.value.currentSong ?: return
        val cached = relatedCache[song.videoId]
        if (cached != null) {
            _relatedSongs.value = filterHiddenSongs(cached)
            return
        }
        if (!app.hasNetwork()) {
            _statusMessage.value = UiMessage(R.string.error_offline)
            return
        }
        relatedJob?.cancel()
        relatedJob = viewModelScope.launch {
            _isLoadingRelated.value = true
            try {
                val page = innerTube.fetchRadioSongs(song.videoId)
                val songs = filterHiddenSongs(
                    page.songs
                        .filter { it.videoId != song.videoId }
                        .distinctBy { it.videoId }
                ).take(RELATED_LIMIT)
                relatedCache[song.videoId] = songs
                if (playback.state.value.currentSong?.videoId == song.videoId) {
                    _relatedSongs.value = songs
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load related songs", e)
                if (playback.state.value.currentSong?.videoId == song.videoId) {
                    _statusMessage.value = UiMessage(R.string.error_search)
                }
            } finally {
                if (playback.state.value.currentSong?.videoId == song.videoId) {
                    _isLoadingRelated.value = false
                }
            }
        }
    }

    /** Filters hidden songs/artists and AI-blocklisted artists from a list. */
    private fun filterHiddenSongs(songs: List<Song>): List<Song> {
        val hasHidden = hiddenSongIds.isNotEmpty() || _hiddenArtists.value.isNotEmpty()
        if (!hasHidden && !prefs.blockAiArtists) return songs
        val artists = _hiddenArtists.value.mapTo(HashSet()) { it.trim().lowercase() }
        return songs.filterNot { song ->
            song.videoId in hiddenSongIds ||
                song.artist.trim().lowercase() in artists ||
                isAiBlockedArtist(song.artist)
        }
    }

    /** Saves lite mode and applies it to the UI. */
    fun setLiteMode(enabled: Boolean) {
        prefs.liteMode = enabled
        playback.updateState { it.copy(liteMode = enabled) }
    }

    /** Saves the UI animation preference. */
    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.animationsEnabled = enabled
        playback.updateState { it.copy(animationsEnabled = enabled) }
    }

    /** Saves the karaoke preference (lyric highlight follows the song). */
    fun setKaraokeEnabled(enabled: Boolean) {
        prefs.karaokeEnabled = enabled
        playback.updateState { it.copy(karaokeEnabled = enabled) }
    }

    /** Saves the silence-skip switch and pushes it to the service players. */
    fun setSkipSilenceEnabled(enabled: Boolean) {
        playback.setSkipSilenceEnabled(enabled)
    }

    /** Mode for lyrics: original, translated, or romanized. */
    fun setLyricsMode(mode: LyricsDisplayMode) {
        prefs.lyricsDisplayMode = mode
    }

    /** Current lyrics display mode. */
    val lyricsDisplayMode: LyricsDisplayMode get() = prefs.lyricsDisplayMode

    /** Saved AI provider settings for lyric translation. */
    val lyricsAiBaseUrl: String get() = prefs.lyricsAiBaseUrl
    val lyricsAiModel: String get() = prefs.lyricsAiModel
    val lyricsAiApiKey: String get() = prefs.lyricsAiApiKey
    val lyricsTranslationLanguage: String get() = prefs.lyricsTranslationLanguage

    /** True once the user granted media access for the local library. */
    val localLibraryGranted: Boolean get() = prefs.localLibraryGranted

    /** Asks the system for media access, then scans the device library. */
    fun requestLocalLibrary() {
        if (!prefs.localLibraryGranted) {
            prefs.localLibraryGranted = true
        }
        localLibrary.scanDeviceLibrary()
    }

    /** Remembers picked audio files as imported local tracks. */
    fun importLocalFiles(uris: List<Uri>) {
        localLibrary.addImported(uris)
    }

    /** Removes one imported local file from the local library. */
    fun removeLocalImport(song: Song) {
        localLibrary.removeImported(song)
    }

    /** Re-scans MediaStore for device audio files. */
    fun refreshLocalLibrary() {
        localLibrary.scanDeviceLibrary()
    }

    /** Saves the explicit-content filter. */
    fun setExplicitFilter(filter: ExplicitFilter) {
        playback.setExplicitFilter(filter)
    }

    // These three switches are plain preferences, so they also need Compose
    // state: without it the switch kept its old value after a tap, and the
    // block-AI filter did not apply until the settings screen was reopened.
    private var autoDownloadOnLikeState by mutableStateOf(prefs.autoDownloadOnLike)
    val autoDownloadOnLike: Boolean get() = autoDownloadOnLikeState

    private var autoDownloadSavedCollectionsState by
        mutableStateOf(prefs.autoDownloadSavedCollections)
    val autoDownloadSavedCollections: Boolean get() = autoDownloadSavedCollectionsState

    private var blockAiArtistsState by mutableStateOf(prefs.blockAiArtists)
    val blockAiArtists: Boolean get() = blockAiArtistsState

    fun setAutoDownloadOnLike(enabled: Boolean) {
        prefs.autoDownloadOnLike = enabled
        autoDownloadOnLikeState = enabled
    }

    fun setAutoDownloadSavedCollections(enabled: Boolean) {
        prefs.autoDownloadSavedCollections = enabled
        autoDownloadSavedCollectionsState = enabled
    }

    fun setBlockAiArtists(enabled: Boolean) {
        prefs.blockAiArtists = enabled
        blockAiArtistsState = enabled
        if (enabled) refreshAiBlocklist()
    }

    private val aiBlocklist = app.aiArtistBlocklist

    /** Parsed blocklist entries; empty while disabled or never downloaded. */
    @Volatile
    private var aiBlocklistEntries: Set<String> =
        me.yoganata.zyn.data.remote.AiArtistBlocklist.parse(prefs.aiBlocklistCache)

    /** True when [artist] is on the AI blocklist and blocking is on. */
    fun isAiBlockedArtist(artist: String?): Boolean {
        if (!prefs.blockAiArtists || aiBlocklistEntries.isEmpty()) return false
        return me.yoganata.zyn.data.remote.AiArtistBlocklist.matches(
            entries = aiBlocklistEntries,
            artistName = artist,
            channelId = null
        )
    }

    /** Downloads the blocklist at most once a day; keeps the cached copy. */
    fun refreshAiBlocklist(force: Boolean = false) {
        if (!prefs.blockAiArtists) return
        val now = System.currentTimeMillis()
        if (!force && aiBlocklistEntries.isNotEmpty() &&
            now - prefs.aiBlocklistUpdatedAt < AI_BLOCKLIST_REFRESH_MS
        ) {
            return
        }
        viewModelScope.launch {
            val body = aiBlocklist.fetch() ?: return@launch
            val parsed = me.yoganata.zyn.data.remote.AiArtistBlocklist.parse(body)
            if (parsed.isEmpty()) return@launch
            prefs.aiBlocklistCache = body
            prefs.aiBlocklistUpdatedAt = now
            aiBlocklistEntries = parsed
        }
    }

    /** Saves the cover decode quality. */
    fun setCoverQuality(quality: CoverQuality) {
        prefs.coverQuality = quality
        playback.updateState { it.copy(coverQuality = quality) }
    }

    /** Saves the player artwork treatment. */
    fun setPlayerLayout(layout: PlayerLayout) {
        prefs.playerLayout = layout
        playback.updateState { it.copy(playerLayout = layout) }
    }

    /** Saves the artist page header treatment. */
    fun setArtistPageLayout(layout: ArtistPageLayout) {
        prefs.artistPageLayout = layout
        playback.updateState { it.copy(artistPageLayout = layout) }
    }

    /** Re-reads the image cache size from Coil. */
    fun refreshImageCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _imageCacheBytes.value = app.imageCacheSizeBytes()
        }
    }

    /** Clears the memory and disk image cache. */
    fun clearImageCache() {
        viewModelScope.launch(Dispatchers.IO) {
            app.clearImageCaches()
            _imageCacheBytes.value = app.imageCacheSizeBytes()
            _statusMessage.value = UiMessage(R.string.cache_cleared)
        }
    }

    /** Manual update check from Settings; opens the sheet. */
    fun checkForUpdates() = update.checkForUpdates()

    /** Opens the sheet for a version found by the silent check. */
    fun showUpdateSheet() = update.showUpdateSheet()

    /** Hides the sheet without dismissing the version. */
    fun hideUpdateSheet() = update.hideUpdateSheet()

    /** Downloads the found update APK and verifies it. */
    fun downloadUpdate() = update.downloadUpdate()

    /** Cancels an in-flight download and keeps the version available. */
    fun cancelUpdateDownload() = update.cancelUpdateDownload()

    /** Opens the package installer, or the unknown-sources permission settings. */
    fun installUpdate() = update.installUpdate()

    /** Stops offering this version until a newer one appears. */
    fun ignoreUpdateVersion() = update.ignoreUpdateVersion()

    /** Retries the check or download for the current stage. */
    fun retryUpdate() = update.retryUpdate()

    /** Adds or removes [song] from the local favorites. */
    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            if (favoriteDao.isFavorite(song.videoId)) {
                favoriteDao.delete(song.videoId)
            } else {
                favoriteDao.insert(song.toFavoriteEntity())
                // Auto-download only streamed tracks; local files are already here.
                if (prefs.autoDownloadOnLike && song.localUri.isNullOrBlank()) {
                    offlineDownloads.download(song)
                }
            }
        }
    }

    /** Creates a new local playlist and optionally inserts [initialSong]. */
    fun createPlaylist(name: String, initialSong: Song? = null) =
        localPlaylists.create(name, initialSong)

    /** Adds [song] to playlist [playlistId], at the end of the current order. */
    fun addSongToPlaylist(playlistId: Long, song: Song) =
        localPlaylists.add(playlistId, song)

    /** Renames a local playlist. */
    fun renamePlaylist(playlistId: Long, name: String) =
        localPlaylists.rename(playlistId, name)

    /** Persists a new song order for a local playlist. */
    fun reorderPlaylist(playlistId: Long, videoIds: List<String>) =
        localPlaylists.reorder(playlistId, videoIds)

    /** Removes [song] and keeps it for the snackbar Undo. */
    fun removeSongFromPlaylist(playlistId: Long, song: Song, position: Int) =
        localPlaylists.removeSong(playlistId, song, position)

    /** Puts the last removed song back into its playlist. */
    fun undoPlaylistRemoval() = localPlaylists.undoRemoval()

    /** Clears the pending playlist removal once the snackbar has gone. */
    fun clearPlaylistRemoval() = localPlaylists.clearRemoval()

    /** Deletes the local playlist with [playlistId]. */
    fun deletePlaylist(playlistId: Long) = localPlaylists.delete(playlistId)

    /** Downloads or removes [song] from offline storage. */
    fun toggleOfflineDownload(song: Song) = offlineDownloads.toggle(song)

    fun removeOfflineSongs(songs: List<Song>) = offlineDownloads.removeSongs(songs)

    fun removeAllOfflineDownloads() = offlineDownloads.removeAllDownloads()

    /** Downloads every song in [songs] sequentially for offline mode. */
    fun downloadAllSongs(songs: List<Song>) = offlineDownloads.downloadAll(songs)

    fun exportBackup(uri: Uri) = backup.export(uri)

    fun importBackup(uri: Uri) = backup.restore(uri)

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    /* ------------------------------------------------------------------ */
    /* Playback delegation                                                 */
    /* ------------------------------------------------------------------ */

    fun playSongFromList(
        song: Song,
        list: List<Song>,
        sourceLabel: String? = null,
        sourceKey: String? = null
    ) = playback.playSongFromList(song, list, sourceLabel, sourceKey)

    fun playAll(
        list: List<Song>,
        sourceLabel: String? = null,
        sourceKey: String? = null
    ) = playback.playAll(list, sourceLabel, sourceKey = sourceKey)

    fun playAllShuffled(
        list: List<Song>,
        sourceLabel: String? = null,
        sourceKey: String? = null
    ) = playback.playAllShuffled(list, sourceLabel, sourceKey)

    fun playNextInQueue(song: Song) = playback.playNextInQueue(song)

    fun addToQueue(song: Song) = playback.addToQueue(song)

    fun removeQueueItems(indices: Collection<Int>) = playback.removeQueueItems(indices)

    fun undoQueueRemoval() = playback.undoQueueRemoval()

    fun clearQueueUndo() = playback.clearQueueUndo()

    fun moveQueueItem(from: Int, to: Int) = playback.moveQueueItem(from, to)

    fun togglePlayPause() = playback.togglePlayPause()

    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)

    fun playNext(fromAutoEnd: Boolean = false) = playback.playNext(fromAutoEnd)

    fun playPrevious() = playback.playPrevious()

    /** Android Auto asked the app queue to start [request]. */
    fun playAutoRequest(request: PlaybackCommandBus.PlayRequest) {
        val songs = request.songs
        if (songs.isEmpty()) return
        val start = songs.getOrNull(request.startIndex) ?: songs.first()
        if (songs.size == 1) {
            playback.playAll(songs, request.sourceLabel)
        } else {
            playback.playSongFromList(start, songs, request.sourceLabel)
        }
    }

    fun jumpToQueueIndex(index: Int) = playback.jumpToQueueIndex(index)

    fun toggleShuffle() = playback.toggleShuffle()

    fun cycleRepeatMode() = playback.cycleRepeatMode()

    fun setTransitionMode(mode: TransitionMode) = playback.setTransitionMode(mode)

    fun setAudioQuality(quality: AudioQuality) = playback.setAudioQuality(quality)

    fun setSleepTimer(minutes: Int?) = playback.setSleepTimer(minutes)

    fun setSleepAtEndOfSong(enabled: Boolean) = playback.setSleepAtEndOfSong(enabled)

    fun currentPositionMs(): Long = playback.currentPositionMs()

    private companion object {
        /** How long the Home cache is fresh before a network refresh. */
        const val HOME_CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        const val AI_BLOCKLIST_REFRESH_MS = 24L * 60L * 60L * 1000L

        /** Quick Picks song limit stored in the Home cache. */
        const val HOME_CACHE_SONG_LIMIT = 40
        const val HOME_FALLBACK_LIMIT = 20

        /** Song limit per mood chip feed. */
        const val CHIP_FEED_LIMIT = 30

        /** Number of chip feeds kept in memory. */
        const val CHIP_CACHE_MAX = 6

        /** Song limit on the Related tab. */
        const val RELATED_LIMIT = 25

        /** Number of Related results cached per song. */
        const val RELATED_CACHE_MAX = 5

        /** Regional chart cache age. */
        const val CHART_CACHE_TTL_MS = 6L * 60L * 60L * 1000L

        /** Minimum delay between recomputations to avoid flooding the network. */
        const val PERSONAL_REFRESH_COOLDOWN_MS = 5L * 60L * 1000L

        /** Number of new plays before recommendations are recomputed. */
        const val PERSONAL_REFRESH_PLAYS = 3

        /** Favorite artist limit from setup. */
        const val MAX_FAVORITE_ARTISTS = 5
    }

    override fun onCleared() {
        playback.release()
        offlineDownloads.cancelBulk()
        super.onCleared()
    }
}
