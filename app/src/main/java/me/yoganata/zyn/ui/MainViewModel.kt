package me.yoganata.zyn.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import me.yoganata.zyn.BuildConfig
import me.yoganata.zyn.MusicApplication
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppLanguage
import me.yoganata.zyn.data.local.AudioQuality
import me.yoganata.zyn.data.local.CachedPersonalHome
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.FavoriteEntity
import me.yoganata.zyn.data.local.HiddenRecommendationEntity
import me.yoganata.zyn.data.local.HiddenRecommendationType
import me.yoganata.zyn.data.local.HistoryEntity
import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.PlaylistSongEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.QueueSnapshot
import me.yoganata.zyn.data.local.TransitionMode
import me.yoganata.zyn.data.local.toPlayStat
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.HomeChipMapper
import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.PersonalRowIds
import me.yoganata.zyn.data.model.PlayStat
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.personalization.RecommendationCandidate
import me.yoganata.zyn.data.personalization.RecommendationEngine
import me.yoganata.zyn.data.personalization.RecommendationSeed
import me.yoganata.zyn.data.remote.ContentLocale
import me.yoganata.zyn.data.update.UpdateChecker
import me.yoganata.zyn.data.update.UpdateDownloader
import me.yoganata.zyn.data.update.UpdateInfo
import me.yoganata.zyn.data.update.UpdateInstaller
import me.yoganata.zyn.player.PlaybackService
import me.yoganata.zyn.player.QueueMutation
import me.yoganata.zyn.player.QueueNavigator
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.QueueRemoval
import me.yoganata.zyn.player.RepeatOption
import me.yoganata.zyn.util.Formatters
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.abs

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
    val sourceLabel: String? = null,
    val sleepMinutesLeft: Int? = null,
    val personalizationEnabled: Boolean = true,
    val discoveryLevel: DiscoveryLevel = DiscoveryLevel.BALANCED,
    val favoriteArtists: List<String> = emptyList(),
    val dynamicColorEnabled: Boolean = true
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
    private val innerTube = app.innerTube
    private val favoriteDao = app.database.favoriteDao()
    private val historyDao = app.database.historyDao()
    private val songStatsDao = app.database.songStatsDao()
    private val hiddenDao = app.database.hiddenRecommendationDao()
    private val playlistDao = app.database.playlistDao()
    private val offlineDao = app.database.offlineDao()
    private val offlineManager = app.offlineManager
    private val statsRecorder = app.statsRecorder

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

    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val exploreSongs: StateFlow<List<Song>> = _searchResults.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _canLoadMoreExplore = MutableStateFlow(false)
    val canLoadMoreExplore: StateFlow<Boolean> = _canLoadMoreExplore.asStateFlow()

    private var exploreContinuation: String? = null
    private var exploreSeedVideoId: String? = null
    private var isShowingHomeFeed = true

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

    private val _queueUndo = MutableStateFlow<QueueRemoval?>(null)
    val queueUndo: StateFlow<QueueRemoval?> = _queueUndo.asStateFlow()

    private val _personalRows = MutableStateFlow<List<PersonalRow>>(emptyList())
    val personalRows: StateFlow<List<PersonalRow>> = _personalRows.asStateFlow()

    private val _isLoadingPersonal = MutableStateFlow(false)
    val isLoadingPersonal: StateFlow<Boolean> = _isLoadingPersonal.asStateFlow()

    private val _showOnboarding = MutableStateFlow(false)
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private val _hiddenArtists = MutableStateFlow<List<String>>(emptyList())
    val hiddenArtists: StateFlow<List<String>> = _hiddenArtists.asStateFlow()

    private val _hiddenUndo = MutableStateFlow<HiddenUndo?>(null)
    val hiddenUndo: StateFlow<HiddenUndo?> = _hiddenUndo.asStateFlow()

    private var personalJob: Job? = null
    private var personalSignalPlays = 0
    private var lastPersonalAttemptMs = 0L
    private var playsSincePersonalRefresh = 0
    private var activePlay: ActivePlay? = null
    private val hiddenSongIds = HashSet<String>()

    /** Current playback session, used to compute completion/skip. */
    private data class ActivePlay(
        val song: Song,
        val source: String?,
        var reportedMs: Long = 0L
    )

    private val _imageCacheBytes = MutableStateFlow(0L)
    val imageCacheBytes: StateFlow<Long> = _imageCacheBytes.asStateFlow()
    val imageCacheMaxBytes: Long by lazy { app.imageCacheMaxBytes() }

    private val _statusMessage = MutableStateFlow<UiMessage?>(null)
    val statusMessage: StateFlow<UiMessage?> = _statusMessage.asStateFlow()

    private val updateChecker = UpdateChecker()
    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Hidden)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var availableUpdate: UpdateInfo? = null

    private val _playerState = MutableStateFlow(
        PlayerUiState(
            transitionMode = prefs.transitionMode,
            audioQuality = prefs.audioQuality,
            appLanguage = prefs.appLanguage,
            liteMode = prefs.liteMode,
            lowRamDevice = prefs.isLowRamDevice,
            animationsEnabled = prefs.animationsEnabled,
            karaokeEnabled = prefs.karaokeEnabled,
            coverQuality = prefs.coverQuality,
            personalizationEnabled = prefs.personalizationEnabled,
            discoveryLevel = prefs.discoveryLevel,
            favoriteArtists = prefs.favoriteArtists,
            dynamicColorEnabled = prefs.dynamicColorEnabled
        )
    )
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _lyricsState = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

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

    /** Offline download progress per `videoId` (0f–1f) for list indicators. */
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var playJob: Job? = null
    private var nextPrefetchJob: Job? = null
    private var crossfadePendingId: String? = null
    private var playGeneration = 0
    private var sleepJob: Job? = null
    private var downloadAllJob: Job? = null

    // Radio chain for the playback queue. Separate from the Explore tab chain so the
    // visible list and the queue can grow independently.
    private var radioContinuation: String? = null
    private var radioSeedVideoId: String? = null
    private var radioExhausted = false
    private var radioUnavailable = false
    private var isAppendingRadio = false
    private var queueGeneration = 0
    private var lastRadioAttemptMs = 0L

    // Position restored from the snapshot; used until the MediaController is ready.
    private var restoredPositionMs = 0L
    private var lastSavedVideoId: String? = null
    private var lastSavedIndex = -1
    private var lastSavedQueueSize = -1
    private var lastSavedPositionMs = -1L

    init {
        restoreQueueSnapshot()
        // Save the position periodically so playback can resume after a sudden process death.
        viewModelScope.launch {
            while (true) {
                delay(QUEUE_SAVE_INTERVAL_MS)
                if (_playerState.value.isPlaying) {
                    saveQueueSnapshot()
                    flushActivePlay()
                }
            }
        }
        // Delay the PlaybackService bind until the first frame is done: the service's
        // ExoPlayer + MediaSession creation blocks the main thread on slow devices.
        viewModelScope.launch {
            delay(350)
            connectMediaController()
        }
        loadHomeQuickPicks()
        // Personalization must not compete with the first frame for IO/CPU.
        viewModelScope.launch {
            delay(800)
            loadPersonalState()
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
                    exploreSeedVideoId = cached.songs.firstOrNull()?.videoId
                    _canLoadMoreExplore.value = isShowingHomeFeed && exploreSeedVideoId != null
                    if (_searchResults.value.isEmpty()) {
                        _searchResults.value = cached.songs
                    }
                    hasFreshCache = cached.isFresh(HOME_CACHE_TTL_MS) &&
                        cached.contentLocale == ContentLocale.cacheKey(prefs.appLanguage.code) &&
                        cached.songs.isNotEmpty() &&
                        cached.chips.isNotEmpty()
                }
                if (hasFreshCache) return@launch

                val feed = innerTube.fetchHome()
                if (feed.songs.isNotEmpty()) {
                    _homeSongs.value = feed.songs
                    exploreSeedVideoId = feed.songs.firstOrNull()?.videoId
                    exploreContinuation = null
                    _canLoadMoreExplore.value = isShowingHomeFeed && exploreSeedVideoId != null
                    if (_searchResults.value.isEmpty()) {
                        _searchResults.value = feed.songs
                    }
                }
                if (feed.chips.isNotEmpty()) {
                    _homeChips.value = HomeChipMapper.forDisplay(feed.chips)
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
        if (!hasNetwork()) {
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
        val cached = chipCache[chip.id]
        if (cached != null) {
            _chipSongs.value = cached
            saveHomeCache()
        } else {
            loadChipFeed(chip)
        }
    }

    private fun saveHomeCache() {
        val selected = _selectedChip.value
        val cached = me.yoganata.zyn.data.local.CachedHome(
            songs = _homeSongs.value.take(HOME_CACHE_SONG_LIMIT),
            chips = _homeChips.value,
            selectedChipId = selected?.id,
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
            val cached = withContext(Dispatchers.IO) { app.personalHomeCache.load() }
            if (cached != null && prefs.personalizationEnabled) {
                _personalRows.value = filterHiddenRows(
                    rows = cached.rows,
                    hiddenSongs = hiddenSongs,
                    hiddenArtistKeys = hiddenArtistKeys
                )
                personalSignalPlays = cached.signalPlays
            }
            if (!prefs.personalizationEnabled) return@launch
            // Give the first frame and Home feed room before the sheet appears.
            delay(1_500)
            if (!prefs.onboardingDone && prefs.personalizationEnabled) {
                _showOnboarding.value = true
            }
            loadPersonalHome()
        }
    }

    /** Removes hidden songs/artists from already stored rows. */
    private fun filterHiddenRows(
        rows: List<PersonalRow>,
        hiddenSongs: Set<String>,
        hiddenArtistKeys: Set<String>
    ): List<PersonalRow> = rows.mapNotNull { row ->
        if (row.artist?.trim()?.lowercase()?.let { it in hiddenArtistKeys } == true) {
            return@mapNotNull null
        }
        val songs = row.songs.filterNot { song ->
            song.videoId in hiddenSongs ||
                song.artist.trim().lowercase() in hiddenArtistKeys
        }
        if (songs.isEmpty()) null else row.copy(songs = songs)
    }

    /**
     * Recomputes personal rows from local stats and the YouTube radio graph.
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
                val currentPlays = withContext(Dispatchers.IO) { songStatsDao.totalPlays() }
                val lite = _playerState.value.liteMode
                val hidden = withContext(Dispatchers.IO) { hiddenDao.all() }
                val hiddenSongs = hidden
                    .filter { it.type == HiddenRecommendationType.SONG }
                    .mapTo(HashSet()) { it.itemKey }
                val hiddenArtistKeys = hidden
                    .filter { it.type == HiddenRecommendationType.ARTIST }
                    .mapTo(HashSet()) { it.itemKey.lowercase() }
                val cached = withContext(Dispatchers.IO) { app.personalHomeCache.load() }
                if (cached != null && cached.rows.isNotEmpty() && _personalRows.value.isEmpty()) {
                    _personalRows.value = filterHiddenRows(
                        rows = cached.rows,
                        hiddenSongs = hiddenSongs,
                        hiddenArtistKeys = hiddenArtistKeys
                    )
                    personalSignalPlays = cached.signalPlays
                }
                if (!force && cached != null && cached.isFresh(
                        maxAgeMs = if (lite) PERSONAL_CACHE_TTL_LITE_MS else PERSONAL_CACHE_TTL_MS,
                        currentPlays = currentPlays
                    )
                ) {
                    return@launch
                }
                if (!hasNetwork()) return@launch

                val recentStats = withContext(Dispatchers.IO) { songStatsDao.recent(STATS_FETCH_LIMIT) }
                val topStats = withContext(Dispatchers.IO) { songStatsDao.top(STATS_FETCH_LIMIT) }
                val stats = (recentStats + topStats)
                    .distinctBy { it.videoId }
                    .map { it.toPlayStat() }
                val favoriteSongs = withContext(Dispatchers.IO) {
                    favoriteDao.getAll().map { it.toSong() }
                }
                if (stats.isEmpty() && favoriteSongs.isEmpty() && prefs.favoriteArtists.isEmpty()) {
                    _personalRows.value = emptyList()
                    return@launch
                }

                val favoriteIds = favoriteSongs.mapTo(HashSet()) { it.videoId }
                val seedLimit = if (lite) 2 else 4
                val seeds = RecommendationEngine.pickSeeds(
                    stats = stats,
                    favorites = favoriteSongs,
                    onboardingArtists = prefs.favoriteArtists,
                    fallbackSongs = _homeSongs.value,
                    now = startedAt,
                    limit = seedLimit
                ).toMutableList()

                // Onboarding artists missing from the feed/stats are searched first so
                // recommendations can still start from zero.
                if (seeds.size < seedLimit) {
                    for (artist in prefs.favoriteArtists) {
                        if (seeds.size >= seedLimit || !hasNetwork()) break
                        if (seeds.any { it.song.artist.equals(artist, ignoreCase = true) }) continue
                        try {
                            val found = innerTube.searchSongs(artist)
                                .firstOrNull { it.artist.contains(artist, ignoreCase = true) }
                                ?: continue
                            if (seeds.none { it.song.videoId == found.videoId }) {
                                seeds += RecommendationSeed(found, 0.55)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Ignore an artist that fails the search; other seeds are still used.
                        }
                    }
                }
                if (seeds.isEmpty()) {
                    _personalRows.value = emptyList()
                    return@launch
                }

                val candidates = mutableListOf<RecommendationCandidate>()
                for (seed in seeds) {
                    if (!hasNetwork()) break
                    try {
                        val page = innerTube.fetchRadioSongs(seed.song.videoId)
                        page.songs.take(SEED_CANDIDATE_LIMIT).forEachIndexed { index, song ->
                            if (song.videoId != seed.song.videoId) {
                                candidates += RecommendationCandidate(
                                    song = song,
                                    seedHits = 1,
                                    seedWeight = seed.weight,
                                    positionScore = 1.0 - index.toDouble() / SEED_CANDIDATE_LIMIT
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // One failed seed does not cancel the other recommendations.
                    }
                }

                val merged = RecommendationEngine.mergeCandidates(candidates)
                val artistScores = RecommendationEngine.artistAffinity(stats, favoriteIds, startedAt)
                val lastPlayed = stats.associate { it.song.videoId to it.lastPlayedAt }
                val rows = buildPersonalRows(
                    stats = stats,
                    favoriteIds = favoriteIds,
                    hiddenSongs = hiddenSongs,
                    hiddenArtistKeys = hiddenArtistKeys,
                    merged = merged,
                    artistScores = artistScores,
                    lastPlayed = lastPlayed,
                    discovery = prefs.discoveryLevel,
                    now = startedAt,
                    lite = lite
                )
                _personalRows.value = rows
                personalSignalPlays = currentPlays
                val savedAt = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    app.personalHomeCache.save(
                        CachedPersonalHome(
                            rows = rows,
                            savedAt = savedAt,
                            signalPlays = currentPlays
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load personal recommendations", e)
            } finally {
                _isLoadingPersonal.value = false
            }
        }
    }

    private fun buildPersonalRows(
        stats: List<PlayStat>,
        favoriteIds: Set<String>,
        hiddenSongs: Set<String>,
        hiddenArtistKeys: Set<String>,
        merged: List<RecommendationCandidate>,
        artistScores: Map<String, Double>,
        lastPlayed: Map<String, Long>,
        discovery: DiscoveryLevel,
        now: Long,
        lite: Boolean
    ): List<PersonalRow> {
        val used = HashSet<String>()
        fun isHidden(song: Song): Boolean =
            song.videoId in hiddenSongs ||
                song.artist.trim().lowercase() in hiddenArtistKeys

        val rows = mutableListOf<PersonalRow>()
        val top = RecommendationEngine.topSongs(stats, favoriteIds, now, if (lite) 6 else 10)
            .filterNot(::isHidden)
            .filter { used.add(it.videoId) }
        if (top.size >= 3) {
            rows += PersonalRow(PersonalRowIds.TOP, songs = top)
        }

        val forgotten = RecommendationEngine.forgottenSongs(stats, favoriteIds, now, if (lite) 6 else 10)
            .filterNot(::isHidden)
            .filter { used.add(it.videoId) }
        if (forgotten.size >= 3) {
            rows += PersonalRow(PersonalRowIds.FORGOTTEN, songs = forgotten)
        }

        val forYou = RecommendationEngine.rankCandidates(
            candidates = merged,
            artistScores = artistScores,
            hiddenSongs = hiddenSongs,
            hiddenArtists = hiddenArtistKeys,
            lastPlayedBySong = lastPlayed,
            discovery = discovery,
            now = now,
            limit = if (lite) 20 else 25
        ).filter { used.add(it.videoId) }
        if (forYou.size >= 4) {
            rows.add(0, PersonalRow(PersonalRowIds.FOR_YOU, songs = forYou))
        }

        val topArtist = RecommendationEngine.topArtist(stats, favoriteIds, now)
        if (topArtist != null && topArtist.trim().lowercase() !in hiddenArtistKeys) {
            val artistSongs = merged
                .asSequence()
                .filter { it.song.artist.equals(topArtist, ignoreCase = true) }
                .sortedByDescending { it.positionScore + it.seedWeight }
                .map { it.song }
                .filter { used.add(it.videoId) }
                .take(if (lite) 5 else 8)
                .toList()
            if (artistSongs.size >= 3) {
                rows += PersonalRow(PersonalRowIds.ARTIST, artist = topArtist, songs = artistSongs)
            }
        }
        return rows
    }

    /** Refreshes recommendations after several new plays. */
    private fun maybeRefreshPersonalAfterPlay() {
        if (!prefs.personalizationEnabled) return
        playsSincePersonalRefresh += 1
        if (playsSincePersonalRefresh < PERSONAL_REFRESH_PLAYS) return
        playsSincePersonalRefresh = 0
        loadPersonalHome()
    }

    /** Opens the artist picker sheet (onboarding or from Settings). */
    fun openOnboarding() {
        _showOnboarding.value = true
    }

    /** Closes the sheet; the first onboarding is treated as skipped. */
    fun dismissOnboarding() {
        prefs.onboardingDone = true
        _showOnboarding.value = false
    }

    /** Saves selected artists and triggers new recommendations. */
    fun completeOnboarding(artists: List<String>) {
        val cleaned = artists
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_FAVORITE_ARTISTS)
        prefs.favoriteArtists = cleaned
        prefs.onboardingDone = true
        _playerState.update { it.copy(favoriteArtists = cleaned) }
        _showOnboarding.value = false
        viewModelScope.launch {
            // An artist picked as a favorite again must not stay blocked.
            cleaned.forEach { artist ->
                hiddenDao.remove(HiddenRecommendationType.ARTIST, artist)
            }
            _hiddenArtists.update { hidden ->
                hidden.filterNot { blocked ->
                    cleaned.any { it.equals(blocked, ignoreCase = true) }
                }
            }
            relatedCache.clear()
            loadPersonalHome(force = true)
        }
    }

    /** Enables/disables local personalization. */
    fun setPersonalizationEnabled(enabled: Boolean) {
        prefs.personalizationEnabled = enabled
        _playerState.update { it.copy(personalizationEnabled = enabled) }
        if (!enabled) {
            personalJob?.cancel()
            activePlay = null
            _personalRows.value = emptyList()
            _isLoadingPersonal.value = false
            playsSincePersonalRefresh = 0
        } else {
            loadPersonalHome(force = true)
        }
    }

    /** Changes the recommendation exploration level. */
    fun setDiscoveryLevel(level: DiscoveryLevel) {
        prefs.discoveryLevel = level
        _playerState.update { it.copy(discoveryLevel = level) }
        if (prefs.personalizationEnabled) loadPersonalHome(force = true)
    }

    /** Enables Android 12+ dynamic accent color (lavender fallback on older versions). */
    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.dynamicColorEnabled = enabled
        _playerState.update { it.copy(dynamicColorEnabled = enabled) }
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
            activePlay = null
            hiddenSongIds.clear()
            relatedCache.clear()
            withContext(Dispatchers.IO) { app.personalHomeCache.clear() }
            _personalRows.value = emptyList()
            _hiddenArtists.value = emptyList()
            personalSignalPlays = 0
            playsSincePersonalRefresh = 0
            _statusMessage.value = UiMessage(R.string.personal_cleared)
            loadPersonalHome(force = true)
        }
    }

    private fun connectMediaController() {
        if (controllerFuture != null) return
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (future.isDone && !future.isCancelled) {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    syncPlayerState(mc)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    /**
     * Waits for [MediaController] to become ready. Useful when the user taps a
     * song before the service finishes connecting on a slow device.
     */
    private suspend fun awaitController(): MediaController? {
        controller?.let { return it }
        connectMediaController()
        val future = controllerFuture ?: return null
        if (future.isDone) return runCatching { future.get() }.getOrNull()
        return suspendCancellableCoroutine { continuation ->
            future.addListener({
                if (continuation.isActive) {
                    continuation.resume(runCatching { future.get() }.getOrNull())
                }
            }, MoreExecutors.directExecutor())
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playerState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                // A start, seek, or resume may already own the prefetch job.
                if (nextPrefetchJob?.isActive != true) scheduleNextPrefetch()
            } else {
                flushActivePlay()
                saveQueueSnapshot(force = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // A manual start owns the state and history writes until it completes.
            if (playJob?.isActive == true) return
            val mc = controller ?: return
            handleMediaItemChanged(
                mc = mc,
                mediaId = mediaItem?.mediaId,
                completed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            )
        }

        override fun onEvents(player: Player, events: Player.Events) {
            // A session player swap during a crossfade may arrive as a timeline
            // change without an onMediaItemTransition callback. Nothing else
            // needs this path, and acting on a normal auto transition here would
            // race the callback and misreport the finished song as a skip.
            if (playJob?.isActive == true || crossfadePendingId == null) return
            val mc = controller ?: return
            val mediaId = mc.currentMediaItem?.mediaId ?: return
            if (mediaId != _playerState.value.currentSong?.videoId) {
                handleMediaItemChanged(mc = mc, mediaId = mediaId, completed = false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val duration = controller?.duration?.coerceAtLeast(0L) ?: 0L
            _playerState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    // Do not overwrite the restored duration while the controller has no media.
                    durationMs = if (duration > 0L) duration else it.durationMs
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                if (crossfadePendingId == null) {
                    handleTrackEnded()
                } else {
                    // If the incoming player never became ready, do not leave
                    // the queue stuck on the finished song.
                    val pending = crossfadePendingId
                    viewModelScope.launch {
                        delay(PlaybackService.DEFAULT_CROSSFADE_MS + 2_000L)
                        if (crossfadePendingId == pending &&
                            _playerState.value.currentSong?.videoId != pending
                        ) {
                            crossfadePendingId = null
                            handleTrackEnded()
                        }
                    }
                }
            }
        }
    }

    private fun syncPlayerState(mc: MediaController) {
        val duration = mc.duration.coerceAtLeast(0L)
        val mediaId = mc.currentMediaItem?.mediaId
        _playerState.update { state ->
            val playingIndex = if (mediaId != null) {
                state.queue.indexOfFirst { it.videoId == mediaId }
            } else {
                -1
            }
            if (playingIndex >= 0) {
                state.copy(
                    currentIndex = playingIndex,
                    currentSong = state.queue[playingIndex],
                    isPlaying = mc.isPlaying,
                    durationMs = if (duration > 0L) {
                        duration
                    } else {
                        state.queue[playingIndex].durationSec * 1000L
                    }
                )
            } else {
                state.copy(
                    isPlaying = mc.isPlaying,
                    durationMs = if (duration > 0L) duration else state.durationMs
                )
            }
        }
    }

    /** Current playback position; the UI reads it only while visible so it does not recompose every second. */
    fun currentPositionMs(): Long {
        val mc = controller ?: return restoredPositionMs
        val song = _playerState.value.currentSong
        if (song != null && mc.currentMediaItem?.mediaId != song.videoId) return restoredPositionMs
        return mc.currentPosition.coerceAtLeast(0L)
    }

    /** Searches songs through InnerTube, or returns Quick Picks when [query] is empty. */
    fun search(query: String) {
        if (query.isBlank()) {
            isShowingHomeFeed = true
            _searchResults.value = _homeSongs.value
            _canLoadMoreExplore.value = exploreSeedVideoId != null
            return
        }
        if (!hasNetwork()) {
            _statusMessage.value = UiMessage(R.string.error_offline)
            return
        }
        isShowingHomeFeed = false
        _canLoadMoreExplore.value = false
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _searchResults.value = innerTube.searchSongs(query)
            } catch (e: Exception) {
                Log.w("Zyn", "Search failed", e)
                _statusMessage.value = UiMessage(R.string.error_search)
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Plays [song] from a list. If the queue is not empty, the new song is added
     * to the end of the queue (it does not reset the queue); an existing song is
     * skipped to. The "Play" button uses [playAll] to replace the queue.
     */
    fun playSongFromList(
        song: Song,
        list: List<Song>,
        sourceLabel: String? = null
    ) {
        val state = _playerState.value
        val currentQueue = state.queue
        val currentOrigins = QueueOps.normalizeOrigins(currentQueue.size, state.queueOrigins)
        val targetQueue: List<Song>
        val targetOrigins: List<QueueOrigin>
        val targetIndex: Int
        if (currentQueue.isEmpty()) {
            resetRadioChain()
            val index = list.indexOfFirst { it.videoId == song.videoId }
            targetQueue = if (index >= 0) list else listOf(song)
            targetOrigins = List(targetQueue.size) { QueueOrigin.USER }
            targetIndex = index.coerceAtLeast(0)
        } else {
            val existingIndex = currentQueue.indexOfFirst { it.videoId == song.videoId }
            if (existingIndex >= 0) {
                targetQueue = currentQueue
                targetOrigins = currentOrigins
                targetIndex = existingIndex
            } else {
                targetQueue = currentQueue + song
                targetOrigins = currentOrigins + QueueOrigin.USER
                targetIndex = targetQueue.lastIndex
            }
        }
        _playerState.update {
            it.copy(
                queue = targetQueue,
                queueOrigins = targetOrigins,
                currentIndex = targetIndex,
                currentSong = song,
                isBuffering = true,
                durationMs = song.durationSec * 1000L,
                sourceLabel = sourceLabel
            )
        }
        _lyricsState.value = LyricsState.Idle
        startPlayback(song)
    }

    /** Plays the entire [list] as a new queue (the Play button on a playlist). */
    fun playAll(list: List<Song>, sourceLabel: String? = null) {
        val first = list.firstOrNull() ?: return
        resetRadioChain()
        _playerState.update {
            it.copy(
                queue = list,
                queueOrigins = List(list.size) { QueueOrigin.USER },
                currentIndex = 0,
                currentSong = first,
                isBuffering = true,
                durationMs = first.durationSec * 1000L,
                sourceLabel = sourceLabel
            )
        }
        _lyricsState.value = LyricsState.Idle
        startPlayback(first)
    }

    /** Inserts [song] right after the current song. */
    fun playNextInQueue(song: Song) {
        val state = _playerState.value
        if (state.currentSong == null || state.queue.isEmpty()) {
            playAll(listOf(song))
            return
        }
        val mutation = QueueOps.playNext(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            song = song
        )
        applyQueueMutation(mutation)
        _statusMessage.value = UiMessage(R.string.queue_play_next_added)
    }

    /** Adds [song] to the user queue block, before radio songs. */
    fun addToQueue(song: Song) {
        val state = _playerState.value
        if (state.currentSong == null || state.queue.isEmpty()) {
            playAll(listOf(song))
            return
        }
        val mutation = QueueOps.addToQueue(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            song = song
        )
        applyQueueMutation(mutation)
        _statusMessage.value = UiMessage(R.string.queue_added)
    }

    /** Removes queue entries (except the active song) and prepares undo. */
    fun removeQueueItems(indices: Collection<Int>) {
        val state = _playerState.value
        val result = QueueOps.remove(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            indices = indices
        ) ?: return
        applyQueueMutation(result.first)
        _queueUndo.value = result.second
    }

    /** Restores the queue to the state before the last removal. */
    fun undoQueueRemoval() {
        val removal = _queueUndo.value ?: return
        val current = _playerState.value.currentSong
        val removedCurrent = removal.queue.getOrNull(removal.currentIndex)
        if (current != null && removedCurrent != null && current.videoId != removedCurrent.videoId) {
            // The song changed after the removal; do not jump back.
            _queueUndo.value = null
            return
        }
        val mutation = QueueOps.restore(removal)
        _playerState.update {
            it.copy(
                queue = mutation.queue,
                queueOrigins = mutation.origins,
                currentIndex = mutation.currentIndex,
                currentSong = mutation.queue.getOrNull(mutation.currentIndex) ?: it.currentSong
            )
        }
        _queueUndo.value = null
        saveQueueSnapshot(force = true)
        invalidateQueuedNext()
        scheduleNextPrefetch()
    }

    fun clearQueueUndo() {
        _queueUndo.value = null
    }

    /** Moves a queue entry, used by the up/down buttons in the queue panel. */
    fun moveQueueItem(from: Int, to: Int) {
        val state = _playerState.value
        val mutation = QueueOps.move(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            from = from,
            to = to
        ) ?: return
        applyQueueMutation(mutation)
    }

    private fun applyQueueMutation(mutation: QueueMutation) {
        invalidateQueuedNext()
        _playerState.update {
            it.copy(
                queue = mutation.queue,
                queueOrigins = mutation.origins,
                currentIndex = mutation.currentIndex
            )
        }
        saveQueueSnapshot(force = true)
        scheduleNextPrefetch()
    }

    /**
     * Loads the next Explore page. The first page uses radio seeded by the first
     * Quick Picks song; later pages use the continuation token.
     */
    fun loadMoreExplore() {
        if (!isShowingHomeFeed || _isLoadingMore.value) return
        // When offline, tell the user instead of firing a request that is guaranteed to fail.
        if (!hasNetwork()) {
            _statusMessage.value = UiMessage(R.string.error_offline)
            return
        }
        val seed = exploreSeedVideoId ?: return
        _isLoadingMore.value = true
        viewModelScope.launch {
            try {
                val page = exploreContinuation?.let { innerTube.fetchRadioContinuation(it) }
                    ?: innerTube.fetchRadioSongs(seed)
                exploreContinuation = page.continuation
                val knownIds = _homeSongs.value.mapTo(HashSet()) { it.videoId }
                val fresh = page.songs.filter { it.videoId !in knownIds }
                if (fresh.isEmpty()) {
                    _canLoadMoreExplore.value = false
                } else {
                    _homeSongs.value = _homeSongs.value + fresh
                    if (isShowingHomeFeed) {
                        _searchResults.value = _searchResults.value + fresh
                    }
                }
                if (page.continuation == null) {
                    _canLoadMoreExplore.value = false
                }
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load more songs", e)
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    /** True when the device has an active internet connection. */
    private fun hasNetwork(): Boolean {
        val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Restores the last queue without playing audio immediately. The stream is
     * resolved when the user taps play, keeping startup light.
     */
    private fun restoreQueueSnapshot() {
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) { app.queueStore.load() } ?: return@launch
            if (_playerState.value.currentSong != null || _playerState.value.queue.isNotEmpty()) {
                return@launch
            }
            val song = snapshot.songs.getOrNull(snapshot.currentIndex) ?: return@launch
            restoredPositionMs = snapshot.positionMs
            _playerState.update {
                it.copy(
                    queue = snapshot.songs,
                    queueOrigins = QueueOps.normalizeOrigins(snapshot.songs.size, snapshot.origins),
                    currentIndex = snapshot.currentIndex,
                    currentSong = song,
                    isPlaying = controller?.isPlaying == true,
                    isBuffering = false,
                    durationMs = song.durationSec * 1000L,
                    repeatOption = snapshot.repeatOption,
                    shuffleEnabled = snapshot.shuffleEnabled,
                    sourceLabel = snapshot.sourceLabel
                )
            }
            // If the service is still playing another song after the activity reopens, follow it.
            val playingId = controller?.currentMediaItem?.mediaId
            if (playingId != null) {
                val playingIndex = snapshot.songs.indexOfFirst { it.videoId == playingId }
                if (playingIndex >= 0) {
                    _playerState.update {
                        it.copy(currentIndex = playingIndex, currentSong = snapshot.songs[playingIndex])
                    }
                    restoredPositionMs = 0L
                }
            }
        }
    }

    /** Saves the queue snapshot when it changed enough, or when [force] is set. */
    private fun saveQueueSnapshot(force: Boolean = false) {
        val state = _playerState.value
        val song = state.currentSong ?: return
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) return
        val position = currentPositionMs()
        val unchanged = song.videoId == lastSavedVideoId &&
            state.currentIndex == lastSavedIndex &&
            state.queue.size == lastSavedQueueSize &&
            abs(position - lastSavedPositionMs) < POSITION_SAVE_STEP_MS
        if (!force && unchanged) return
        val snapshot = buildQueueSnapshot(state, position)
        lastSavedVideoId = song.videoId
        lastSavedIndex = state.currentIndex
        lastSavedQueueSize = state.queue.size
        lastSavedPositionMs = position
        app.appScope.launch { app.queueStore.save(snapshot) }
    }

    /** Bounds the snapshot so the file stays small even when the radio queue grows long. */
    private fun buildQueueSnapshot(state: PlayerUiState, positionMs: Long): QueueSnapshot {
        val queue = state.queue
        val start = if (queue.size > QUEUE_SNAPSHOT_MAX_SONGS) {
            (state.currentIndex - QUEUE_SNAPSHOT_CONTEXT_BEFORE)
                .coerceIn(0, queue.size - QUEUE_SNAPSHOT_MAX_SONGS)
        } else {
            0
        }
        val end = minOf(start + QUEUE_SNAPSHOT_MAX_SONGS, queue.size)
        val songs = queue.subList(start, end).toList()
        val origins = QueueOps.normalizeOrigins(queue.size, state.queueOrigins)
            .subList(start, end)
            .toList()
        return QueueSnapshot(
            songs = songs,
            origins = origins,
            currentIndex = (state.currentIndex - start).coerceIn(0, songs.lastIndex),
            positionMs = positionMs,
            repeatOption = state.repeatOption,
            shuffleEnabled = state.shuffleEnabled,
            sourceLabel = state.sourceLabel,
            savedAt = System.currentTimeMillis()
        )
    }

    /** Clears the radio chain when the queue is fully replaced. */
    private fun resetRadioChain() {
        queueGeneration += 1
        radioContinuation = null
        radioSeedVideoId = null
        radioExhausted = false
        radioUnavailable = false
        isAppendingRadio = false
    }

    /**
     * Appends YouTube Music radio songs so playback does not stop or jump back to
     * the first song at the end of the initial list. The first page uses the
     * current song as the seed; later pages use the continuation token.
     */
    private fun growRadioQueueIfNeeded() {
        val state = _playerState.value
        val song = state.currentSong ?: return
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) return
        if (isAppendingRadio || radioExhausted) return
        if (!hasNetwork()) return
        if (radioUnavailable) {
            val now = System.currentTimeMillis()
            if (now - lastRadioAttemptMs < RADIO_RETRY_DELAY_MS) return
            radioUnavailable = false
        }

        val remaining = state.queue.lastIndex - state.currentIndex
        val needsSeed = radioSeedVideoId == null
        val shouldStart = needsSeed && state.queue.size <= RADIO_INITIAL_QUEUE_MAX
        if (remaining > RADIO_PREFETCH_AHEAD && !shouldStart) return

        val continuation = radioContinuation
        val seed = radioSeedVideoId ?: song.videoId
        val generation = queueGeneration
        lastRadioAttemptMs = System.currentTimeMillis()
        isAppendingRadio = true
        viewModelScope.launch {
            try {
                val page = if (continuation != null) {
                    innerTube.fetchRadioContinuation(continuation)
                } else {
                    innerTube.fetchRadioSongs(seed)
                }
                if (generation != queueGeneration) return@launch
                radioSeedVideoId = seed
                radioContinuation = page.continuation
                if (page.continuation == null) radioExhausted = true
                val knownIds = _playerState.value.queue.mapTo(HashSet()) { it.videoId }
                val fresh = page.songs.filter { it.videoId !in knownIds }
                if (fresh.isNotEmpty()) {
                    _playerState.update {
                        val origins = QueueOps.normalizeOrigins(it.queue.size, it.queueOrigins)
                        it.copy(
                            queue = it.queue + fresh,
                            queueOrigins = origins + List(fresh.size) { QueueOrigin.RADIO }
                        )
                    }
                    saveQueueSnapshot(force = true)
                    scheduleNextPrefetch()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to append radio queue", e)
                if (generation == queueGeneration) radioUnavailable = true
            } finally {
                if (generation == queueGeneration) isAppendingRadio = false
            }
        }
    }

    /** Resolves a song's local or remote URI and builds the player item. */
    private suspend fun resolveMediaItem(song: Song): MediaItem {
        val localPath = offlineDao.getLocalPath(song.videoId)
        val targetBitrate = _playerState.value.audioQuality.targetBps
        val uri = if (localPath != null && File(localPath).exists()) {
            Uri.fromFile(File(localPath))
        } else {
            Uri.parse(innerTube.resolveAudioStreamUrl(song.videoId, targetBitrate))
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setArtworkUri(
                if (song.thumbnailUrl.isNotBlank()) {
                    Uri.parse(Formatters.thumbnailUrlFor(song.thumbnailUrl, 512))
                } else {
                    null
                }
            )
            .build()
        return MediaItem.Builder()
            .setMediaId(song.videoId)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    /**
     * Starts a job that queues the next queue entry in ExoPlayer once the
     * current song is close to its end. ExoPlayer then advances without a
     * silence gap, while manual skips still replace the timeline instantly.
     */
    private fun scheduleNextPrefetch() {
        // A crossfade that is already starting owns the next transition.
        if (crossfadePendingId != null) return
        nextPrefetchJob?.cancel()
        val state = _playerState.value
        if (state.repeatOption == RepeatOption.ONE) return
        if (state.transitionMode != TransitionMode.GAPLESS &&
            state.transitionMode != TransitionMode.CROSSFADE
        ) {
            return
        }
        val current = state.currentSong ?: return
        if (state.queue.size <= 1) return
        nextPrefetchJob = viewModelScope.launch {
            val mc = awaitController() ?: return@launch
            val crossfade = state.transitionMode == TransitionMode.CROSSFADE
            val leadMs = if (crossfade) {
                CROSSFADE_PREPARE_BEFORE_END_MS
            } else {
                NEXT_PREFETCH_BEFORE_END_MS
            }
            while (isActive) {
                if (mc.currentMediaItem?.mediaId != current.videoId) return@launch
                val duration = mc.duration.takeIf { it > 0L }
                    ?: (current.durationSec * 1000L).takeIf { it > 0L }
                    ?: 0L
                val remaining = duration - mc.currentPosition
                if (duration > 0L && remaining <= leadMs) {
                    break
                }
                val waitMs = if (duration > 0L) {
                    remaining - leadMs
                } else {
                    5_000L
                }
                delay(waitMs.coerceIn(500L, 15_000L))
            }
            if (crossfade) {
                prepareCrossfade(mc, current)
            } else {
                enqueueNext(mc, current)
            }
        }
    }

    /** Adds the computed next song after the current one, trimming older items. */
    private suspend fun enqueueNext(mc: MediaController, current: Song) {
        val state = _playerState.value
        if (state.currentSong?.videoId != current.videoId) return
        if (state.transitionMode != TransitionMode.GAPLESS) return
        if (state.repeatOption == RepeatOption.ONE) return
        val nextIndex = QueueNavigator.nextIndex(
            queue = state.queue,
            currentIndex = state.currentIndex,
            shuffleEnabled = state.shuffleEnabled,
            repeatOption = state.repeatOption,
            fromAutoEnd = true
        ) ?: return
        if (nextIndex == state.currentIndex) return
        val next = state.queue.getOrNull(nextIndex) ?: return
        if (mc.currentMediaItem?.mediaId != current.videoId) return
        val currentIndex = mc.currentMediaItemIndex
        if (currentIndex < 0) return
        if (mc.mediaItemCount > currentIndex + 1) return
        try {
            val item = resolveMediaItem(next)
            if (mc.currentMediaItem?.mediaId != current.videoId) return
            if (_playerState.value.transitionMode != TransitionMode.GAPLESS) return
            if (_playerState.value.repeatOption == RepeatOption.ONE) return
            if (mc.mediaItemCount > currentIndex + 1) return
            if (currentIndex > 0) {
                runCatching { mc.removeMediaItems(0, currentIndex) }
            }
            mc.addMediaItem(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Zyn", "Failed to prefetch the next track", e)
        }
    }

    /**
     * Resolves the next queue entry, hands it to the second player, and starts
     * the overlap a few seconds before the current song ends. If the user
     * changes the queue or the track before then, the prepared item is dropped.
     */
    private suspend fun prepareCrossfade(mc: MediaController, current: Song) {
        val next = nextSongForAutoEnd() ?: return
        if (mc.currentMediaItem?.mediaId != current.videoId) return
        if (_playerState.value.transitionMode != TransitionMode.CROSSFADE) return
        if (_playerState.value.repeatOption == RepeatOption.ONE) return
        val item = try {
            resolveMediaItem(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Zyn", "Failed to prepare the crossfade track", e)
            return
        }
        if (!sendCrossfadeCommand(PlaybackService.ACTION_PREPARE_CROSSFADE, item)) return

        while (currentCoroutineContext().isActive) {
            val playingId = mc.currentMediaItem?.mediaId
            if (playingId != null && playingId != current.videoId) {
                sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
                return
            }
            if (_playerState.value.transitionMode != TransitionMode.CROSSFADE) {
                sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
                return
            }
            val duration = mc.duration.takeIf { it > 0L }
                ?: (current.durationSec * 1000L).takeIf { it > 0L }
                ?: 0L
            val remaining = duration - mc.currentPosition
            if (duration > 0L && remaining <= CROSSFADE_START_BEFORE_END_MS) break
            delay(250L)
        }
        val playingId = mc.currentMediaItem?.mediaId
        if (playingId != null && playingId != current.videoId) {
            sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
            return
        }
        crossfadePendingId = next.videoId
        sendCrossfadeCommand(
            PlaybackService.ACTION_START_CROSSFADE,
            durationMs = PlaybackService.DEFAULT_CROSSFADE_MS
        )
    }

    private fun nextSongForAutoEnd(): Song? {
        val state = _playerState.value
        val nextIndex = QueueNavigator.nextIndex(
            queue = state.queue,
            currentIndex = state.currentIndex,
            shuffleEnabled = state.shuffleEnabled,
            repeatOption = state.repeatOption,
            fromAutoEnd = true
        ) ?: return null
        if (nextIndex == state.currentIndex) return null
        return state.queue.getOrNull(nextIndex)
    }

    @OptIn(UnstableApi::class)
    private fun sendCrossfadeCommand(
        action: String,
        item: MediaItem? = null,
        durationMs: Long = 0L
    ): Boolean {
        val mc = controller ?: return false
        val args = Bundle()
        if (item != null) {
            // The session runs in the same app process, so the playable URI may
            // travel with the item; the default bundle omits it.
            args.putBundle(
                PlaybackService.EXTRA_MEDIA_ITEM,
                item.toBundleIncludeLocalConfiguration()
            )
        }
        if (durationMs > 0L) {
            args.putLong(PlaybackService.EXTRA_DURATION_MS, durationMs)
        }
        val future = try {
            mc.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        } catch (_: Exception) {
            return false
        }
        future.addListener({
            if (future.isDone && !future.isCancelled) {
                runCatching { future.get() }.onFailure {
                    Log.w("Zyn", "Crossfade command failed: $action", it)
                }
            }
        }, MoreExecutors.directExecutor())
        return true
    }

    /** Removes a queued next item and cancels its prefetch. */
    private fun invalidateQueuedNext() {
        nextPrefetchJob?.cancel()
        crossfadePendingId = null
        sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
        val mc = controller ?: return
        val currentIndex = mc.currentMediaItemIndex
        if (currentIndex < 0) return
        if (mc.mediaItemCount > currentIndex + 1) {
            runCatching { mc.removeMediaItems(currentIndex + 1, mc.mediaItemCount) }
        }
    }

    /**
     * Keeps the queue, history, stats, and lyrics in sync when ExoPlayer
     * advances to a preloaded item by itself.
     */
    private fun handleMediaItemChanged(
        mc: MediaController,
        mediaId: String?,
        completed: Boolean
    ) {
        if (mediaId.isNullOrBlank()) return
        val state = _playerState.value
        if (state.currentSong?.videoId == mediaId) return
        val index = state.queue.indexOfFirst { it.videoId == mediaId }
        if (index < 0) return
        val crossfadeHandoff = mediaId == crossfadePendingId
        if (crossfadeHandoff) crossfadePendingId = null
        val reachedEnd = completed || crossfadeHandoff
        finalizeActivePlay(completed = reachedEnd, skipped = !reachedEnd)
        nextPrefetchJob?.cancel()
        val song = state.queue[index]
        _playerState.update {
            it.copy(
                currentIndex = index,
                currentSong = song,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                durationMs = mc.duration.takeIf { duration -> duration > 0L }
                    ?: (song.durationSec * 1000L)
            )
        }
        _lyricsState.value = LyricsState.Idle
        viewModelScope.launch {
            historyDao.insert(
                HistoryEntity(
                    videoId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    thumbnailUrl = song.thumbnailUrl,
                    durationSec = song.durationSec
                )
            )
            historyDao.trimOld()
        }
        beginPlaySession(
            song = song,
            startPositionMs = if (crossfadeHandoff) mc.currentPosition.coerceAtLeast(0L) else 0L
        )
        growRadioQueueIfNeeded()
        saveQueueSnapshot(force = true)
        scheduleNextPrefetch()
    }

    private fun startPlayback(song: Song, startPositionMs: Long = 0L) {
        // The previous session counts as a skip if it did not reach the completion threshold.
        finalizeActivePlay(skipped = true)
        invalidateQueuedNext()
        playGeneration += 1
        val generation = playGeneration
        playJob?.cancel()
        relatedJob?.cancel()
        _isLoadingRelated.value = false
        _relatedSongs.value = emptyList()
        restoredPositionMs = startPositionMs.coerceAtLeast(0L)
        playJob = viewModelScope.launch {
            try {
                val mc = awaitController()
                if (mc == null) {
                    _playerState.update { it.copy(isBuffering = false) }
                    _statusMessage.value = UiMessage(R.string.error_controller)
                    return@launch
                }
                applyTransitionAudioMode(mc)
                val useFade = _playerState.value.transitionMode == TransitionMode.FADE
                if (useFade && mc.isPlaying) {
                    fadeVolume(mc, from = 1f, to = 0f, durationMs = 450L)
                }

                val mediaItem = resolveMediaItem(song)

                if (useFade) mc.volume = 0f
                // Use the MediaItem's built-in startPosition so the restored position still
                // applies even when the controller timeline is not ready for a seek.
                mc.setMediaItem(mediaItem, restoredPositionMs)
                mc.prepare()
                mc.play()

                if (useFade) {
                    fadeVolume(mc, from = 0f, to = 1f, durationMs = 1_050L)
                } else {
                    mc.volume = 1f
                }

                historyDao.insert(
                    HistoryEntity(
                        videoId = song.videoId,
                        title = song.title,
                        artist = song.artist,
                        thumbnailUrl = song.thumbnailUrl,
                        durationSec = song.durationSec
                    )
                )
                historyDao.trimOld()
                restoredPositionMs = 0L
                if (generation != playGeneration) return@launch
                beginPlaySession(song)
                growRadioQueueIfNeeded()
                saveQueueSnapshot(force = true)
                scheduleNextPrefetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controller?.volume = 1f
                _playerState.update { it.copy(isBuffering = false) }
                Log.w("Zyn", "Playback failed", e)
                _statusMessage.value = UiMessage(R.string.error_playback)
            }
        }
    }

    /** Starts a stats session for a song that actually started playing. */
    private fun beginPlaySession(song: Song, startPositionMs: Long = 0L) {
        if (!prefs.personalizationEnabled) return
        val source = _playerState.value.sourceLabel
        activePlay = ActivePlay(song = song, source = source, reportedMs = startPositionMs)
        statsRecorder.start(song, source)
        // A crossfade handoff already played the first seconds of the song.
        statsRecorder.progress(song.videoId, startPositionMs)
        maybeRefreshPersonalAfterPlay()
    }

    /** Saves listening time since the last flush without closing the session. */
    private fun flushActivePlay() {
        val active = activePlay ?: return
        val position = currentPositionMs().coerceAtLeast(0L)
        val delta = (position - active.reportedMs).coerceAtLeast(0L)
        if (delta <= 0L) return
        active.reportedMs = position
        statsRecorder.progress(active.song.videoId, delta)
    }

    /**
     * Closes the active session. [completed] is used when the song truly ended;
     * [skipped] is used when the user changed songs before the completion threshold.
     */
    private fun finalizeActivePlay(completed: Boolean = false, skipped: Boolean = false) {
        val active = activePlay ?: return
        val playerPosition = currentPositionMs().coerceAtLeast(0L)
        // Duration belongs to the song being closed; the player state may already hold
        // the next song during a fast transition.
        val duration = if (active.song.durationSec > 0L) {
            active.song.durationSec * 1000L
        } else {
            _playerState.value.durationMs
        }
        // On an automatic transition the player already points at the next item, so
        // use the finished song's duration to account for the last listening chunk.
        val position = if (completed && active.song.durationSec > 0L) duration else playerPosition
        val delta = (position - active.reportedMs).coerceAtLeast(0L)
        val reachedEnd = completed || (duration > 0L && position >= (duration * 0.85).toLong())
        val skipCutoff = maxOf(SKIP_MIN_MS, (duration * SKIP_RATIO).toLong())
        val isSkip = skipped && !reachedEnd && position < skipCutoff
        activePlay = null
        if (delta > 0L) statsRecorder.progress(active.song.videoId, delta)
        statsRecorder.result(active.song.videoId, completed = reachedEnd, skipped = isSkip)
    }

    private suspend fun fadeVolume(mc: MediaController, from: Float, to: Float, durationMs: Long) {
        val steps = 8
        val stepDelay = durationMs / steps
        for (i in 1..steps) {
            mc.volume = from + (to - from) * (i / steps.toFloat())
            delay(stepDelay)
        }
        mc.volume = to
    }

    private fun handleTrackEnded() {
        finalizeActivePlay(completed = true)
        if (_playerState.value.repeatOption == RepeatOption.ONE) {
            val song = _playerState.value.currentSong ?: return
            controller?.seekTo(0L)
            controller?.play()
            beginPlaySession(song)
        } else {
            playNext(fromAutoEnd = true)
        }
    }

    /** Pauses or resumes audio playback. */
    fun togglePlayPause() {
        val mc = controller
        val song = _playerState.value.currentSong
        if (mc == null || song == null) return
        val mediaId = mc.currentMediaItem?.mediaId
        if (mediaId == null || mediaId != song.videoId) {
            // The restored queue is not prepared in ExoPlayer; start from the saved position.
            startPlayback(song, restoredPositionMs)
            return
        }
        if (mc.isPlaying) {
            nextPrefetchJob?.cancel()
            crossfadePendingId = null
            sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
            mc.pause()
        } else {
            mc.play()
        }
    }

    /** Seeks to a specific position (in milliseconds). */
    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        val mc = controller
        val song = _playerState.value.currentSong
        if (mc == null || song == null) return
        if (mc.currentMediaItem?.mediaId != song.videoId) {
            // There is no media in ExoPlayer yet; save the position for the play button.
            restoredPositionMs = clamped
            return
        }
        flushActivePlay()
        crossfadePendingId = null
        sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
        mc.seekTo(clamped)
        activePlay?.reportedMs = clamped
        scheduleNextPrefetch()
    }

    /** Plays the next song according to shuffle and repeat mode. */
    fun playNext(fromAutoEnd: Boolean = false) {
        val state = _playerState.value
        val nextIndex = QueueNavigator.nextIndex(
            queue = state.queue,
            currentIndex = state.currentIndex,
            shuffleEnabled = state.shuffleEnabled,
            repeatOption = state.repeatOption,
            fromAutoEnd = fromAutoEnd
        ) ?: return
        jumpToQueueIndex(nextIndex)
    }

    /** Restarts the song if it has played >3 seconds, otherwise goes to the previous song. */
    fun playPrevious() {
        val mc = controller
        if (mc != null && mc.currentPosition > 3_000L) {
            flushActivePlay()
            mc.seekTo(0L)
            activePlay?.reportedMs = 0L
            return
        }
        val state = _playerState.value
        val prevIndex = QueueNavigator.previousIndex(state.queue, state.currentIndex) ?: return
        jumpToQueueIndex(prevIndex)
    }

    /** Jumps directly to the song at [index] in the active queue. */
    fun jumpToQueueIndex(index: Int) {
        val queue = _playerState.value.queue
        if (index !in queue.indices) return
        val song = queue[index]
        _playerState.update {
            it.copy(currentIndex = index, currentSong = song, isBuffering = true)
        }
        _lyricsState.value = LyricsState.Idle
        startPlayback(song)
    }

    /** Enables or disables shuffle mode. */
    fun toggleShuffle() {
        invalidateQueuedNext()
        _playerState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
        scheduleNextPrefetch()
    }

    /** Cycles the repeat mode: `OFF -> ALL -> ONE`. */
    fun cycleRepeatMode() {
        invalidateQueuedNext()
        _playerState.update {
            val next = when (it.repeatOption) {
                RepeatOption.OFF -> RepeatOption.ALL
                RepeatOption.ALL -> RepeatOption.ONE
                RepeatOption.ONE -> RepeatOption.OFF
            }
            it.copy(repeatOption = next)
        }
        scheduleNextPrefetch()
    }

    /** Changes the track transition mode and saves it to preferences. */
    fun setTransitionMode(mode: TransitionMode) {
        invalidateQueuedNext()
        prefs.transitionMode = mode
        _playerState.update { it.copy(transitionMode = mode) }
        controller?.let(::applyTransitionAudioMode)
        scheduleNextPrefetch()
    }

    /**
     * Crossfade needs PCM on both players: some devices cannot open a second
     * offloaded AudioTrack. The default one-player modes keep offload enabled.
     */
    @OptIn(UnstableApi::class)
    private fun applyTransitionAudioMode(mc: MediaController) {
        val offload = _playerState.value.transitionMode != TransitionMode.CROSSFADE
        mc.trackSelectionParameters = TrackSelectionParameters.Builder()
            .setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(
                        if (offload) {
                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                        } else {
                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                        }
                    )
                    .build()
            )
            .build()
    }

    /** Changes the audio quality target and saves it to preferences. */
    fun setAudioQuality(quality: AudioQuality) {
        prefs.audioQuality = quality
        _playerState.update { it.copy(audioQuality = quality) }
    }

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
        _searchResults.value = emptyList()
        _personalRows.value = emptyList()
        exploreSeedVideoId = null
        exploreContinuation = null
        _canLoadMoreExplore.value = false
        _playerState.update { it.copy(appLanguage = language) }
        loadHomeQuickPicks()
        loadPersonalHome(force = true)
    }

    /** Sets the sleep timer in minutes, or `null` to turn it off. */
    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        _playerState.update { it.copy(sleepMinutesLeft = minutes) }
        if (minutes == null || minutes <= 0) return
        sleepJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining -= 1
                _playerState.update { it.copy(sleepMinutesLeft = if (remaining > 0) remaining else null) }
            }
            controller?.pause()
            _statusMessage.value = UiMessage(R.string.sleep_timer_done)
        }
    }

    /** Fetches plain and synchronized lyrics from LRCLIB for the current song. */
    fun loadLyricsForCurrent() {
        val song = _playerState.value.currentSong ?: return
        if (_lyricsState.value !is LyricsState.Idle) return
        viewModelScope.launch {
            _lyricsState.value = LyricsState.Loading
            try {
                val lyrics = innerTube.fetchLyrics(song.title, song.artist)
                // Ignore the result if the user has changed songs.
                if (_playerState.value.currentSong?.videoId == song.videoId) {
                    _lyricsState.value = if (lyrics != null) {
                        LyricsState.Loaded(lyrics.plain, lyrics.lines)
                    } else {
                        LyricsState.NotFound
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_playerState.value.currentSong?.videoId == song.videoId) {
                    _lyricsState.value = LyricsState.Error
                }
            }
        }
    }

    /**
     * Loads "Related" recommendations for the active song. Results are capped at
     * 25 songs, seed songs and duplicates are removed, then cached per videoId.
     */
    fun loadRelated() {
        val song = _playerState.value.currentSong ?: return
        val cached = relatedCache[song.videoId]
        if (cached != null) {
            _relatedSongs.value = filterHiddenSongs(cached)
            return
        }
        if (!hasNetwork()) {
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
                if (_playerState.value.currentSong?.videoId == song.videoId) {
                    _relatedSongs.value = songs
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load related songs", e)
                if (_playerState.value.currentSong?.videoId == song.videoId) {
                    _statusMessage.value = UiMessage(R.string.error_search)
                }
            } finally {
                if (_playerState.value.currentSong?.videoId == song.videoId) {
                    _isLoadingRelated.value = false
                }
            }
        }
    }

    /** Filters hidden songs/artists from the related list. */
    private fun filterHiddenSongs(songs: List<Song>): List<Song> {
        if (hiddenSongIds.isEmpty() && _hiddenArtists.value.isEmpty()) return songs
        val artists = _hiddenArtists.value.mapTo(HashSet()) { it.trim().lowercase() }
        return songs.filterNot { song ->
            song.videoId in hiddenSongIds ||
                song.artist.trim().lowercase() in artists
        }
    }

    /** Saves lite mode and applies it to the UI. */
    fun setLiteMode(enabled: Boolean) {
        prefs.liteMode = enabled
        _playerState.update { it.copy(liteMode = enabled) }
    }

    /** Saves the UI animation preference. */
    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.animationsEnabled = enabled
        _playerState.update { it.copy(animationsEnabled = enabled) }
    }

    /** Saves the karaoke preference (lyric highlight follows the song). */
    fun setKaraokeEnabled(enabled: Boolean) {
        prefs.karaokeEnabled = enabled
        _playerState.update { it.copy(karaokeEnabled = enabled) }
    }

    /** Saves the cover decode quality. */
    fun setCoverQuality(quality: CoverQuality) {
        prefs.coverQuality = quality
        _playerState.update { it.copy(coverQuality = quality) }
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

    /** Checks the latest GitHub release's `version.json`. */
    fun checkForUpdates() {
        if (!BuildConfig.HAS_UPDATER) return
        val current = _updateState.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) return

        updateCheckJob = viewModelScope.launch {
            _updateState.value = UpdateUiState.Checking
            availableUpdate = null
            try {
                val info = updateChecker.fetchLatest()
                availableUpdate = info
                _updateState.value = if (info == null) {
                    UpdateUiState.UpToDate
                } else {
                    UpdateUiState.Available(info)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to check for updates", e)
                _updateState.value = UpdateUiState.Error(
                    messageRes = R.string.update_check_failed,
                    canRetry = true
                )
            }
        }
    }

    /** Downloads the found update APK and verifies it. */
    fun downloadUpdate() {
        if (!BuildConfig.HAS_UPDATER) return
        val info = availableUpdate ?: return
        if (updateDownloadJob?.isActive == true) return

        updateDownloadJob = viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading(info, 0f)
            try {
                val file = UpdateDownloader.download(app, info) { progress ->
                    val current = _updateState.value
                    if (current is UpdateUiState.Downloading) {
                        _updateState.value = current.copy(progress = progress)
                    }
                }
                _updateState.value = UpdateUiState.Ready(info, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Update download failed", e)
                _updateState.value = UpdateUiState.Error(
                    messageRes = R.string.update_download_failed,
                    canRetry = true
                )
            }
        }
    }

    /** Opens the package installer, or the unknown-sources permission settings. */
    fun installUpdate() {
        val ready = _updateState.value as? UpdateUiState.Ready ?: return
        if (!UpdateInstaller.canInstall(app)) {
            UpdateInstaller.openPermissionSettings(app)
            _statusMessage.value = UiMessage(R.string.update_permission_required)
            return
        }
        if (UpdateInstaller.install(app, ready.file)) {
            _updateState.value = UpdateUiState.Hidden
        } else {
            _statusMessage.value = UiMessage(R.string.update_install_failed)
        }
    }

    /** Closes the update dialog and cancels any running work. */
    fun dismissUpdate() {
        updateCheckJob?.cancel()
        updateDownloadJob?.cancel()
        updateCheckJob = null
        updateDownloadJob = null
        _updateState.value = UpdateUiState.Hidden
    }

    /** Retries the check or download for the current stage. */
    fun retryUpdate() {
        if (availableUpdate != null) downloadUpdate() else checkForUpdates()
    }

    /** Adds or removes [song] from the local favorites. */
    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            if (favoriteDao.isFavorite(song.videoId)) {
                favoriteDao.delete(song.videoId)
            } else {
                favoriteDao.insert(
                    FavoriteEntity(
                        videoId = song.videoId,
                        title = song.title,
                        artist = song.artist,
                        thumbnailUrl = song.thumbnailUrl,
                        durationSec = song.durationSec
                    )
                )
            }
        }
    }

    /** Creates a new local playlist and optionally inserts [initialSong]. */
    fun createPlaylist(name: String, initialSong: Song? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
            initialSong?.let { song ->
                playlistDao.addSongToPlaylist(
                    PlaylistSongEntity(
                        playlistId = id,
                        videoId = song.videoId,
                        title = song.title,
                        artist = song.artist,
                        thumbnailUrl = song.thumbnailUrl,
                        durationSec = song.durationSec
                    )
                )
            }
            _statusMessage.value = UiMessage(R.string.playlist_created, listOf(name.trim()))
        }
    }

    /** Adds [song] to playlist [playlistId]. */
    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            playlistDao.addSongToPlaylist(
                PlaylistSongEntity(
                    playlistId = playlistId,
                    videoId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    thumbnailUrl = song.thumbnailUrl,
                    durationSec = song.durationSec
                )
            )
            _statusMessage.value = UiMessage(R.string.playlist_song_added)
        }
    }

    /** Deletes the local playlist with [playlistId]. */
    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistDao.deletePlaylistSongs(playlistId)
            playlistDao.deletePlaylist(playlistId)
        }
    }

    /**
     * Stores download progress in steps of at least 2% so the UI does not
     * recompose hundreds of times per song during a fast download.
     */
    private fun updateDownloadProgress(videoId: String, progress: Float) {
        val current = _downloadProgress.value[videoId]
        if (current != null && progress < 1f && progress - current < 0.02f) return
        _downloadProgress.update { it + (videoId to progress) }
    }

    /** Downloads or removes [song] from offline storage. */
    fun toggleOfflineDownload(song: Song) {
        if (song.videoId in _downloadProgress.value) return
        val willDownload = song.videoId !in offlineIds.value
        if (willDownload) {
            _downloadProgress.update { it + (song.videoId to 0f) }
        }
        viewModelScope.launch {
            try {
                if (willDownload) {
                    offlineManager.downloadSong(
                        song = song,
                        targetBitrateBps = _playerState.value.audioQuality.targetBps
                    ) { progress ->
                        updateDownloadProgress(song.videoId, progress)
                    }
                    _statusMessage.value = UiMessage(R.string.offline_saved)
                } else {
                    offlineManager.removeOffline(song.videoId)
                    _statusMessage.value = UiMessage(R.string.offline_removed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Download failed", e)
                _statusMessage.value = UiMessage(R.string.error_download)
            } finally {
                if (willDownload) _downloadProgress.update { it - song.videoId }
            }
        }
    }

    /** Downloads every song in [songs] sequentially for offline mode. */
    fun downloadAllSongs(songs: List<Song>) {
        if (songs.isEmpty() || downloadAllJob?.isActive == true) return
        downloadAllJob = viewModelScope.launch {
            val bitrate = _playerState.value.audioQuality.targetBps
            var saved = 0
            var failed = 0
            for (song in songs) {
                if (song.videoId in offlineIds.value || song.videoId in _downloadProgress.value) continue
                _downloadProgress.update { it + (song.videoId to 0f) }
                try {
                    offlineManager.downloadSong(song, bitrate) { progress ->
                        updateDownloadProgress(song.videoId, progress)
                    }
                    saved++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed++
                } finally {
                    _downloadProgress.update { it - song.videoId }
                }
            }
            _statusMessage.value = when {
                saved == 0 && failed == 0 -> UiMessage(R.string.bulk_all_saved)
                failed > 0 -> UiMessage(R.string.bulk_saved_failed, listOf(saved, failed))
                else -> UiMessage(R.string.bulk_saved, listOf(saved))
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private companion object {
        /** Remaining song count before the next radio page is loaded. */
        const val RADIO_PREFETCH_AHEAD = 3

        /** A queue up to this size is filled with radio when playback starts. */
        const val RADIO_INITIAL_QUEUE_MAX = 60

        /** Minimum delay before retrying after radio fails to load. */
        const val RADIO_RETRY_DELAY_MS = 30_000L

        /** Position save interval while a song is playing. */
        const val QUEUE_SAVE_INTERVAL_MS = 20_000L

        /** Minimum position change before the snapshot is rewritten. */
        const val POSITION_SAVE_STEP_MS = 5_000L

        /** Song limit in the snapshot so the queue file stays small. */
        const val QUEUE_SNAPSHOT_MAX_SONGS = 200

        /** Number of songs before the current position kept for context. */
        const val QUEUE_SNAPSHOT_CONTEXT_BEFORE = 20

        /** How long the Home cache is fresh before a network refresh. */
        const val HOME_CACHE_TTL_MS = 6L * 60L * 60L * 1000L

        /** Quick Picks song limit stored in the Home cache. */
        const val HOME_CACHE_SONG_LIMIT = 40

        /** Song limit per mood chip feed. */
        const val CHIP_FEED_LIMIT = 30

        /** Number of chip feeds kept in memory. */
        const val CHIP_CACHE_MAX = 6

        /** Song limit on the Related tab. */
        const val RELATED_LIMIT = 25

        /** Number of Related results cached per song. */
        const val RELATED_CACHE_MAX = 5

        /** Personal recommendation cache age before recomputation. */
        const val PERSONAL_CACHE_TTL_MS = 6L * 60L * 60L * 1000L

        /** Longer cache in lite mode to save network and battery. */
        const val PERSONAL_CACHE_TTL_LITE_MS = 12L * 60L * 60L * 1000L

        /** Minimum delay between recomputations to avoid flooding the network. */
        const val PERSONAL_REFRESH_COOLDOWN_MS = 5L * 60L * 1000L

        /** Number of new plays before recommendations are recomputed. */
        const val PERSONAL_REFRESH_PLAYS = 3

        /** Stat row limit read for scoring. */
        const val STATS_FETCH_LIMIT = 200

        /** Candidates fetched from one radio seed. */
        const val SEED_CANDIDATE_LIMIT = 30

        /** Favorite artist limit from onboarding. */
        const val MAX_FAVORITE_ARTISTS = 5

        /** How early the next queue entry is queued for gapless playback. */
        const val NEXT_PREFETCH_BEFORE_END_MS = 20_000L

        /** How early the incoming track is prepared in the second player. */
        const val CROSSFADE_PREPARE_BEFORE_END_MS = 30_000L

        /** When the volume ramp starts before the current song ends. */
        const val CROSSFADE_START_BEFORE_END_MS = 6_000L

        /** Minimum duration before a track change counts as a skip. */
        const val SKIP_MIN_MS = 30_000L

        /** Minimum duration fraction before a track change counts as a skip. */
        const val SKIP_RATIO = 0.30
    }

    override fun onCleared() {
        finalizeActivePlay()
        saveQueueSnapshot(force = true)
        playJob?.cancel()
        nextPrefetchJob?.cancel()
        sleepJob?.cancel()
        crossfadePendingId = null
        sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
