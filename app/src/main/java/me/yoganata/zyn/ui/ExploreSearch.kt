package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.remote.InnerTubeClient

/**
 * Owns Explore's search state: song and playlist pages, the active category,
 * continuation tokens, and the playlist that is currently open. Kept outside
 * [MainViewModel] because search grows independently and the ViewModel is
 * already close to the source-file budget.
 */
class ExploreSearch(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean,
    private val onStatus: (UiMessage) -> Unit
) {
    enum class Filter {
        ALL,
        SONGS,
        PLAYLISTS
    }

    /** A remote playlist opened from the search results. */
    data class RemotePlaylistState(
        val summary: PlaylistSummary,
        val songs: List<Song> = emptyList(),
        val isLoading: Boolean = true,
        val isLoadingMore: Boolean = false,
        val canLoadMore: Boolean = false,
        val failed: Boolean = false
    )

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _playlists = MutableStateFlow<List<PlaylistSummary>>(emptyList())
    val playlists: StateFlow<List<PlaylistSummary>> = _playlists.asStateFlow()

    private val _filter = MutableStateFlow(Filter.ALL)
    val filter: StateFlow<Filter> = _filter.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _canLoadMore = MutableStateFlow(false)
    val canLoadMore: StateFlow<Boolean> = _canLoadMore.asStateFlow()

    private val _remotePlaylist = MutableStateFlow<RemotePlaylistState?>(null)
    val remotePlaylist: StateFlow<RemotePlaylistState?> = _remotePlaylist.asStateFlow()

    private val _isPreparingPlaylist = MutableStateFlow(false)
    val isPreparingPlaylist: StateFlow<Boolean> = _isPreparingPlaylist.asStateFlow()

    private var query = ""
    private var generation = 0
    private var songContinuation: String? = null
    private var playlistContinuation: String? = null
    private var playlistSongsContinuation: String? = null
    private var searchJob: Job? = null
    private var moreJob: Job? = null
    private var pageJob: Job? = null
    private var morePageJob: Job? = null

    /** Runs a new search for [raw], replacing the previous results. */
    fun search(raw: String) {
        val next = raw.trim()
        if (next.isEmpty()) {
            clear()
            return
        }
        query = next
        val gen = ++generation
        searchJob?.cancel()
        moreJob?.cancel()
        closePlaylist()
        _songs.value = emptyList()
        _playlists.value = emptyList()
        if (!hasNetwork()) {
            _isLoading.value = false
            onStatus(UiMessage(R.string.error_offline))
            return
        }
        searchJob = scope.launch {
            _isLoading.value = true
            _canLoadMore.value = false
            songContinuation = null
            playlistContinuation = null
            try {
                when (_filter.value) {
                    Filter.ALL -> loadAll(next)
                    Filter.SONGS -> loadSongs(next)
                    Filter.PLAYLISTS -> loadPlaylists(next)
                }
            } finally {
                if (gen == generation) _isLoading.value = false
            }
        }
    }

    /** Changes the visible category and re-runs the current query for it. */
    fun setFilter(next: Filter) {
        if (_filter.value == next) return
        _filter.value = next
        if (query.isNotBlank()) search(query)
    }

    /** Appends the next song or playlist page. All is a summary and does not page. */
    fun loadMore() {
        if (_filter.value == Filter.ALL || _isLoading.value || _isLoadingMore.value) return
        val token = when (_filter.value) {
            Filter.SONGS -> songContinuation
            Filter.PLAYLISTS -> playlistContinuation
            Filter.ALL -> null
        } ?: return
        if (!hasNetwork()) {
            onStatus(UiMessage(R.string.error_offline))
            return
        }
        moreJob?.cancel()
        moreJob = scope.launch {
            _isLoadingMore.value = true
            try {
                when (_filter.value) {
                    Filter.SONGS -> {
                        val page = attempt {
                            innerTube.searchSongPage(query, token)
                        } ?: return@launch
                        _songs.value = (_songs.value + page.songs).distinctBy { it.videoId }
                        songContinuation = page.continuation
                        _canLoadMore.value = page.continuation != null
                    }
                    Filter.PLAYLISTS -> {
                        val page = attempt {
                            innerTube.searchPlaylistPage(query, token)
                        } ?: return@launch
                        _playlists.value = (_playlists.value + page.playlists)
                            .distinctBy { it.browseId }
                        playlistContinuation = page.continuation
                        _canLoadMore.value = page.continuation != null
                    }
                    Filter.ALL -> Unit
                }
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    /** Opens a playlist row and loads its first page of songs. */
    fun openPlaylist(summary: PlaylistSummary) {
        pageJob?.cancel()
        morePageJob?.cancel()
        playlistSongsContinuation = null
        _remotePlaylist.value = RemotePlaylistState(summary = summary)
        if (!hasNetwork()) {
            onStatus(UiMessage(R.string.error_offline))
            _remotePlaylist.value = RemotePlaylistState(
                summary = summary,
                isLoading = false,
                failed = true
            )
            return
        }
        pageJob = scope.launch {
            val page = attempt { innerTube.fetchPlaylistSongsPage(summary.browseId) }
            if (page == null) {
                if (_remotePlaylist.value?.summary?.browseId == summary.browseId) {
                    _remotePlaylist.value = RemotePlaylistState(
                        summary = summary,
                        isLoading = false,
                        failed = true
                    )
                }
                return@launch
            }
            if (_remotePlaylist.value?.summary?.browseId != summary.browseId) return@launch
            playlistSongsContinuation = page.continuation
            _remotePlaylist.value = RemotePlaylistState(
                summary = summary,
                songs = page.songs,
                isLoading = false,
                canLoadMore = page.continuation != null,
                failed = page.songs.isEmpty()
            )
        }
    }

    /** Closes the remote playlist and cancels its outstanding pages. */
    fun closePlaylist() {
        pageJob?.cancel()
        morePageJob?.cancel()
        playlistSongsContinuation = null
        _remotePlaylist.value = null
        _isPreparingPlaylist.value = false
    }

    /** Appends one more page to the open remote playlist. */
    fun loadMorePlaylist() {
        val state = _remotePlaylist.value ?: return
        val token = playlistSongsContinuation ?: return
        if (state.isLoading || state.isLoadingMore) return
        if (!hasNetwork()) {
            onStatus(UiMessage(R.string.error_offline))
            return
        }
        morePageJob?.cancel()
        morePageJob = scope.launch {
            _remotePlaylist.value = state.copy(isLoadingMore = true)
            val page = attempt {
                innerTube.fetchPlaylistSongsPage(state.summary.browseId, token)
            }
            if (page == null) {
                if (_remotePlaylist.value?.summary?.browseId == state.summary.browseId) {
                    _remotePlaylist.value = _remotePlaylist.value?.copy(isLoadingMore = false)
                }
                return@launch
            }
            if (_remotePlaylist.value?.summary?.browseId != state.summary.browseId) {
                return@launch
            }
            playlistSongsContinuation = page.continuation
            _remotePlaylist.value = _remotePlaylist.value?.copy(
                songs = (_remotePlaylist.value?.songs.orEmpty() + page.songs)
                    .distinctBy { it.videoId },
                isLoadingMore = false,
                canLoadMore = page.continuation != null
            )
        }
    }

    /**
     * Loads every remaining page of the open playlist so Play and Shuffle do
     * not stop at the first 100 songs. A failed page returns what already
     * loaded instead of dropping the whole list.
     */
    suspend fun completePlaylistSongs(): List<Song> {
        val state = _remotePlaylist.value ?: return emptyList()
        if (state.isLoading) return emptyList()
        var songs = state.songs
        var token = playlistSongsContinuation
        while (token != null) {
            val page = attempt {
                innerTube.fetchPlaylistSongsPage(state.summary.browseId, token)
            } ?: break
            songs = (songs + page.songs).distinctBy { it.videoId }
            token = page.continuation
            playlistSongsContinuation = token
            if (_remotePlaylist.value?.summary?.browseId != state.summary.browseId) {
                return songs
            }
            _remotePlaylist.value = _remotePlaylist.value?.copy(
                songs = songs,
                canLoadMore = token != null
            )
        }
        return songs
    }

    fun setPreparingPlaylist(preparing: Boolean) {
        _isPreparingPlaylist.value = preparing
    }

    /** Drops the current results when the search field is cleared. */
    fun clear() {
        query = ""
        generation++
        searchJob?.cancel()
        moreJob?.cancel()
        _songs.value = emptyList()
        _playlists.value = emptyList()
        _filter.value = Filter.ALL
        songContinuation = null
        playlistContinuation = null
        _canLoadMore.value = false
        _isLoading.value = false
        _isLoadingMore.value = false
        closePlaylist()
    }

    private suspend fun loadAll(query: String) = coroutineScope {
        val songJob = async {
            attempt(reportError = false) { innerTube.searchSongPage(query) }
        }
        val playlistJob = async {
            attempt(reportError = false) { innerTube.searchPlaylistPage(query) }
        }
        val songPage = songJob.await()
        val playlistPage = playlistJob.await()
        if (songPage == null && playlistPage == null) {
            onStatus(UiMessage(R.string.error_search))
            return@coroutineScope
        }
        if (songPage != null) {
            _songs.value = songPage.songs
            songContinuation = songPage.continuation
        }
        if (playlistPage != null) {
            _playlists.value = playlistPage.playlists
            playlistContinuation = playlistPage.continuation
        }
    }

    private suspend fun loadSongs(query: String) {
        val page = attempt { innerTube.searchSongPage(query) } ?: return
        _songs.value = page.songs
        songContinuation = page.continuation
        _canLoadMore.value = page.continuation != null
    }

    private suspend fun loadPlaylists(query: String) {
        val page = attempt { innerTube.searchPlaylistPage(query) } ?: return
        _playlists.value = page.playlists
        playlistContinuation = page.continuation
        _canLoadMore.value = page.continuation != null
    }

    /**
     * Runs one network call. A failure is logged and reported once unless the
     * caller wants to combine several calls before deciding; cancellation is
     * always rethrown so a new query does not surface as an error.
     */
    private suspend fun <T> attempt(
        reportError: Boolean = true,
        block: suspend () -> T
    ): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Zyn", "Explore search request failed", e)
        if (reportError) onStatus(UiMessage(R.string.error_search))
        null
    }
}
