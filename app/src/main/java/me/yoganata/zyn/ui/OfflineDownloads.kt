package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.OfflineManager
import me.yoganata.zyn.data.model.Song

/**
 * Offline downloads with visible progress. Kept outside [MainViewModel] so the
 * ViewModel stays under the source-file budget; downloads stop with the process.
 */
class OfflineDownloads(
    private val manager: OfflineManager,
    private val scope: CoroutineScope,
    private val offlineIds: StateFlow<Set<String>>,
    private val targetBitrate: () -> Int,
    private val onStatus: (UiMessage) -> Unit
) {
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private var bulkJob: Job? = null

    /**
     * Stores progress in steps of at least 2% so the UI does not recompose
     * hundreds of times per song during a fast download.
     */
    private fun updateProgress(videoId: String, progress: Float) {
        val current = _progress.value[videoId]
        if (current != null && progress < 1f && progress - current < 0.02f) return
        _progress.update { it + (videoId to progress) }
    }

    /**
     * Downloads or removes [song] from offline storage. The broad catch is
     * deliberate: any failed resolve, network write, or database write must
     * reach the user as one download error instead of crashing playback.
     */
    @Suppress("TooGenericExceptionCaught")
    fun toggle(song: Song) {
        if (song.videoId in _progress.value) return
        val willDownload = song.videoId !in offlineIds.value
        if (willDownload) {
            _progress.update { it + (song.videoId to 0f) }
        }
        scope.launch {
            try {
                if (willDownload) {
                    manager.downloadSong(
                        song = song,
                        targetBitrateBps = targetBitrate()
                    ) { value ->
                        updateProgress(song.videoId, value)
                    }
                    onStatus(UiMessage(R.string.offline_saved))
                } else {
                    manager.removeOffline(song.videoId)
                    onStatus(UiMessage(R.string.offline_removed))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Download failed", e)
                onStatus(UiMessage(R.string.error_download))
            } finally {
                if (willDownload) _progress.update { it - song.videoId }
            }
        }
    }

    /** Downloads every song in [songs] sequentially for offline mode. */
    fun downloadAll(songs: List<Song>) {
        if (songs.isEmpty() || bulkJob?.isActive == true) return
        bulkJob = scope.launch {
            val bitrate = targetBitrate()
            var saved = 0
            var failed = 0
            for (song in songs) {
                if (song.videoId in offlineIds.value || song.videoId in _progress.value) continue
                _progress.update { it + (song.videoId to 0f) }
                try {
                    manager.downloadSong(song, bitrate) { value ->
                        updateProgress(song.videoId, value)
                    }
                    saved++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed++
                } finally {
                    _progress.update { it - song.videoId }
                }
            }
            onStatus(
                when {
                    saved == 0 && failed == 0 -> UiMessage(R.string.bulk_all_saved)
                    failed > 0 -> UiMessage(R.string.bulk_saved_failed, listOf(saved, failed))
                    else -> UiMessage(R.string.bulk_saved, listOf(saved))
                }
            )
        }
    }

    /** Stops a bulk download when the ViewModel is cleared. */
    fun cancelBulk() {
        bulkJob?.cancel()
    }

    private companion object {
        const val TAG = "Zyn"
    }
}
