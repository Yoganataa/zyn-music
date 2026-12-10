package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.remote.InnerTubeClient
import org.json.JSONException
import java.io.IOException

/**
 * Debounced autocomplete for the Explore field. Each keystroke cancels the
 * previous request, so a fast typist never queues a search per letter. The
 * list is silent on failure: the user can still submit the typed query.
 */
class SearchSuggestions(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean
) {
    private val _items = MutableStateFlow<List<String>>(emptyList())
    val items: StateFlow<List<String>> = _items.asStateFlow()

    private var job: Job? = null
    private var currentQuery = ""

    fun load(raw: String) {
        val query = raw.trim()
        currentQuery = query
        job?.cancel()
        if (query.isEmpty()) {
            _items.value = emptyList()
            return
        }
        job = scope.launch {
            delay(DEBOUNCE_MS)
            if (!hasNetwork()) return@launch
            val result = try {
                innerTube.fetchSearchSuggestions(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.d("Zyn", "Search suggestions failed", e)
                emptyList()
            } catch (e: JSONException) {
                Log.d("Zyn", "Search suggestions did not parse", e)
                emptyList()
            }
            if (currentQuery == query) _items.value = result
        }
    }

    fun clear() {
        currentQuery = ""
        job?.cancel()
        _items.value = emptyList()
    }

    private companion object {
        const val DEBOUNCE_MS = 220L
    }
}
