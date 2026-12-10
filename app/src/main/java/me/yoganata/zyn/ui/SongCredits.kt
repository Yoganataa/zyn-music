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
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.remote.InnerTubeClient
import me.yoganata.zyn.data.remote.SongCredit
import org.json.JSONException
import java.io.IOException

/**
 * Owns the open song-credits sheet: which song is showing, its credits, and
 * the one request at a time. The sheet renders it; the player and song menus
 * only ask for a song.
 */
class SongCredits(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean,
    private val onStatus: (UiMessage) -> Unit
) {
    data class State(
        val song: Song,
        val credits: List<SongCredit> = emptyList(),
        val isLoading: Boolean = true,
        val failed: Boolean = false
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    private var job: Job? = null

    /** Opens the sheet for [song] and replaces any earlier request. */
    fun open(song: Song) {
        job?.cancel()
        _state.value = State(song)
        if (!hasNetwork()) {
            onStatus(UiMessage(R.string.error_offline))
            _state.value = State(song, isLoading = false, failed = true)
            return
        }
        load(song)
    }

    /** Retries the failed request for the song still on screen. */
    fun retry() {
        val song = _state.value?.song ?: return
        open(song)
    }

    fun close() {
        job?.cancel()
        _state.value = null
    }

    private fun load(song: Song) {
        job = scope.launch {
            val credits = try {
                innerTube.fetchSongCredits(song)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.w("Zyn", "Song credits request failed", e)
                null
            } catch (e: JSONException) {
                Log.w("Zyn", "Song credits did not parse", e)
                null
            }
            if (_state.value?.song?.videoId != song.videoId) return@launch
            _state.value = if (credits == null) {
                State(song, isLoading = false, failed = true)
            } else {
                State(song, credits = credits, isLoading = false)
            }
        }
    }
}
