package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.local.SongStatsDao
import me.yoganata.zyn.data.local.toPlayStat
import me.yoganata.zyn.data.model.ArtistPlayStat
import me.yoganata.zyn.data.model.PlayStat

/**
 * Aggregates the long-term `song_stats` rows for the Recap screen. Kept outside
 * [MainViewModel] so the ViewModel stays under the source-file budget.
 */
class Recap(
    private val dao: SongStatsDao,
    private val scope: CoroutineScope
) {
    data class Data(
        val totalPlayedMs: Long,
        val totalPlays: Int,
        val songCount: Int,
        val topSongs: List<PlayStat>,
        val topArtists: List<ArtistPlayStat>
    )

    private val _state = MutableStateFlow<Data?>(null)
    val state: StateFlow<Data?> = _state.asStateFlow()

    private var loading = false

    /**
     * Reads fresh aggregates; every open refreshes because plays keep
     * changing. The broad catch is deliberate: a Room failure should show the
     * empty state instead of crashing the settings screen.
     */
    @Suppress("TooGenericExceptionCaught")
    fun load() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                _state.value = Data(
                    totalPlayedMs = dao.totalPlayedMs(),
                    totalPlays = dao.totalPlays(),
                    songCount = dao.playedSongCount(),
                    topSongs = dao.top(30)
                        .filter { it.playCount > 0 }
                        .take(10)
                        .map { it.toPlayStat() },
                    topArtists = dao.topArtists(10)
                )
            } catch (e: Exception) {
                // Stats are local, but an IO failure should fall back to the
                // empty state instead of leaving the screen on a spinner.
                Log.w(TAG, "Recap load failed", e)
                _state.value = Data(0L, 0, 0, emptyList(), emptyList())
            } finally {
                loading = false
            }
        }
    }

    companion object {
        /** Whole listening minutes; a partial minute rounds up so "0 min" means "never played". */
        fun listeningMinutes(totalPlayedMs: Long): Long {
            val whole = totalPlayedMs.coerceAtLeast(0L) / 60_000L
            return if (totalPlayedMs > 0L && whole == 0L) 1L else whole
        }

        private const val TAG = "Zyn"
    }
}
