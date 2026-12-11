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
    private val onStatus: (UiMessage) -> Unit,
    private val onLibraryChanged: suspend () -> Unit = {}
) {
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    /** Songs in flight, in start order, for the download manager sheet. */
    private val _active = MutableStateFlow<List<Song>>(emptyList())
    val active: StateFlow<List<Song>> = _active.asStateFlow()

    private var bulkJob: Job? = null

    private fun markActive(song: Song) {
        _active.update { list ->
            if (list.any { it.videoId == song.videoId }) list else list + song
        }
    }

    private fun markFinished(videoId: String) {
        _active.update { list -> list.filterNot { it.videoId == videoId } }
    }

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
            markActive(song)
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
                    onLibraryChanged()
                } else {
                    manager.removeOffline(song.videoId)
                    onStatus(UiMessage(R.string.offline_removed))
                    onLibraryChanged()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Download failed", e)
                onStatus(UiMessage(R.string.error_download))
            } finally {
                if (willDownload) {
                    _progress.update { it - song.videoId }
                    markFinished(song.videoId)
                }
            }
        }
    }

    /** Downloads one song without toggling; used by auto-download. */
    fun download(song: Song) {
        if (song.videoId in offlineIds.value || song.videoId in _progress.value) return
        toggle(song)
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
                markActive(song)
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
                    markFinished(song.videoId)
                }
            }
            if (saved > 0) onLibraryChanged()
            onStatus(
                when {
                    saved == 0 && failed == 0 -> UiMessage(R.string.bulk_all_saved)
                    failed > 0 -> UiMessage(R.string.bulk_saved_failed, listOf(saved, failed))
                    else -> UiMessage(R.string.bulk_saved, listOf(saved))
                }
            )
        }
    }

    /**
     * Removes the chosen downloads and reports the batch once. The broad catch
     * is deliberate: a failed delete must reach the user as one error.
     */
    @Suppress("TooGenericExceptionCaught")
    fun removeSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        scope.launch {
            try {
                songs.forEach { manager.removeOffline(it.videoId) }
                onLibraryChanged()
                onStatus(UiMessage(R.string.offline_removed_batch))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Removing downloads failed", e)
                onStatus(UiMessage(R.string.error_download))
            }
        }
    }

    /** Deletes every download, stopping a bulk transfer first. */
    @Suppress("TooGenericExceptionCaught")
    fun removeAllDownloads() {
        scope.launch {
            try {
                bulkJob?.cancel()
                manager.removeAll()
                onLibraryChanged()
                onStatus(UiMessage(R.string.offline_removed_all))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Removing downloads failed", e)
                onStatus(UiMessage(R.string.error_download))
            }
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
