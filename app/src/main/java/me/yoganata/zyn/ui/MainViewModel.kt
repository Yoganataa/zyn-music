package me.yoganata.zyn.ui

import android.app.Application
import android.util.Log
import androidx.compose.runtime.Immutable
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
import me.yoganata.zyn.data.local.CachedPersonalHome
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.HiddenRecommendationEntity
import me.yoganata.zyn.data.local.HiddenRecommendationType
import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.TransitionMode
import me.yoganata.zyn.data.local.toFavoriteEntity
import me.yoganata.zyn.data.local.toPlayStat
import me.yoganata.zyn.data.local.toPlaylistSongEntity
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.ArtistSuggestions
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.GenreCatalog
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
import me.yoganata.zyn.data.update.UpdateInfo
import me.yoganata.zyn.player.PlaybackService
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.QueueRemoval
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
    val favoriteGenres: List<String> = emptyList(),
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
    val deviceProfile: DeviceProfile = prefs.deviceProfile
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

    private val _personalRows = MutableStateFlow<List<PersonalRow>>(emptyList())
    val personalRows: StateFlow<List<PersonalRow>> = _personalRows.asStateFlow()

    private val _isLoadingPersonal = MutableStateFlow(false)
    val isLoadingPersonal: StateFlow<Boolean> = _isLoadingPersonal.asStateFlow()

    private val _showOnboarding = MutableStateFlow(!prefs.onboardingDone)
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private val _genreArtistSuggestions = MutableStateFlow<List<ArtistSuggestion>>(emptyList())
    val genreArtistSuggestions: StateFlow<List<ArtistSuggestion>> =
        _genreArtistSuggestions.asStateFlow()

    private val _isLoadingGenreArtists = MutableStateFlow(false)
    val isLoadingGenreArtists: StateFlow<Boolean> = _isLoadingGenreArtists.asStateFlow()

    private var genreArtistSuggestionsJob: Job? = null

    private val _showArtistPicker = MutableStateFlow(false)
    val showArtistPicker: StateFlow<Boolean> = _showArtistPicker.asStateFlow()

    private val _showGenrePicker = MutableStateFlow(false)
    val showGenrePicker: StateFlow<Boolean> = _showGenrePicker.asStateFlow()

    private val _hiddenArtists = MutableStateFlow<List<String>>(emptyList())
    val hiddenArtists: StateFlow<List<String>> = _hiddenArtists.asStateFlow()

    private val _hiddenUndo = MutableStateFlow<HiddenUndo?>(null)
    val hiddenUndo: StateFlow<HiddenUndo?> = _hiddenUndo.asStateFlow()

    private var personalJob: Job? = null
    private var personalSignalPlays = 0
    private var lastPersonalAttemptMs = 0L
    private var playsSincePersonalRefresh = 0
    private val hiddenSongIds = HashSet<String>()

    private data class CachedGenreSeeds(val songs: List<Song>, val savedAt: Long)

    private val genreSeedCache = object : LinkedHashMap<String, CachedGenreSeeds>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedGenreSeeds>?
        ): Boolean = size > GENRE_CACHE_MAX
    }

    private val _imageCacheBytes = MutableStateFlow(0L)
    val imageCacheBytes: StateFlow<Long> = _imageCacheBytes.asStateFlow()
    val imageCacheMaxBytes: Long by lazy { app.imageCacheMaxBytes() }

    private val _statusMessage = MutableStateFlow<UiMessage?>(null)
    val statusMessage: StateFlow<UiMessage?> = _statusMessage.asStateFlow()

    private val update = UpdateController(app, viewModelScope, prefs) { _statusMessage.value = it }
    val updateState: StateFlow<UpdateUiState> = update.state
    val availableUpdate: StateFlow<UpdateInfo?> = update.availableUpdate
    val silentUpdate: StateFlow<String?> = update.silentUpdate

    private val _lyricsState = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val playback = PlaybackCoordinator(
        app = app,
        scope = viewModelScope,
        prefs = prefs,
        onStatus = { _statusMessage.value = it },
        onLyricsReset = { _lyricsState.value = LyricsState.Idle },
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

    /** Offline download progress per `videoId` (0f–1f) for list indicators. */
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private var downloadAllJob: Job? = null

    init {
        loadHomeQuickPicks()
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
            // Setup is already visible from the first frame on a fresh install.
            // Do not build personal rows behind it; finishing setup refreshes them.
            if (!prefs.onboardingDone) return@launch
            if (!prefs.personalizationEnabled) return@launch
            delay(1_500)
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
                val lite = playback.state.value.liteMode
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
                if (!app.hasNetwork()) return@launch

                val recentStats = withContext(Dispatchers.IO) { songStatsDao.recent(STATS_FETCH_LIMIT) }
                val topStats = withContext(Dispatchers.IO) { songStatsDao.top(STATS_FETCH_LIMIT) }
                val stats = (recentStats + topStats)
                    .distinctBy { it.videoId }
                    .map { it.toPlayStat() }
                val favoriteSongs = withContext(Dispatchers.IO) {
                    favoriteDao.getAll().map { it.toSong() }
                }
                val seedLimit = if (lite) 2 else deviceProfile.personalSeedLimit
                val genreSeeds = resolveGenreSeeds(prefs.favoriteGenres, seedLimit)
                if (stats.isEmpty() && favoriteSongs.isEmpty() &&
                    prefs.favoriteArtists.isEmpty() && genreSeeds.isEmpty()
                ) {
                    _personalRows.value = emptyList()
                    return@launch
                }

                val favoriteIds = favoriteSongs.mapTo(HashSet()) { it.videoId }
                val seeds = RecommendationEngine.pickSeeds(
                    stats = stats,
                    favorites = favoriteSongs,
                    onboardingArtists = prefs.favoriteArtists,
                    fallbackSongs = _homeSongs.value,
                    now = startedAt,
                    limit = seedLimit,
                    genreSeeds = genreSeeds
                ).toMutableList()

                // Onboarding artists missing from the feed/stats are searched first so
                // recommendations can still start from zero.
                if (seeds.size < seedLimit) {
                    for (artist in prefs.favoriteArtists) {
                        if (seeds.size >= seedLimit || !app.hasNetwork()) break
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
                        } catch (e: Exception) {
                            // Ignore an artist that fails the search; other seeds are still used.
                            Log.d("Zyn", "Artist seed search failed: $artist", e)
                        }
                    }
                }
                if (seeds.isEmpty()) {
                    _personalRows.value = emptyList()
                    return@launch
                }

                val candidates = mutableListOf<RecommendationCandidate>()
                for (seed in seeds) {
                    if (!app.hasNetwork()) break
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
                    } catch (e: Exception) {
                        // One failed seed does not cancel the other recommendations.
                        Log.d("Zyn", "Radio seed failed: ${seed.song.videoId}", e)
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

    /**
     * Returns the cached search hits for [genreId], or searches once and keeps
     * the first [GENRE_SEED_CANDIDATES] results. The cache lets the seed
     * resolver reuse a genre search instead of repeating it.
     */
    private suspend fun genreCandidates(genreId: String, language: String): List<Song> {
        val key = "$genreId|$language"
        val now = System.currentTimeMillis()
        genreSeedCache[key]?.takeIf { now - it.savedAt <= GENRE_CACHE_TTL_MS }?.let {
            return it.songs
        }
        if (!app.hasNetwork()) return emptyList()
        val query = GenreCatalog.byId(genreId)?.query(language) ?: return emptyList()
        val found = try {
            innerTube.searchSongs(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("Zyn", "Genre search failed: $genreId", e)
            emptyList()
        }
        if (found.isNotEmpty()) {
            genreSeedCache[key] = CachedGenreSeeds(
                songs = found.take(GENRE_SEED_CANDIDATES),
                savedAt = now
            )
        }
        return found.take(GENRE_SEED_CANDIDATES)
    }

    /**
     * Resolves selected genres to one YouTube search hit each, keeping artists
     * distinct so three genres do not all become the same seed.
     */
    private suspend fun resolveGenreSeeds(genreIds: List<String>, limit: Int): List<Song> {
        val ids = GenreCatalog.sanitize(genreIds).take(limit)
        if (ids.isEmpty()) return emptyList()
        val language = prefs.appLanguage.code
        val songs = mutableListOf<Song>()
        val artists = HashSet<String>()
        val knownIds = HashSet<String>()
        for (id in ids) {
            val song = genreCandidates(id, language).firstOrNull {
                it.videoId !in knownIds && it.artist.trim().lowercase() !in artists
            } ?: continue
            songs += song
            knownIds += song.videoId
            artists += song.artist.trim().lowercase()
        }
        return songs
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

    /** Opens the optional artist picker from Settings. */
    fun openArtistPicker() {
        _showArtistPicker.value = true
        suggestArtists(prefs.favoriteGenres)
    }

    /** Closes the artist picker without saving. */
    fun closeArtistPicker() {
        _showArtistPicker.value = false
    }

    /** Opens the optional genre picker from Settings. */
    fun openGenrePicker() {
        _showGenrePicker.value = true
    }

    /** Closes the genre picker without saving. */
    fun closeGenrePicker() {
        _showGenrePicker.value = false
    }

    /**
     * Fills the artist picker with the artists matching the selected genres.
     * Uses YouTube Music's artist search so each row can show a profile image;
     * the list is never hardcoded.
     */
    fun suggestArtists(genres: List<String>) {
        genreArtistSuggestionsJob?.cancel()
        _genreArtistSuggestions.value = emptyList()
        val ids = GenreCatalog.sanitize(genres)
        if (ids.isEmpty()) {
            _isLoadingGenreArtists.value = false
            return
        }
        _isLoadingGenreArtists.value = true
        genreArtistSuggestionsJob = viewModelScope.launch {
            try {
                val language = prefs.appLanguage.code
                val genreArtists = ids.map { id ->
                    if (!app.hasNetwork()) return@map emptyList<ArtistSuggestion>()
                    val query = GenreCatalog.byId(id)?.query(language)
                        ?: return@map emptyList()
                    try {
                        innerTube.searchArtists(query)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d("Zyn", "Genre artist search failed: $id", e)
                        emptyList()
                    }
                }
                ensureActive()
                _genreArtistSuggestions.value = ArtistSuggestions.fromGenreArtists(
                    genreArtists = genreArtists,
                    perGenre = artistShare(ids.size),
                    limit = ARTIST_SUGGESTION_LIMIT
                )
            } finally {
                if (isActive) _isLoadingGenreArtists.value = false
            }
        }
    }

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
        genreArtistSuggestionsJob?.cancel()
        _genreArtistSuggestions.value = emptyList()
        _isLoadingGenreArtists.value = false
        refreshAfterArtistChange(cleanedArtists)
    }

    /** Saves artist choices from Settings without touching setup completion. */
    fun saveFavoriteArtists(artists: List<String>) {
        val cleaned = cleanArtists(artists)
        prefs.favoriteArtists = cleaned
        playback.updateState { it.copy(favoriteArtists = cleaned) }
        _showArtistPicker.value = false
        refreshAfterArtistChange(cleaned)
    }

    /** Saves genre choices from Settings and rebuilds personal rows. */
    fun saveFavoriteGenres(genres: List<String>) {
        val cleaned = GenreCatalog.sanitize(genres)
        prefs.favoriteGenres = cleaned
        playback.updateState { it.copy(favoriteGenres = cleaned) }
        _showGenrePicker.value = false
        genreSeedCache.clear()
        if (prefs.personalizationEnabled) loadPersonalHome(force = true)
    }

    /**
     * Splits the suggestion budget across the selected genres. One genre can
     * fill the whole list; two or three share it so the first cannot crowd out
     * the rest.
     */
    private fun artistShare(genreCount: Int): Int = when (genreCount) {
        1 -> ARTIST_SUGGESTION_LIMIT
        2 -> ARTIST_SUGGESTION_LIMIT / 2
        else -> ARTISTS_PER_GENRE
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
            if (prefs.personalizationEnabled) loadPersonalHome(force = true)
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
            withContext(Dispatchers.IO) { app.personalHomeCache.clear() }
            _personalRows.value = emptyList()
            _hiddenArtists.value = emptyList()
            personalSignalPlays = 0
            playsSincePersonalRefresh = 0
            _statusMessage.value = UiMessage(R.string.personal_cleared)
            loadPersonalHome(force = true)
        }
    }

    /** Searches songs through InnerTube, or returns Quick Picks when [query] is empty. */
    fun search(query: String) {
        if (query.isBlank()) {
            isShowingHomeFeed = true
            _searchResults.value = _homeSongs.value
            _canLoadMoreExplore.value = exploreSeedVideoId != null
            return
        }
        if (!app.hasNetwork()) {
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
     * Loads the next Explore page. The first page uses radio seeded by the first
     * Quick Picks song; later pages use the continuation token.
     */
    fun loadMoreExplore() {
        if (!isShowingHomeFeed || _isLoadingMore.value) return
        // When offline, tell the user instead of firing a request that is guaranteed to fail.
        if (!app.hasNetwork()) {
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
        playback.updateState { it.copy(appLanguage = language) }
        loadHomeQuickPicks()
        loadPersonalHome(force = true)
    }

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

    /** Saves the cover decode quality. */
    fun setCoverQuality(quality: CoverQuality) {
        prefs.coverQuality = quality
        playback.updateState { it.copy(coverQuality = quality) }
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

    /** Manual update check from Settings. */
    fun checkForUpdates() = update.checkForUpdates()

    /** Downloads the found update APK and verifies it. */
    fun downloadUpdate() = update.downloadUpdate()

    /** Opens the package installer, or the unknown-sources permission settings. */
    fun installUpdate() = update.installUpdate()

    /** Closes the update dialog and cancels any running work. */
    fun dismissUpdate() = update.dismissUpdate()

    /** Marks the silent-update snackbar as consumed. */
    fun clearSilentUpdate() = update.clearSilentUpdate()

    /** Retries the check or download for the current stage. */
    fun retryUpdate() = update.retryUpdate()

    /** Adds or removes [song] from the local favorites. */
    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            if (favoriteDao.isFavorite(song.videoId)) {
                favoriteDao.delete(song.videoId)
            } else {
                favoriteDao.insert(song.toFavoriteEntity())
            }
        }
    }

    /** Creates a new local playlist and optionally inserts [initialSong]. */
    fun createPlaylist(name: String, initialSong: Song? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
            initialSong?.let { song ->
                playlistDao.addSongToPlaylist(song.toPlaylistSongEntity(id))
            }
            _statusMessage.value = UiMessage(R.string.playlist_created, listOf(name.trim()))
        }
    }

    /** Adds [song] to playlist [playlistId]. */
    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            playlistDao.addSongToPlaylist(song.toPlaylistSongEntity(playlistId))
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
                        targetBitrateBps = playback.state.value.audioQuality.targetBps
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
            val bitrate = playback.state.value.audioQuality.targetBps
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

    /* ------------------------------------------------------------------ */
    /* Playback delegation                                                 */
    /* ------------------------------------------------------------------ */

    fun playSongFromList(
        song: Song,
        list: List<Song>,
        sourceLabel: String? = null
    ) = playback.playSongFromList(song, list, sourceLabel)

    fun playAll(list: List<Song>, sourceLabel: String? = null) =
        playback.playAll(list, sourceLabel)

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

    fun jumpToQueueIndex(index: Int, trimRadio: Boolean = true) =
        playback.jumpToQueueIndex(index, trimRadio)

    fun toggleShuffle() = playback.toggleShuffle()

    fun cycleRepeatMode() = playback.cycleRepeatMode()

    fun setTransitionMode(mode: TransitionMode) = playback.setTransitionMode(mode)

    fun setAudioQuality(quality: AudioQuality) = playback.setAudioQuality(quality)

    fun setSleepTimer(minutes: Int?) = playback.setSleepTimer(minutes)

    fun currentPositionMs(): Long = playback.currentPositionMs()

    private companion object {
        /** How long the Home cache is fresh before a network refresh. */
        const val HOME_CACHE_TTL_MS = 6L * 60L * 60L * 1000L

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

        /** Genres kept in memory and the songs remembered per genre. */
        const val GENRE_CACHE_MAX = 8
        const val GENRE_SEED_CANDIDATES = 8
        const val GENRE_CACHE_TTL_MS = 6L * 60L * 60L * 1000L

        /** Artists taken from each selected genre for the setup artist list. */
        const val ARTISTS_PER_GENRE = 8
        const val ARTIST_SUGGESTION_LIMIT = 20

        /** Favorite artist limit from setup. */
        const val MAX_FAVORITE_ARTISTS = 5
    }

    override fun onCleared() {
        playback.release()
        downloadAllJob?.cancel()
        super.onCleared()
    }
}
