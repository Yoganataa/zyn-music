package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.ArtistSuggestions
import me.yoganata.zyn.data.model.GenreCatalog
import me.yoganata.zyn.data.remote.InnerTubeClient
import org.json.JSONException
import java.io.IOException

/** One genre's artist search, with its own continuation token. */
private data class GenreArtistPage(
    val query: String,
    var continuation: String?
)

/**
 * Builds the artist suggestions for first-run setup and the Settings picker.
 * YouTube Music's artist filter often ends after one page, so the list is
 * widened with the lead artists of the same genre's top songs; both halves
 * follow continuation tokens. Kept outside [MainViewModel] so the ViewModel
 * stays under the source-file budget.
 */
class ArtistSetup(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean,
    private val language: () -> String
) {
    private val _suggestions = MutableStateFlow<List<ArtistSuggestion>>(emptyList())
    val suggestions: StateFlow<List<ArtistSuggestion>> = _suggestions.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _canLoadMore = MutableStateFlow(false)
    val canLoadMore: StateFlow<Boolean> = _canLoadMore.asStateFlow()

    private val pages = mutableListOf<GenreArtistPage>()
    private val seenNames = HashSet<String>()
    private var seedJob: Job? = null
    private var pagingJob: Job? = null

    /**
     * Fills the picker with the artists matching [genres]. Every row comes from
     * a live YouTube Music search; no artist list is hardcoded.
     */
    fun load(genres: List<String>) {
        seedJob?.cancel()
        pagingJob?.cancel()
        _suggestions.value = emptyList()
        pages.clear()
        seenNames.clear()
        _canLoadMore.value = false
        _isLoadingMore.value = false
        val ids = GenreCatalog.sanitize(genres)
        if (ids.isEmpty()) {
            _isLoading.value = false
            return
        }
        _isLoading.value = true
        val lang = language()
        seedJob = scope.launch {
            try {
                val genreArtists = ids.map { id ->
                    if (!hasNetwork()) return@map emptyList<ArtistSuggestion>()
                    val query = GenreCatalog.byId(id)?.query(lang) ?: return@map emptyList()
                    try {
                        val page = innerTube.searchArtists(query)
                        pages += GenreArtistPage(query = query, continuation = page.continuation)
                        page.artists
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        Log.d("Zyn", "Genre artist search failed: $id", e)
                        emptyList()
                    } catch (e: JSONException) {
                        Log.d("Zyn", "Genre artist search did not parse: $id", e)
                        emptyList()
                    }
                }
                ensureActive()
                _suggestions.value = ArtistSuggestions.fromGenreArtists(
                    genreArtists = genreArtists,
                    seen = seenNames
                )
                _canLoadMore.value = pages.any { it.continuation != null }
                _isLoading.value = false

                // The artist filter often ends after one page, so widen the
                // list with the lead artists from the genre's top songs.
                val songArtists = ids.map { id ->
                    if (!hasNetwork()) return@map emptyList<ArtistSuggestion>()
                    val query = GenreCatalog.byId(id)?.query(lang) ?: return@map emptyList()
                    try {
                        ArtistSuggestions.fromSongs(innerTube.searchSongs(query))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        Log.d("Zyn", "Genre song artist search failed: $id", e)
                        emptyList()
                    } catch (e: JSONException) {
                        Log.d("Zyn", "Genre song artist search did not parse: $id", e)
                        emptyList()
                    }
                }
                ensureActive()
                val additions = ArtistSuggestions.fromGenreArtists(
                    genreArtists = songArtists,
                    seen = seenNames
                )
                if (additions.isNotEmpty()) {
                    _suggestions.value = _suggestions.value + additions
                }
            } finally {
                if (isActive) _isLoading.value = false
            }
        }
    }

    /** Appends one more artist-search page per selected genre. */
    fun loadMore() {
        if (_isLoadingMore.value || !_canLoadMore.value) return
        if (!hasNetwork()) {
            _canLoadMore.value = false
            return
        }
        pagingJob?.cancel()
        pagingJob = scope.launch {
            _isLoadingMore.value = true
            try {
                val additionsByGenre = mutableListOf<List<ArtistSuggestion>>()
                for (page in pages) {
                    val token = page.continuation
                    if (token == null) {
                        additionsByGenre.add(emptyList())
                        continue
                    }
                    try {
                        val next = innerTube.searchArtists(page.query, token)
                        page.continuation = next.continuation
                        additionsByGenre.add(next.artists)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        Log.d("Zyn", "Artist page failed: ${page.query}", e)
                        additionsByGenre.add(emptyList())
                    } catch (e: JSONException) {
                        Log.d("Zyn", "Artist page did not parse: ${page.query}", e)
                        additionsByGenre.add(emptyList())
                    }
                }
                ensureActive()
                val additions = ArtistSuggestions.fromGenreArtists(
                    genreArtists = additionsByGenre,
                    seen = seenNames
                )
                if (additions.isNotEmpty()) {
                    _suggestions.value = _suggestions.value + additions
                }
                _canLoadMore.value = pages.any { it.continuation != null }
            } finally {
                if (isActive) _isLoadingMore.value = false
            }
        }
    }

    /** Drops the suggestions and any request still running. */
    fun clear() {
        seedJob?.cancel()
        pagingJob?.cancel()
        _suggestions.value = emptyList()
        _isLoading.value = false
        _isLoadingMore.value = false
        _canLoadMore.value = false
        pages.clear()
        seenNames.clear()
    }
}
