package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.remote.InnerTubeClient

/**
 * Debounced live artist search for the setup and Settings picker. Typing
 * again cancels the previous query, and a query shorter than two characters
 * stays local so a single letter does not flood the network.
 */
internal class ArtistSearch(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean
) {
    private val _results = MutableStateFlow<List<ArtistSuggestion>>(emptyList())
    val results: StateFlow<List<ArtistSuggestion>> = _results.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var job: Job? = null

    fun search(query: String) {
        job?.cancel()
        _results.value = emptyList()
        val trimmed = query.trim()
        if (trimmed.length < MIN_QUERY_LENGTH || !hasNetwork()) {
            _isSearching.value = false
            return
        }
        job = scope.launch {
            try {
                delay(DEBOUNCE_MS)
                _isSearching.value = true
                val page = innerTube.searchArtists(trimmed)
                ensureActive()
                _results.value = page.artists
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("Zyn", "Artist search failed: $trimmed", e)
                _results.value = emptyList()
            } finally {
                if (isActive) _isSearching.value = false
            }
        }
    }

    fun clear() {
        job?.cancel()
        job = null
        _results.value = emptyList()
        _isSearching.value = false
    }

    private companion object {
        const val MIN_QUERY_LENGTH = 2
        const val DEBOUNCE_MS = 300L
    }
}
