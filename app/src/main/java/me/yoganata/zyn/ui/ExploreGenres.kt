package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.remote.InnerTubeClient

/**
 * Explore's mood/genre grid: the chips, the selected chip, and its song feed.
 * Kept next to [ExploreSearch] so [MainViewModel] does not carry both Explore
 * responsibilities past the source-file budget.
 */
class ExploreGenres(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean,
    private val onStatus: (UiMessage) -> Unit
) {
    private val _genres = MutableStateFlow<List<HomeChip>>(emptyList())
    val genres: StateFlow<List<HomeChip>> = _genres.asStateFlow()

    private val _selected = MutableStateFlow<HomeChip?>(null)
    val selected: StateFlow<HomeChip?> = _selected.asStateFlow()

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _isLoadingSongs = MutableStateFlow(false)
    val isLoadingSongs: StateFlow<Boolean> = _isLoadingSongs.asStateFlow()

    private var genresJob: Job? = null
    private var songJob: Job? = null
    private var genresLoading = false
    private val cache = object : LinkedHashMap<String, List<Song>>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, List<Song>>?
        ): Boolean = size > CACHE_MAX
    }

    /** Loads the mood/genre chips once per process while online. */
    fun load() {
        if (_genres.value.isNotEmpty() || genresLoading || !hasNetwork()) return
        genresJob?.cancel()
        genresJob = scope.launch {
            genresLoading = true
            try {
                val genres = innerTube.fetchExploreGenres()
                if (genres.isNotEmpty()) _genres.value = genres
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load Explore genres", e)
            } finally {
                genresLoading = false
            }
        }
    }

    /** Selects a genre, toggling it off when the same chip is tapped again. */
    fun select(chip: HomeChip) {
        if (_selected.value?.id == chip.id) {
            _selected.value = null
            _songs.value = emptyList()
            songJob?.cancel()
            _isLoadingSongs.value = false
            return
        }
        _selected.value = chip
        _songs.value = emptyList()
        _isLoadingSongs.value = false
        val cached = cache[chip.id]
        if (cached != null) {
            _songs.value = cached
            return
        }
        songJob?.cancel()
        if (!hasNetwork()) {
            onStatus(UiMessage(R.string.error_offline))
            return
        }
        songJob = scope.launch {
            _isLoadingSongs.value = true
            try {
                val songs = innerTube.fetchHomeChipFeed(chip)
                    .distinctBy { it.videoId }
                    .take(FEED_LIMIT)
                if (songs.isNotEmpty()) {
                    cache[chip.id] = songs
                    if (_selected.value?.id == chip.id) {
                        _songs.value = songs
                    }
                } else if (_selected.value?.id == chip.id) {
                    onStatus(UiMessage(R.string.error_search))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to load Explore genre ${chip.label}", e)
                if (_selected.value?.id == chip.id) {
                    onStatus(UiMessage(R.string.error_search))
                }
            } finally {
                if (_selected.value?.id == chip.id) {
                    _isLoadingSongs.value = false
                }
            }
        }
    }

    /** Drops the chips and their cached feeds, for example after a language change. */
    fun clear() {
        genresJob?.cancel()
        songJob?.cancel()
        _genres.value = emptyList()
        _selected.value = null
        _songs.value = emptyList()
        _isLoadingSongs.value = false
        cache.clear()
    }

    private companion object {
        const val FEED_LIMIT = 30
        const val CACHE_MAX = 6
    }
}
