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
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.model.asPlaylistSummary
import me.yoganata.zyn.data.remote.ArtistBrowsePage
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
        VIDEOS,
        ALBUMS,
        ARTISTS,
        PLAYLISTS,
        FEATURED
    }

    enum class RemoteKind { PLAYLIST, ALBUM, ARTIST }

    /** A remote playlist, album, or artist opened from the search results. */
    data class RemotePlaylistState(
        val summary: PlaylistSummary,
        val kind: RemoteKind = RemoteKind.PLAYLIST,
        val songs: List<Song> = emptyList(),
        val artistPage: ArtistBrowsePage? = null,
        val isLoading: Boolean = true,
        val isLoadingMore: Boolean = false,
        val canLoadMore: Boolean = false,
        val failed: Boolean = false
    )

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _playlists = MutableStateFlow<List<PlaylistSummary>>(emptyList())
    val playlists: StateFlow<List<PlaylistSummary>> = _playlists.asStateFlow()

    private val _videos = MutableStateFlow<List<Song>>(emptyList())
    val videos: StateFlow<List<Song>> = _videos.asStateFlow()

    private val _albums = MutableStateFlow<List<CollectionSummary>>(emptyList())
    val albums: StateFlow<List<CollectionSummary>> = _albums.asStateFlow()

    private val _artists = MutableStateFlow<List<CollectionSummary>>(emptyList())
    val artists: StateFlow<List<CollectionSummary>> = _artists.asStateFlow()

    private val _featured = MutableStateFlow<List<PlaylistSummary>>(emptyList())
    val featured: StateFlow<List<PlaylistSummary>> = _featured.asStateFlow()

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

    /** One deeper page plus the continuation token that belongs to it. */
    private data class RemotePageEntry(
        val state: RemotePlaylistState,
        val continuation: String?
    )

    private val pageBackStack = ArrayDeque<RemotePageEntry>()

    private val _isPreparingPlaylist = MutableStateFlow(false)
    val isPreparingPlaylist: StateFlow<Boolean> = _isPreparingPlaylist.asStateFlow()

    private var query = ""
    private var generation = 0
    private var songContinuation: String? = null
    private var videoContinuation: String? = null
    private var albumContinuation: String? = null
    private var artistContinuation: String? = null
    private var playlistContinuation: String? = null
    private var featuredContinuation: String? = null
    private var playlistSongsContinuation: String? = null
    private var searchJob: Job? = null
    private var moreJob: Job? = null
    private var lookupJob: Job? = null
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
        closeAllPlaylist()
        _songs.value = emptyList()
        _videos.value = emptyList()
        _albums.value = emptyList()
        _artists.value = emptyList()
        _playlists.value = emptyList()
        _featured.value = emptyList()
        if (!hasNetwork()) {
            _isLoading.value = false
            onStatus(UiMessage(R.string.error_offline))
            return
        }
        searchJob = scope.launch {
            _isLoading.value = true
            _canLoadMore.value = false
            songContinuation = null
            videoContinuation = null
            albumContinuation = null
            artistContinuation = null
            playlistContinuation = null
            featuredContinuation = null
            try {
                when (_filter.value) {
                    Filter.ALL -> loadAll(next)
                    Filter.SONGS -> loadSongs(next)
                    Filter.VIDEOS -> loadVideos(next)
                    Filter.ALBUMS -> loadAlbums(next)
                    Filter.ARTISTS -> loadArtists(next)
                    Filter.PLAYLISTS -> loadPlaylists(next)
                    Filter.FEATURED -> loadFeatured(next)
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

    /** Appends the next page of the active filter. All is a summary and does not page. */
    fun loadMore() {
        if (_filter.value == Filter.ALL || _isLoading.value || _isLoadingMore.value) return
        val token = when (_filter.value) {
            Filter.SONGS -> songContinuation
            Filter.VIDEOS -> videoContinuation
            Filter.ALBUMS -> albumContinuation
            Filter.ARTISTS -> artistContinuation
            Filter.PLAYLISTS -> playlistContinuation
            Filter.FEATURED -> featuredContinuation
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
                    Filter.VIDEOS -> {
                        val page = attempt {
                            innerTube.searchVideoPage(query, token)
                        } ?: return@launch
                        _videos.value = (_videos.value + page.songs).distinctBy { it.videoId }
                        videoContinuation = page.continuation
                        _canLoadMore.value = page.continuation != null
                    }
                    Filter.ALBUMS -> {
                        val page = attempt {
                            innerTube.searchAlbumPage(query, token)
                        } ?: return@launch
                        _albums.value = (_albums.value + page.collections)
                            .distinctBy { it.browseId }
                        albumContinuation = page.continuation
                        _canLoadMore.value = page.continuation != null
                    }
                    Filter.ARTISTS -> {
                        val page = attempt {
                            innerTube.searchArtistCollectionPage(query, token)
                        } ?: return@launch
                        _artists.value = (_artists.value + page.collections)
                            .distinctBy { it.browseId }
                        artistContinuation = page.continuation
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
                    Filter.FEATURED -> {
                        val page = attempt {
                            innerTube.searchFeaturedPlaylistPage(query, token)
                        } ?: return@launch
                        _featured.value = (_featured.value + page.playlists)
                            .distinctBy { it.browseId }
                        featuredContinuation = page.continuation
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
    fun openPlaylist(summary: PlaylistSummary) =
        openCollection(summary, RemoteKind.PLAYLIST)

    /** Opens an album row; its songs come from the album browse page. */
    fun openAlbum(summary: PlaylistSummary) =
        openCollection(summary, RemoteKind.ALBUM)

    /** Opens an artist row; its page brings the songs and browse shelves. */
    fun openArtist(summary: PlaylistSummary) =
        openCollection(summary, RemoteKind.ARTIST)

    /**
     * Resolves a song's artist by searching the name, then opens the artist
     * page. An exact name match wins before a loose contains match.
     */
    fun openArtistByName(name: String) {
        val term = name.trim()
        if (term.isEmpty()) return
        lookupJob?.cancel()
        lookupJob = scope.launch {
            if (!hasNetwork()) {
                onStatus(UiMessage(R.string.error_offline))
                return@launch
            }
            val page = attempt { innerTube.searchArtistCollectionPage(term) } ?: return@launch
            val match = page.collections.firstOrNull { it.title.equals(term, ignoreCase = true) }
                ?: page.collections.firstOrNull {
                    it.title.contains(term, ignoreCase = true) ||
                        term.contains(it.title, ignoreCase = true)
                }
            if (match == null) {
                onStatus(UiMessage(R.string.error_search))
                return@launch
            }
            openCollection(match.asPlaylistSummary(), RemoteKind.ARTIST)
        }
    }

    /** Resolves a song's album from its title and artist, then opens it. */
    fun openAlbumByName(title: String, artist: String) {
        val album = title.trim()
        if (album.isEmpty()) return
        val term = listOf(album, artist.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        lookupJob?.cancel()
        lookupJob = scope.launch {
            if (!hasNetwork()) {
                onStatus(UiMessage(R.string.error_offline))
                return@launch
            }
            val page = attempt { innerTube.searchAlbumPage(term) } ?: return@launch
            val match = page.collections.firstOrNull { it.title.equals(album, ignoreCase = true) }
                ?: page.collections.firstOrNull {
                    it.title.contains(album, ignoreCase = true) ||
                        album.contains(it.title, ignoreCase = true)
                }
            if (match == null) {
                onStatus(UiMessage(R.string.error_search))
                return@launch
            }
            openCollection(match.asPlaylistSummary(), RemoteKind.ALBUM)
        }
    }

    private fun openCollection(summary: PlaylistSummary, kind: RemoteKind) {
        val current = _remotePlaylist.value
        if (current != null &&
            !current.isLoading &&
            current.summary.browseId != summary.browseId
        ) {
            pageBackStack.addLast(RemotePageEntry(current, playlistSongsContinuation))
        }
        pageJob?.cancel()
        morePageJob?.cancel()
        playlistSongsContinuation = null
        _remotePlaylist.value = RemotePlaylistState(summary = summary, kind = kind)
        if (!hasNetwork()) {
            onStatus(UiMessage(R.string.error_offline))
            _remotePlaylist.value = RemotePlaylistState(
                summary = summary,
                kind = kind,
                isLoading = false,
                failed = true
            )
            return
        }
        pageJob = scope.launch {
            if (kind == RemoteKind.ARTIST) {
                loadArtistPage(summary)
                return@launch
            }
            val page = attempt { loadCollectionPage(summary, kind, null) }
            if (page == null) {
                if (_remotePlaylist.value?.summary?.browseId == summary.browseId) {
                    _remotePlaylist.value = RemotePlaylistState(
                        summary = summary,
                        kind = kind,
                        isLoading = false,
                        failed = true
                    )
                }
                return@launch
            }
            if (_remotePlaylist.value?.summary?.browseId != summary.browseId) return@launch
            playlistSongsContinuation = page.second
            // An album card's subtitle is its year, not the artist. The track
            // rows carry the artist, so the header and the library save use it.
            val resolved = if (kind == RemoteKind.ALBUM) {
                summary.copy(author = dominantArtist(page.first) ?: summary.author)
            } else {
                summary
            }
            // Single-track albums often omit the artist from the track row;
            // the album header still knows it, so the row is never "Unknown".
            val songs = if (kind == RemoteKind.ALBUM && resolved.author.isNotBlank()) {
                page.first.map { song ->
                    if (song.artist == "Unknown Artist") song.copy(artist = resolved.author)
                    else song
                }
            } else {
                page.first
            }
            _remotePlaylist.value = RemotePlaylistState(
                summary = resolved,
                kind = kind,
                songs = songs,
                isLoading = false,
                canLoadMore = page.second != null,
                failed = songs.isEmpty()
            )
        }
    }

    /** The artist most tracks on an album credit; compilations still resolve. */
    private fun dominantArtist(songs: List<Song>): String? = songs
        .map { it.artist }
        .filter { it.isNotBlank() && it != "Unknown Artist" }
        .groupingBy { it }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key

    /**
     * Loads the artist browse page: header facts, top songs, albums, singles,
     * similar artists, and the description. The summary header inherits the
     * page's real name, image, and monthly-listener line.
     */
    private suspend fun loadArtistPage(summary: PlaylistSummary) {
        val page = attempt { innerTube.fetchArtistBrowsePage(summary.browseId) }
        if (page == null) {
            if (_remotePlaylist.value?.summary?.browseId == summary.browseId) {
                _remotePlaylist.value = RemotePlaylistState(
                    summary = summary,
                    kind = RemoteKind.ARTIST,
                    isLoading = false,
                    failed = true
                )
            }
            return
        }
        if (_remotePlaylist.value?.summary?.browseId != summary.browseId) return
        val resolved = summary.copy(
            title = page.name.ifBlank { summary.title },
            author = page.subtitle.ifBlank { summary.subtitle },
            subtitle = page.subtitle.ifBlank { summary.subtitle },
            thumbnailUrl = page.thumbnailUrl.ifBlank { summary.thumbnailUrl }
        )
        _remotePlaylist.value = RemotePlaylistState(
            summary = resolved,
            kind = RemoteKind.ARTIST,
            songs = page.topSongs,
            artistPage = page,
            isLoading = false
        )
    }

    /** Goes back one remote page, or closes the detail when the stack is empty. */
    fun closePlaylist() {
        pageJob?.cancel()
        morePageJob?.cancel()
        lookupJob?.cancel()
        _isPreparingPlaylist.value = false
        val previous = pageBackStack.removeLastOrNull()
        if (previous != null) {
            _remotePlaylist.value = previous.state
            playlistSongsContinuation = previous.continuation
        } else {
            _remotePlaylist.value = null
            playlistSongsContinuation = null
        }
    }

    /** Closes the whole remote detail stack, as a tab switch or new search should. */
    fun closeAllPlaylist() {
        pageBackStack.clear()
        pageJob?.cancel()
        morePageJob?.cancel()
        lookupJob?.cancel()
        playlistSongsContinuation = null
        _remotePlaylist.value = null
        _isPreparingPlaylist.value = false
    }

    /** Appends one more page to the open remote collection. */
    fun loadMorePlaylist() {
        val state = _remotePlaylist.value ?: return
        if (state.kind == RemoteKind.ALBUM || state.kind == RemoteKind.ARTIST) return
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
                loadCollectionPage(state.summary, state.kind, token)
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
            playlistSongsContinuation = page.second
            _remotePlaylist.value = _remotePlaylist.value?.copy(
                songs = (_remotePlaylist.value?.songs.orEmpty() + page.first)
                    .distinctBy { it.videoId },
                isLoadingMore = false,
                canLoadMore = page.second != null
            )
        }
    }

    /**
     * One page for a playlist, album, or artist. Albums have no continuation;
     * an artist's songs are the matches from a song search for its name.
     */
    private suspend fun loadCollectionPage(
        summary: PlaylistSummary,
        kind: RemoteKind,
        token: String?
    ): Pair<List<Song>, String?> = when (kind) {
        RemoteKind.PLAYLIST -> {
            val page = innerTube.fetchPlaylistSongsPage(summary.browseId, token)
            page.songs to page.continuation
        }
        RemoteKind.ALBUM -> {
            val page = innerTube.fetchPlaylistSongsPage(summary.browseId, token)
            val songs = if (page.songs.isEmpty()) {
                innerTube.searchSongPage("${summary.title} ${summary.author}").songs
            } else {
                page.songs
            }
            // Album track rows carry no artwork of their own; use the album cover
            // so the list, the saved playlist, and the player hero stay in color.
            songs.map { song ->
                if (song.thumbnailUrl.isBlank()) {
                    song.copy(thumbnailUrl = summary.thumbnailUrl)
                } else {
                    song
                }
            } to null
        }
        RemoteKind.ARTIST -> {
            // Artist pages load through fetchArtistBrowsePage; this branch only
            // backs a direct retry that has no page state.
            emptyList<Song>() to null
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
                loadCollectionPage(state.summary, state.kind, token)
            } ?: break
            songs = (songs + page.first).distinctBy { it.videoId }
            token = page.second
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
        _videos.value = emptyList()
        _albums.value = emptyList()
        _artists.value = emptyList()
        _playlists.value = emptyList()
        _featured.value = emptyList()
        _filter.value = Filter.ALL
        songContinuation = null
        videoContinuation = null
        albumContinuation = null
        artistContinuation = null
        playlistContinuation = null
        featuredContinuation = null
        _canLoadMore.value = false
        _isLoading.value = false
        _isLoadingMore.value = false
        closeAllPlaylist()
    }

    /** One page of each section YouTube Music shows on its All tab. */
    private suspend fun loadAll(query: String) = coroutineScope {
        val songJob = async {
            attempt(reportError = false) { innerTube.searchSongPage(query) }
        }
        val artistJob = async {
            attempt(reportError = false) { innerTube.searchArtistCollectionPage(query) }
        }
        val albumJob = async {
            attempt(reportError = false) { innerTube.searchAlbumPage(query) }
        }
        val playlistJob = async {
            attempt(reportError = false) { innerTube.searchPlaylistPage(query) }
        }
        val songPage = songJob.await()
        val artistPage = artistJob.await()
        val albumPage = albumJob.await()
        val playlistPage = playlistJob.await()
        if (songPage == null && artistPage == null && albumPage == null && playlistPage == null) {
            onStatus(UiMessage(R.string.error_search))
            return@coroutineScope
        }
        if (songPage != null) {
            _songs.value = songPage.songs
            songContinuation = songPage.continuation
        }
        if (artistPage != null) {
            _artists.value = artistPage.collections
            artistContinuation = artistPage.continuation
        }
        if (albumPage != null) {
            _albums.value = albumPage.collections
            albumContinuation = albumPage.continuation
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

    private suspend fun loadVideos(query: String) {
        val page = attempt { innerTube.searchVideoPage(query) } ?: return
        _videos.value = page.songs
        videoContinuation = page.continuation
        _canLoadMore.value = page.continuation != null
    }

    private suspend fun loadAlbums(query: String) {
        val page = attempt { innerTube.searchAlbumPage(query) } ?: return
        _albums.value = page.collections
        albumContinuation = page.continuation
        _canLoadMore.value = page.continuation != null
    }

    private suspend fun loadArtists(query: String) {
        val page = attempt { innerTube.searchArtistCollectionPage(query) } ?: return
        _artists.value = page.collections
        artistContinuation = page.continuation
        _canLoadMore.value = page.continuation != null
    }

    private suspend fun loadPlaylists(query: String) {
        val page = attempt { innerTube.searchPlaylistPage(query) } ?: return
        _playlists.value = page.playlists
        playlistContinuation = page.continuation
        _canLoadMore.value = page.continuation != null
    }

    private suspend fun loadFeatured(query: String) {
        val page = attempt { innerTube.searchFeaturedPlaylistPage(query) } ?: return
        _featured.value = page.playlists
        featuredContinuation = page.continuation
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
