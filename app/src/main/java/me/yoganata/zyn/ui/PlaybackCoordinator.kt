package me.yoganata.zyn.ui

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import me.yoganata.zyn.MusicApplication
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.data.local.AudioQuality
import me.yoganata.zyn.data.local.PlayerLayout
import me.yoganata.zyn.data.local.QueueSnapshot
import me.yoganata.zyn.data.local.TransitionMode
import me.yoganata.zyn.data.local.toHistoryEntity
import me.yoganata.zyn.data.model.ExplicitFilter
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.PlaybackHistory
import me.yoganata.zyn.player.PlaybackService
import me.yoganata.zyn.player.QueueMutation
import me.yoganata.zyn.player.QueueNavigator
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.QueueRemoval
import me.yoganata.zyn.player.RepeatOption
import me.yoganata.zyn.util.Formatters
import me.yoganata.zyn.util.hasNetwork
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Owns the MediaController session and the playback queue: transport, queue
 * commands, gapless/crossfade preparation, radio growth, queue persistence,
 * and the listening session used for stats.
 *
 * The ViewModel keeps app-level state (search, Home, personalization) and
 * delegates playback here, so both stay within one responsibility.
 */
class PlaybackCoordinator(
    private val app: MusicApplication,
    private val scope: CoroutineScope,
    private val prefs: AppPreferences,
    private val onStatus: (UiMessage) -> Unit,
    private val onLyricsReset: () -> Unit,
    private val onRelatedReset: () -> Unit,
    private val onPlayRecorded: () -> Unit
) {

    private val innerTube = app.innerTube
    private val historyDao = app.database.historyDao()
    private val offlineDao = app.database.offlineDao()
    private val statsRecorder = app.statsRecorder

    private val _state = MutableStateFlow(
        PlayerUiState(
            transitionMode = prefs.transitionMode,
            audioQuality = prefs.audioQuality,
            appLanguage = prefs.appLanguage,
            liteMode = prefs.liteMode,
            lowRamDevice = prefs.isLowRamDevice,
            animationsEnabled = prefs.animationsEnabled,
            karaokeEnabled = prefs.karaokeEnabled,
            coverQuality = prefs.coverQuality,
            playerLayout = prefs.playerLayout,
            artistPageLayout = prefs.artistPageLayout,
            personalizationEnabled = prefs.personalizationEnabled,
            discoveryLevel = prefs.discoveryLevel,
            favoriteArtists = prefs.favoriteArtists,
            favoriteGenres = prefs.favoriteGenres,
            dynamicColorEnabled = prefs.dynamicColorEnabled,
            skipSilenceEnabled = prefs.skipSilenceEnabled,
            explicitFilter = ExplicitFilter.fromPreferences(
                hideExplicit = prefs.hideExplicitContent,
                explicitOnly = prefs.explicitOnlyContent
            )
        )
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _queueUndo = MutableStateFlow<QueueRemoval?>(null)
    val queueUndo: StateFlow<QueueRemoval?> = _queueUndo.asStateFlow()

    init {
        restoreQueueSnapshot()
        // Save the position periodically so playback can resume after a sudden process death.
        scope.launch {
            while (true) {
                delay(QUEUE_SAVE_INTERVAL_MS)
                if (_state.value.isPlaying) {
                    saveQueueSnapshot()
                    flushActivePlay()
                }
            }
        }
        // Delay the PlaybackService bind until the first frame is done: the service's
        // ExoPlayer + MediaSession creation blocks the main thread on slow devices.
        scope.launch {
            delay(350)
            connectMediaController()
        }
    }

    private var activePlay: ActivePlay? = null
    /** Current playback session, used to compute completion/skip. */
    private data class ActivePlay(
        val song: Song,
        val source: String?,
        var reportedMs: Long = 0L
    )
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var playJob: Job? = null
    private var nextPrefetchJob: Job? = null
    private var crossfadePendingId: String? = null
    private var playGeneration = 0
    private var sleepJob: Job? = null
    // Radio chain for the playback queue. Separate from the Explore tab chain so the
    // visible list and the queue can grow independently.
    private var radioContinuation: String? = null
    private var radioSeedVideoId: String? = null
    private var radioExhausted = false
    private var radioUnavailable = false
    private var isAppendingRadio = false
    private var queueGeneration = 0
    private var lastRadioAttemptMs = 0L
    private val playHistory = PlaybackHistory()
    private var shuffleBaseOrder: List<String> = emptyList()

    // Position restored from the snapshot; used until the MediaController is ready.
    private var restoredPositionMs = 0L
    private var lastSavedVideoId: String? = null
    private var lastSavedIndex = -1
    private var lastSavedQueueSize = -1
    private var lastSavedPositionMs = -1L
    private var notificationFavorite = false
    private var notificationRepeat = RepeatOption.OFF
    private fun connectMediaController() {
        if (controllerFuture != null) return
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (future.isDone && !future.isCancelled) {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    syncPlayerState(mc)
                    pushNotificationState()
                    pushSkipSilenceState()
                }
            }
        }, MoreExecutors.directExecutor())
    }

    /**
     * Waits for [MediaController] to become ready. Useful when the user taps a
     * song before the service finishes connecting on a slow device.
     */
    private suspend fun awaitController(): MediaController? {
        controller?.let { return it }
        connectMediaController()
        val future = controllerFuture ?: return null
        if (future.isDone) return runCatching { future.get() }.getOrNull()
        return suspendCancellableCoroutine { continuation ->
            future.addListener({
                if (continuation.isActive) {
                    continuation.resume(runCatching { future.get() }.getOrNull())
                }
            }, MoreExecutors.directExecutor())
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                // A start, seek, or resume may already own the prefetch job.
                if (nextPrefetchJob?.isActive != true) scheduleNextPrefetch()
            } else {
                flushActivePlay()
                saveQueueSnapshot(force = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // "End of this song" pauses as soon as the player moves on by itself.
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                _state.value.sleepAtEndOfSong
            ) {
                _state.update { it.copy(sleepAtEndOfSong = false) }
                controller?.pause()
                onStatus(UiMessage(R.string.sleep_timer_done))
            }
            // A manual start owns the state and history writes until it completes.
            if (playJob?.isActive == true) return
            val mc = controller ?: return
            handleMediaItemChanged(
                mc = mc,
                mediaId = mediaItem?.mediaId,
                completed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            )
        }

        override fun onEvents(player: Player, events: Player.Events) {
            // A session player swap during a crossfade may arrive as a timeline
            // change without an onMediaItemTransition callback. Nothing else
            // needs this path, and acting on a normal auto transition here would
            // race the callback and misreport the finished song as a skip.
            if (playJob?.isActive == true || crossfadePendingId == null) return
            val mc = controller ?: return
            val mediaId = mc.currentMediaItem?.mediaId ?: return
            if (mediaId != _state.value.currentSong?.videoId) {
                handleMediaItemChanged(mc = mc, mediaId = mediaId, completed = false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val duration = controller?.duration?.coerceAtLeast(0L) ?: 0L
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    // Do not overwrite the restored duration while the controller has no media.
                    durationMs = if (duration > 0L) duration else it.durationMs
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                if (_state.value.sleepAtEndOfSong) {
                    _state.update { it.copy(sleepAtEndOfSong = false) }
                    onStatus(UiMessage(R.string.sleep_timer_done))
                }
                if (crossfadePendingId == null) {
                    handleTrackEnded()
                } else {
                    // If the incoming player never became ready, do not leave
                    // the queue stuck on the finished song.
                    val pending = crossfadePendingId
                    scope.launch {
                        delay(PlaybackService.DEFAULT_CROSSFADE_MS + 2_000L)
                        if (crossfadePendingId == pending &&
                            _state.value.currentSong?.videoId != pending
                        ) {
                            crossfadePendingId = null
                            handleTrackEnded()
                        }
                    }
                }
            }
        }
    }

    private fun syncPlayerState(mc: MediaController) {
        val duration = mc.duration.coerceAtLeast(0L)
        val mediaId = mc.currentMediaItem?.mediaId
        val state = _state.value
        val playingIndex = if (mediaId != null) {
            state.queue.indexOfFirst { it.videoId == mediaId }
        } else {
            -1
        }
        if (playingIndex >= 0) {
            val song = state.queue[playingIndex]
            if (playHistory.currentId() != song.videoId) {
                if (playHistory.currentId() == null) {
                    playHistory.reset(song.videoId)
                } else {
                    playHistory.record(song.videoId)
                }
            }
            _state.update {
                it.copy(
                    currentIndex = playingIndex,
                    currentSong = song,
                    isPlaying = mc.isPlaying,
                    durationMs = if (duration > 0L) {
                        duration
                    } else {
                        song.durationSec * 1000L
                    },
                    queueHistory = playHistory.beforeCurrent()
                )
            }
        } else {
            _state.update {
                it.copy(
                    isPlaying = mc.isPlaying,
                    durationMs = if (duration > 0L) duration else it.durationMs
                )
            }
        }
    }

    /** Current playback position; the UI reads it only while visible so it does not recompose every second. */
    fun currentPositionMs(): Long {
        val mc = controller ?: return restoredPositionMs
        val song = _state.value.currentSong
        if (song != null && mc.currentMediaItem?.mediaId != song.videoId) return restoredPositionMs
        return mc.currentPosition.coerceAtLeast(0L)
    }
    /**
     * Replaces the queue with [list], starting at [song]. Tapping the song that
     * is already playing toggles play/pause instead. "Add to queue" is the only
     * action that keeps the current queue.
     */
    fun playSongFromList(
        song: Song,
        list: List<Song>,
        sourceLabel: String? = null,
        sourceKey: String? = null
    ) {
        val state = _state.value
        if (song.videoId == state.currentSong?.videoId) {
            togglePlayPause()
            return
        }
        resetRadioChain()
        val mutation = QueueOps.fromList(
            songs = list,
            song = song,
            shuffle = state.shuffleEnabled
        )
        shuffleBaseOrder = if (state.shuffleEnabled) list.map { it.videoId } else emptyList()
        playHistory.reset(song.videoId)
        _state.update {
            it.copy(
                queue = mutation.queue,
                queueOrigins = mutation.origins,
                currentIndex = mutation.currentIndex,
                currentSong = song,
                isBuffering = true,
                durationMs = song.durationSec * 1000L,
                sourceLabel = sourceLabel,
                sourceKey = sourceKey,
                queueHistory = emptyList()
            )
        }
        onLyricsReset()
        startPlayback(song)
    }

    /**
     * Plays the entire [list] as a new queue (the Play button on a playlist).
     * When [sourceKey] identifies the queue that is already active, the button
     * toggles playback instead of restarting the list, like YouTube Music.
     * Shuffle always builds a fresh queue.
     */
    fun playAll(
        list: List<Song>,
        sourceLabel: String? = null,
        shuffle: Boolean = false,
        sourceKey: String? = null
    ) {
        if (list.isEmpty()) return
        if (!shuffle && sourceKey != null && _state.value.sourceKey == sourceKey) {
            // A finished queue has nothing to toggle; let the list restart below.
            val mc = controller
            if (mc == null || mc.playbackState != Player.STATE_ENDED) {
                togglePlayPause()
                return
            }
        }
        resetRadioChain()
        val queue = if (shuffle) QueueOps.shuffledOrder(list) else list
        val first = queue.first()
        shuffleBaseOrder = if (shuffle) list.map { it.videoId } else emptyList()
        playHistory.reset(first.videoId)
        _state.update {
            it.copy(
                queue = queue,
                queueOrigins = List(queue.size) { QueueOrigin.USER },
                currentIndex = 0,
                currentSong = first,
                isBuffering = true,
                durationMs = first.durationSec * 1000L,
                sourceLabel = sourceLabel,
                sourceKey = sourceKey,
                queueHistory = emptyList(),
                shuffleEnabled = shuffle
            )
        }
        onLyricsReset()
        startPlayback(first)
    }

    /** Starts [list] in a random order for the header "Shuffle" action. */
    fun playAllShuffled(
        list: List<Song>,
        sourceLabel: String? = null,
        sourceKey: String? = null
    ) {
        playAll(list, sourceLabel, shuffle = true, sourceKey = sourceKey)
    }

    /** Inserts [song] right after the current song. */
    fun playNextInQueue(song: Song) {
        val state = _state.value
        if (state.currentSong == null || state.queue.isEmpty()) {
            playAll(listOf(song))
            return
        }
        val mutation = QueueOps.playNext(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            song = song
        )
        applyQueueMutation(mutation)
        onStatus(UiMessage(R.string.queue_play_next_added))
    }

    /** Adds [song] to the user queue block, before radio songs. */
    fun addToQueue(song: Song) {
        val state = _state.value
        if (state.currentSong == null || state.queue.isEmpty()) {
            playAll(listOf(song))
            return
        }
        val mutation = QueueOps.addToQueue(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            song = song
        )
        applyQueueMutation(mutation)
        onStatus(UiMessage(R.string.queue_added))
    }

    /** Removes queue entries (except the active song) and prepares undo. */
    fun removeQueueItems(indices: Collection<Int>) {
        val state = _state.value
        val result = QueueOps.remove(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            indices = indices
        ) ?: return
        applyQueueMutation(result.first)
        _queueUndo.value = result.second
    }

    /** Restores the queue to the state before the last removal. */
    fun undoQueueRemoval() {
        val removal = _queueUndo.value ?: return
        val current = _state.value.currentSong
        val removedCurrent = removal.queue.getOrNull(removal.currentIndex)
        if (current != null && removedCurrent != null && current.videoId != removedCurrent.videoId) {
            // The song changed after the removal; do not jump back.
            _queueUndo.value = null
            return
        }
        val mutation = QueueOps.restore(removal)
        _state.update {
            it.copy(
                queue = mutation.queue,
                queueOrigins = mutation.origins,
                currentIndex = mutation.currentIndex,
                currentSong = mutation.queue.getOrNull(mutation.currentIndex) ?: it.currentSong
            )
        }
        _queueUndo.value = null
        saveQueueSnapshot(force = true)
        invalidateQueuedNext()
        scheduleNextPrefetch()
    }

    fun clearQueueUndo() {
        _queueUndo.value = null
    }

    /** Moves a queue entry, used by the up/down buttons in the queue panel. */
    fun moveQueueItem(from: Int, to: Int) {
        val state = _state.value
        val mutation = QueueOps.move(
            queue = state.queue,
            origins = state.queueOrigins,
            currentIndex = state.currentIndex,
            from = from,
            to = to
        ) ?: return
        if (state.shuffleEnabled) {
            val fromId = state.queue.getOrNull(from)?.videoId
            val toId = state.queue.getOrNull(to)?.videoId
            if (fromId != null && toId != null) {
                val base = shuffleBaseOrder.toMutableList()
                val fromBase = base.indexOf(fromId)
                val toBase = base.indexOf(toId)
                if (fromBase >= 0 && toBase >= 0 && fromBase != toBase) {
                    base.removeAt(fromBase)
                    base.add(toBase, fromId)
                    shuffleBaseOrder = base
                }
            }
        }
        applyQueueMutation(mutation)
    }

    private fun applyQueueMutation(mutation: QueueMutation) {
        invalidateQueuedNext()
        _state.update {
            it.copy(
                queue = mutation.queue,
                queueOrigins = mutation.origins,
                currentIndex = mutation.currentIndex
            )
        }
        saveQueueSnapshot(force = true)
        scheduleNextPrefetch()
    }
    /**
     * Restores the last queue without playing audio immediately. The stream is
     * resolved when the user taps play, keeping startup light.
     */
    private fun restoreQueueSnapshot() {
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) { app.queueStore.load() } ?: return@launch
            if (_state.value.currentSong != null || _state.value.queue.isNotEmpty()) {
                return@launch
            }
            val savedSong = snapshot.songs.getOrNull(snapshot.currentIndex) ?: return@launch
            restoredPositionMs = snapshot.positionMs
            var queue = snapshot.songs
            var origins = QueueOps.normalizeOrigins(snapshot.songs.size, snapshot.origins)
            var currentIndex = snapshot.currentIndex
            var appliedShuffle = false
            if (snapshot.shuffleEnabled) {
                val savedBase = snapshot.shuffleBaseIds.filter { id ->
                    queue.any { it.videoId == id }
                }
                if (savedBase.isEmpty()) {
                    val base = QueueOps.continueIds(queue, origins, currentIndex)
                    val shuffled = QueueOps.shuffleContinue(queue, origins, currentIndex)
                    if (shuffled != null) {
                        queue = shuffled.queue
                        origins = shuffled.origins
                        appliedShuffle = true
                    }
                    shuffleBaseOrder = base
                } else {
                    shuffleBaseOrder = savedBase
                }
            } else {
                shuffleBaseOrder = emptyList()
            }
            val song = queue[currentIndex]
            val historyIds = snapshot.historyIds.filter { id ->
                queue.any { it.videoId == id }
            }
            playHistory.restore(historyIds, song.videoId)
            _state.update {
                it.copy(
                    queue = queue,
                    queueOrigins = origins,
                    queueHistory = playHistory.beforeCurrent(),
                    currentIndex = currentIndex,
                    currentSong = song,
                    isPlaying = controller?.isPlaying == true,
                    isBuffering = false,
                    durationMs = song.durationSec * 1000L,
                    repeatOption = snapshot.repeatOption,
                    shuffleEnabled = snapshot.shuffleEnabled,
                    sourceLabel = snapshot.sourceLabel,
                    sourceKey = snapshot.sourceKey
                )
            }
            if (appliedShuffle) {
                saveQueueSnapshot(force = true)
            }
            // If the service is still playing another song after the activity reopens, follow it.
            val playingId = controller?.currentMediaItem?.mediaId
            if (playingId != null) {
                val playingIndex = queue.indexOfFirst { it.videoId == playingId }
                if (playingIndex >= 0) {
                    val playingSong = queue[playingIndex]
                    if (playHistory.currentId() != playingSong.videoId) {
                        playHistory.record(playingSong.videoId)
                    }
                    _state.update {
                        it.copy(
                            currentIndex = playingIndex,
                            currentSong = playingSong,
                            queueHistory = playHistory.beforeCurrent()
                        )
                    }
                    restoredPositionMs = 0L
                }
            }
        }
    }

    /** Saves the queue snapshot when it changed enough, or when [force] is set. */
    private fun saveQueueSnapshot(force: Boolean = false) {
        val state = _state.value
        val song = state.currentSong ?: return
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) return
        val position = currentPositionMs()
        val unchanged = song.videoId == lastSavedVideoId &&
            state.currentIndex == lastSavedIndex &&
            state.queue.size == lastSavedQueueSize &&
            abs(position - lastSavedPositionMs) < POSITION_SAVE_STEP_MS
        if (!force && unchanged) return
        val snapshot = buildQueueSnapshot(state, position)
        lastSavedVideoId = song.videoId
        lastSavedIndex = state.currentIndex
        lastSavedQueueSize = state.queue.size
        lastSavedPositionMs = position
        app.appScope.launch { app.queueStore.save(snapshot) }
    }

    /** Bounds the snapshot so the file stays small even when the radio queue grows long. */
    private fun buildQueueSnapshot(state: PlayerUiState, positionMs: Long): QueueSnapshot {
        val queue = state.queue
        val start = if (queue.size > QUEUE_SNAPSHOT_MAX_SONGS) {
            (state.currentIndex - QUEUE_SNAPSHOT_CONTEXT_BEFORE)
                .coerceIn(0, queue.size - QUEUE_SNAPSHOT_MAX_SONGS)
        } else {
            0
        }
        val end = minOf(start + QUEUE_SNAPSHOT_MAX_SONGS, queue.size)
        val songs = queue.subList(start, end).toList()
        val origins = QueueOps.normalizeOrigins(queue.size, state.queueOrigins)
            .subList(start, end)
            .toList()
        val savedIds = songs.mapTo(HashSet()) { it.videoId }
        return QueueSnapshot(
            songs = songs,
            origins = origins,
            currentIndex = (state.currentIndex - start).coerceIn(0, songs.lastIndex),
            positionMs = positionMs,
            repeatOption = state.repeatOption,
            shuffleEnabled = state.shuffleEnabled,
            sourceLabel = state.sourceLabel,
            sourceKey = state.sourceKey,
            savedAt = System.currentTimeMillis(),
            historyIds = playHistory.beforeCurrent().filter { it in savedIds },
            shuffleBaseIds = shuffleBaseOrder.filter { it in savedIds }
        )
    }
    /** Clears the radio chain when the queue is fully replaced. */
    private fun resetRadioChain() {
        queueGeneration += 1
        radioContinuation = null
        radioSeedVideoId = null
        radioExhausted = false
        radioUnavailable = false
        isAppendingRadio = false
    }

    /**
     * Appends YouTube Music radio songs so playback does not stop or jump back to
     * the first song at the end of the initial list. The first page uses the
     * current song as the seed; later pages use the continuation token.
     */
    private fun growRadioQueueIfNeeded() {
        val state = _state.value
        val song = state.currentSong ?: return
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) return
        if (isAppendingRadio || radioExhausted) return
        if (!app.hasNetwork()) return
        if (radioUnavailable) {
            val now = System.currentTimeMillis()
            if (now - lastRadioAttemptMs < RADIO_RETRY_DELAY_MS) return
            radioUnavailable = false
        }

        val remaining = state.queue.lastIndex - state.currentIndex
        val needsSeed = radioSeedVideoId == null
        val shouldStart = needsSeed && state.queue.size <= RADIO_INITIAL_QUEUE_MAX
        if (remaining > RADIO_PREFETCH_AHEAD && !shouldStart) return

        val continuation = radioContinuation
        val seed = radioSeedVideoId ?: song.videoId
        val generation = queueGeneration
        lastRadioAttemptMs = System.currentTimeMillis()
        isAppendingRadio = true
        scope.launch {
            try {
                val page = if (continuation != null) {
                    innerTube.fetchRadioContinuation(continuation)
                } else {
                    innerTube.fetchRadioSongs(seed)
                }
                if (generation != queueGeneration) return@launch
                radioSeedVideoId = seed
                radioContinuation = page.continuation
                if (page.continuation == null) radioExhausted = true
                val knownIds = _state.value.queue.mapTo(HashSet()) { it.videoId }
                val fresh = page.songs.filter { it.videoId !in knownIds }
                if (fresh.isNotEmpty()) {
                    _state.update {
                        val origins = QueueOps.normalizeOrigins(it.queue.size, it.queueOrigins)
                        it.copy(
                            queue = it.queue + fresh,
                            queueOrigins = origins + List(fresh.size) { QueueOrigin.RADIO }
                        )
                    }
                    saveQueueSnapshot(force = true)
                    scheduleNextPrefetch()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to append radio queue", e)
                if (generation == queueGeneration) radioUnavailable = true
            } finally {
                if (generation == queueGeneration) isAppendingRadio = false
            }
        }
    }

    /** Resolves a song's local or remote URI and builds the player item. */
    private suspend fun resolveMediaItem(song: Song): MediaItem {
        val localUri = song.localUri?.takeIf { it.isNotBlank() }
        val localPath = offlineDao.getLocalPath(song.videoId)
        val targetBitrate = _state.value.audioQuality.targetBps
        // Imported files carry their own content URI; only the offline cache
        // is checked on disk, so a deleted import surfaces as a load failure.
        val uri = if (localUri != null) {
            Uri.parse(localUri)
        } else if (localPath != null && File(localPath).exists()) {
            Uri.fromFile(File(localPath))
        } else {
            Uri.parse(innerTube.resolveAudioStreamUrl(song.videoId, targetBitrate))
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setArtworkUri(
                if (song.thumbnailUrl.isNotBlank()) {
                    Uri.parse(Formatters.thumbnailUrlFor(song.thumbnailUrl, 512))
                } else {
                    null
                }
            )
            .build()
        return MediaItem.Builder()
            .setMediaId(song.videoId)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    /**
     * Starts a job that queues the next queue entry in ExoPlayer once the
     * current song is close to its end. ExoPlayer then advances without a
     * silence gap, while manual skips still replace the timeline instantly.
     */
    private fun scheduleNextPrefetch() {
        // A crossfade that is already starting owns the next transition.
        if (crossfadePendingId != null) return
        nextPrefetchJob?.cancel()
        val state = _state.value
        if (state.repeatOption == RepeatOption.ONE) return
        if (state.transitionMode != TransitionMode.GAPLESS &&
            state.transitionMode != TransitionMode.CROSSFADE
        ) {
            return
        }
        val current = state.currentSong ?: return
        if (state.queue.size <= 1) return
        nextPrefetchJob = scope.launch {
            val mc = awaitController() ?: return@launch
            val crossfade = state.transitionMode == TransitionMode.CROSSFADE
            val leadMs = if (crossfade) {
                CROSSFADE_PREPARE_BEFORE_END_MS
            } else {
                NEXT_PREFETCH_BEFORE_END_MS
            }
            while (isActive) {
                if (mc.currentMediaItem?.mediaId != current.videoId) return@launch
                val duration = mc.duration.takeIf { it > 0L }
                    ?: (current.durationSec * 1000L).takeIf { it > 0L }
                    ?: 0L
                val remaining = duration - mc.currentPosition
                if (duration > 0L && remaining <= leadMs) {
                    break
                }
                val waitMs = if (duration > 0L) {
                    remaining - leadMs
                } else {
                    5_000L
                }
                delay(waitMs.coerceIn(500L, 15_000L))
            }
            if (crossfade) {
                prepareCrossfade(mc, current)
            } else {
                enqueueNext(mc, current)
            }
        }
    }

    /** Adds the computed next song after the current one, trimming older items. */
    private suspend fun enqueueNext(mc: MediaController, current: Song) {
        val state = _state.value
        if (state.currentSong?.videoId != current.videoId) return
        if (state.transitionMode != TransitionMode.GAPLESS) return
        if (state.repeatOption == RepeatOption.ONE) return
        val nextIndex = nextIndexForPlayback(state, fromAutoEnd = true) ?: return
        if (nextIndex == state.currentIndex) return
        val next = state.queue.getOrNull(nextIndex) ?: return
        if (mc.currentMediaItem?.mediaId != current.videoId) return
        val currentIndex = mc.currentMediaItemIndex
        if (currentIndex < 0) return
        if (mc.mediaItemCount > currentIndex + 1) return
        try {
            val item = resolveMediaItem(next)
            if (mc.currentMediaItem?.mediaId != current.videoId) return
            if (_state.value.transitionMode != TransitionMode.GAPLESS) return
            if (_state.value.repeatOption == RepeatOption.ONE) return
            if (mc.mediaItemCount > currentIndex + 1) return
            if (currentIndex > 0) {
                runCatching { mc.removeMediaItems(0, currentIndex) }
            }
            mc.addMediaItem(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Zyn", "Failed to prefetch the next track", e)
        }
    }

    /**
     * Resolves the next queue entry, hands it to the second player, and starts
     * the overlap a few seconds before the current song ends. If the user
     * changes the queue or the track before then, the prepared item is dropped.
     */
    private suspend fun prepareCrossfade(mc: MediaController, current: Song) {
        val next = nextSongForAutoEnd() ?: return
        if (mc.currentMediaItem?.mediaId != current.videoId) return
        if (_state.value.transitionMode != TransitionMode.CROSSFADE) return
        if (_state.value.repeatOption == RepeatOption.ONE) return
        val item = try {
            resolveMediaItem(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Zyn", "Failed to prepare the crossfade track", e)
            return
        }
        if (!sendCrossfadeCommand(PlaybackService.ACTION_PREPARE_CROSSFADE, item)) return

        while (currentCoroutineContext().isActive) {
            val playingId = mc.currentMediaItem?.mediaId
            if (playingId != null && playingId != current.videoId) {
                sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
                return
            }
            if (_state.value.transitionMode != TransitionMode.CROSSFADE) {
                sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
                return
            }
            val duration = mc.duration.takeIf { it > 0L }
                ?: (current.durationSec * 1000L).takeIf { it > 0L }
                ?: 0L
            val remaining = duration - mc.currentPosition
            if (duration > 0L && remaining <= CROSSFADE_START_BEFORE_END_MS) break
            delay(250L)
        }
        val playingId = mc.currentMediaItem?.mediaId
        if (playingId != null && playingId != current.videoId) {
            sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
            return
        }
        crossfadePendingId = next.videoId
        sendCrossfadeCommand(
            PlaybackService.ACTION_START_CROSSFADE,
            durationMs = PlaybackService.DEFAULT_CROSSFADE_MS
        )
    }

    private fun nextSongForAutoEnd(): Song? {
        val state = _state.value
        val nextIndex = nextIndexForPlayback(state, fromAutoEnd = true) ?: return null
        if (nextIndex == state.currentIndex) return null
        return state.queue.getOrNull(nextIndex)
    }

    @OptIn(UnstableApi::class)
    private fun sendCrossfadeCommand(
        action: String,
        item: MediaItem? = null,
        durationMs: Long = 0L
    ): Boolean {
        val args = Bundle()
        if (item != null) {
            // The session runs in the same app process, so the playable URI may
            // travel with the item; the default bundle omits it.
            args.putBundle(
                PlaybackService.EXTRA_MEDIA_ITEM,
                item.toBundleIncludeLocalConfiguration()
            )
        }
        if (durationMs > 0L) {
            args.putLong(PlaybackService.EXTRA_DURATION_MS, durationMs)
        }
        return sendSessionCommand(action, args)
    }

    /** Sends a session command and logs failures without disturbing playback. */
    private fun sendSessionCommand(action: String, args: Bundle = Bundle.EMPTY): Boolean {
        val mc = controller ?: return false
        val future = try {
            mc.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        } catch (_: Exception) {
            return false
        }
        future.addListener({
            if (future.isDone && !future.isCancelled) {
                runCatching { future.get() }.onFailure {
                    Log.w("Zyn", "Session command failed: $action", it)
                }
            }
        }, MoreExecutors.directExecutor())
        return true
    }

    /**
     * Tells the service which heart and repeat icon the notification should
     * show. Values are kept so a controller that connects later still gets the
     * current state.
     */
    fun publishNotificationState(favorite: Boolean, repeat: RepeatOption) {
        notificationFavorite = favorite
        notificationRepeat = repeat
        pushNotificationState()
    }

    @OptIn(UnstableApi::class)
    private fun pushSkipSilenceState() {
        val args = Bundle().apply {
            putBoolean(PlaybackService.EXTRA_SKIP_SILENCE, _state.value.skipSilenceEnabled)
        }
        sendSessionCommand(PlaybackService.ACTION_SKIP_SILENCE, args)
    }

    @OptIn(UnstableApi::class)
    private fun pushNotificationState() {
        val args = Bundle().apply {
            putBoolean(PlaybackService.EXTRA_NOTIFICATION_FAVORITE, notificationFavorite)
            putInt(PlaybackService.EXTRA_NOTIFICATION_REPEAT, notificationRepeat.ordinal)
        }
        sendSessionCommand(PlaybackService.ACTION_UPDATE_NOTIFICATION, args)
    }

    /** Removes a queued next item and cancels its prefetch. */
    private fun invalidateQueuedNext() {
        nextPrefetchJob?.cancel()
        crossfadePendingId = null
        sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
        val mc = controller ?: return
        val currentIndex = mc.currentMediaItemIndex
        if (currentIndex < 0) return
        if (mc.mediaItemCount > currentIndex + 1) {
            runCatching { mc.removeMediaItems(currentIndex + 1, mc.mediaItemCount) }
        }
    }

    /**
     * Keeps the queue, history, stats, and lyrics in sync when ExoPlayer
     * advances to a preloaded item by itself.
     */
    private fun handleMediaItemChanged(
        mc: MediaController,
        mediaId: String?,
        completed: Boolean
    ) {
        if (mediaId.isNullOrBlank()) return
        val state = _state.value
        if (state.currentSong?.videoId == mediaId) return
        val index = state.queue.indexOfFirst { it.videoId == mediaId }
        if (index < 0) return
        val crossfadeHandoff = mediaId == crossfadePendingId
        if (crossfadeHandoff) crossfadePendingId = null
        val reachedEnd = completed || crossfadeHandoff
        finalizeActivePlay(completed = reachedEnd, skipped = !reachedEnd)
        nextPrefetchJob?.cancel()
        val song = state.queue[index]
        playHistory.record(song.videoId)
        _state.update {
            it.copy(
                currentIndex = index,
                currentSong = song,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                durationMs = mc.duration.takeIf { duration -> duration > 0L }
                    ?: (song.durationSec * 1000L),
                queueHistory = playHistory.beforeCurrent()
            )
        }
        onLyricsReset()
        scope.launch {
            historyDao.insert(song.toHistoryEntity())
            historyDao.trimOld()
        }
        beginPlaySession(
            song = song,
            startPositionMs = if (crossfadeHandoff) mc.currentPosition.coerceAtLeast(0L) else 0L
        )
        growRadioQueueIfNeeded()
        saveQueueSnapshot(force = true)
        scheduleNextPrefetch()
    }

    private fun startPlayback(song: Song, startPositionMs: Long = 0L) {
        // The previous session counts as a skip if it did not reach the completion threshold.
        finalizeActivePlay(skipped = true)
        invalidateQueuedNext()
        playGeneration += 1
        val generation = playGeneration
        playJob?.cancel()
        onRelatedReset()
        restoredPositionMs = startPositionMs.coerceAtLeast(0L)
        playJob = scope.launch {
            try {
                val mc = awaitController()
                if (mc == null) {
                    _state.update { it.copy(isBuffering = false) }
                    onStatus(UiMessage(R.string.error_controller))
                    return@launch
                }
                applyTransitionAudioMode(mc)
                val useFade = _state.value.transitionMode == TransitionMode.FADE
                if (useFade && mc.isPlaying) {
                    fadeVolume(mc, from = 1f, to = 0f, durationMs = 450L)
                }

                val mediaItem = resolveMediaItem(song)

                if (useFade) mc.volume = 0f
                // Use the MediaItem's built-in startPosition so the restored position still
                // applies even when the controller timeline is not ready for a seek.
                mc.setMediaItem(mediaItem, restoredPositionMs)
                mc.prepare()
                mc.play()

                if (useFade) {
                    fadeVolume(mc, from = 0f, to = 1f, durationMs = 1_050L)
                } else {
                    mc.volume = 1f
                }

                historyDao.insert(song.toHistoryEntity())
                historyDao.trimOld()
                restoredPositionMs = 0L
                if (generation != playGeneration) return@launch
                beginPlaySession(song)
                growRadioQueueIfNeeded()
                saveQueueSnapshot(force = true)
                scheduleNextPrefetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controller?.volume = 1f
                _state.update { it.copy(isBuffering = false) }
                Log.w("Zyn", "Playback failed", e)
                onStatus(UiMessage(R.string.error_playback))
            }
        }
    }

    /** Starts a stats session for a song that actually started playing. */
    private fun beginPlaySession(song: Song, startPositionMs: Long = 0L) {
        if (!prefs.personalizationEnabled) return
        val state = _state.value
        val source = state.sourceLabel
        val origin = state.queueOrigins.getOrNull(state.currentIndex)
        activePlay = ActivePlay(song = song, source = source, reportedMs = startPositionMs)
        statsRecorder.start(
            song = song,
            source = source,
            explicit = origin == QueueOrigin.USER ||
                origin == QueueOrigin.PLAY_NEXT ||
                origin == QueueOrigin.MANUAL
        )
        // A crossfade handoff already played the first seconds of the song.
        statsRecorder.progress(song.videoId, startPositionMs)
        onPlayRecorded()
    }

    /** Saves listening time since the last flush without closing the session. */
    private fun flushActivePlay() {
        val active = activePlay ?: return
        val position = currentPositionMs().coerceAtLeast(0L)
        val delta = (position - active.reportedMs).coerceAtLeast(0L)
        if (delta <= 0L) return
        active.reportedMs = position
        statsRecorder.progress(active.song.videoId, delta)
    }

    /**
     * Closes the active session. [completed] is used when the song truly ended;
     * [skipped] is used when the user changed songs before the completion threshold.
     */
    private fun finalizeActivePlay(completed: Boolean = false, skipped: Boolean = false) {
        val active = activePlay ?: return
        val playerPosition = currentPositionMs().coerceAtLeast(0L)
        // Duration belongs to the song being closed; the player state may already hold
        // the next song during a fast transition.
        val duration = if (active.song.durationSec > 0L) {
            active.song.durationSec * 1000L
        } else {
            _state.value.durationMs
        }
        // On an automatic transition the player already points at the next item, so
        // use the finished song's duration to account for the last listening chunk.
        val position = if (completed && active.song.durationSec > 0L) duration else playerPosition
        val delta = (position - active.reportedMs).coerceAtLeast(0L)
        val reachedEnd = completed || (duration > 0L && position >= (duration * 0.85).toLong())
        val skipCutoff = maxOf(SKIP_MIN_MS, (duration * SKIP_RATIO).toLong())
        val isSkip = skipped && !reachedEnd && position < skipCutoff
        activePlay = null
        if (delta > 0L) statsRecorder.progress(active.song.videoId, delta)
        statsRecorder.result(active.song.videoId, completed = reachedEnd, skipped = isSkip)
    }

    private suspend fun fadeVolume(mc: MediaController, from: Float, to: Float, durationMs: Long) {
        val steps = 8
        val stepDelay = durationMs / steps
        for (i in 1..steps) {
            mc.volume = from + (to - from) * (i / steps.toFloat())
            delay(stepDelay)
        }
        mc.volume = to
    }

    private fun handleTrackEnded() {
        finalizeActivePlay(completed = true)
        if (_state.value.repeatOption == RepeatOption.ONE) {
            val song = _state.value.currentSong ?: return
            controller?.seekTo(0L)
            controller?.play()
            beginPlaySession(song)
        } else {
            playNext(fromAutoEnd = true)
        }
    }

    /** Pauses or resumes audio playback. */
    fun togglePlayPause() {
        val mc = controller
        val song = _state.value.currentSong
        if (mc == null || song == null) return
        val mediaId = mc.currentMediaItem?.mediaId
        if (mediaId == null || mediaId != song.videoId) {
            // The restored queue is not prepared in ExoPlayer; start from the saved position.
            startPlayback(song, restoredPositionMs)
            return
        }
        if (mc.isPlaying) {
            nextPrefetchJob?.cancel()
            crossfadePendingId = null
            sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
            mc.pause()
        } else {
            mc.play()
        }
    }

    /** Seeks to a specific position (in milliseconds). */
    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        val mc = controller
        val song = _state.value.currentSong
        if (mc == null || song == null) return
        if (mc.currentMediaItem?.mediaId != song.videoId) {
            // There is no media in ExoPlayer yet; save the position for the play button.
            restoredPositionMs = clamped
            return
        }
        flushActivePlay()
        crossfadePendingId = null
        sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
        mc.seekTo(clamped)
        activePlay?.reportedMs = clamped
        scheduleNextPrefetch()
    }

    /** Plays the next song according to the play history, shuffle, and repeat mode. */
    fun playNext(fromAutoEnd: Boolean = false) {
        val state = _state.value
        val nextIndex = nextIndexForPlayback(state, fromAutoEnd) ?: return
        jumpToQueueIndex(nextIndex)
    }

    /**
     * The next song after [state], preferring the forward play history so a
     * Previous/Next pair replays the song that was actually played before.
     */
    private fun nextIndexForPlayback(state: PlayerUiState, fromAutoEnd: Boolean): Int? {
        val currentId = state.currentSong?.videoId
        val forwardId = playHistory.peekForward(currentId) { id ->
            state.queue.any { it.videoId == id }
        }
        if (forwardId != null) {
            val index = state.queue.indexOfFirst { it.videoId == forwardId }
            if (index >= 0) return index
        }
        return QueueNavigator.nextIndex(
            queue = state.queue,
            currentIndex = state.currentIndex,
            repeatOption = state.repeatOption,
            fromAutoEnd = fromAutoEnd
        )
    }

    /** Restarts the song if it has played >3 seconds, otherwise follows the play history. */
    fun playPrevious() {
        val mc = controller
        val state = _state.value
        val playingCurrent = mc != null &&
            state.currentSong != null &&
            mc.currentMediaItem?.mediaId == state.currentSong.videoId
        if (playingCurrent && mc.currentPosition > 3_000L) {
            flushActivePlay()
            mc.seekTo(0L)
            activePlay?.reportedMs = 0L
            return
        }
        val currentId = state.currentSong?.videoId
        val backId = playHistory.peekBack(currentId) { id ->
            state.queue.any { it.videoId == id }
        }
        if (backId != null) {
            val index = state.queue.indexOfFirst { it.videoId == backId }
            if (index >= 0) {
                jumpToQueueIndex(index)
                return
            }
        }
        if (state.shuffleEnabled) {
            // With no history, an arbitrary queue neighbour would feel random.
            mc?.seekTo(0L)
            activePlay?.reportedMs = 0L
            return
        }
        val prevIndex = QueueNavigator.previousIndex(state.queue, state.currentIndex) ?: return
        jumpToQueueIndex(prevIndex)
    }

    /** Jumps directly to the song at [index] in the active queue. */
    fun jumpToQueueIndex(index: Int) {
        val state = _state.value
        val queue = state.queue
        if (index !in queue.indices) return
        val song = queue[index]
        if (!playHistory.moveTo(song.videoId)) {
            playHistory.record(song.videoId)
        }
        _state.update {
            it.copy(
                currentIndex = index,
                currentSong = song,
                isBuffering = true,
                queueHistory = playHistory.beforeCurrent()
            )
        }
        onLyricsReset()
        startPlayback(song)
    }

    /** Enables shuffle by shuffling the source block once, or restores its order. */
    fun toggleShuffle() {
        val state = _state.value
        invalidateQueuedNext()
        if (!state.shuffleEnabled) {
            shuffleBaseOrder = QueueOps.continueIds(
                state.queue,
                state.queueOrigins,
                state.currentIndex
            )
            val shuffled = QueueOps.shuffleContinue(
                state.queue,
                state.queueOrigins,
                state.currentIndex
            )
            _state.update {
                it.copy(
                    queue = shuffled?.queue ?: it.queue,
                    queueOrigins = shuffled?.origins ?: it.queueOrigins,
                    shuffleEnabled = true
                )
            }
        } else {
            val restored = QueueOps.restoreContinueOrder(
                state.queue,
                state.queueOrigins,
                state.currentIndex,
                shuffleBaseOrder
            )
            shuffleBaseOrder = emptyList()
            _state.update {
                it.copy(
                    queue = restored?.queue ?: it.queue,
                    queueOrigins = restored?.origins ?: it.queueOrigins,
                    shuffleEnabled = false
                )
            }
        }
        saveQueueSnapshot(force = true)
        scheduleNextPrefetch()
    }

    /** Cycles the repeat mode: `OFF -> ALL -> ONE`. */
    fun cycleRepeatMode() {
        invalidateQueuedNext()
        _state.update {
            val next = when (it.repeatOption) {
                RepeatOption.OFF -> RepeatOption.ALL
                RepeatOption.ALL -> RepeatOption.ONE
                RepeatOption.ONE -> RepeatOption.OFF
            }
            it.copy(repeatOption = next)
        }
        scheduleNextPrefetch()
    }

    /** Changes the track transition mode and saves it to preferences. */
    fun setTransitionMode(mode: TransitionMode) {
        invalidateQueuedNext()
        prefs.transitionMode = mode
        _state.update { it.copy(transitionMode = mode) }
        controller?.let(::applyTransitionAudioMode)
        scheduleNextPrefetch()
    }

    /**
     * Crossfade needs PCM on both players: some devices cannot open a second
     * offloaded AudioTrack. The default one-player modes keep offload enabled.
     */
    @OptIn(UnstableApi::class)
    private fun applyTransitionAudioMode(mc: MediaController) {
        val offload = _state.value.transitionMode != TransitionMode.CROSSFADE
        mc.trackSelectionParameters = TrackSelectionParameters.Builder()
            .setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(
                        if (offload) {
                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                        } else {
                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                        }
                    )
                    .build()
            )
            .build()
    }

    /** Changes the audio quality target and saves it to preferences. */
    fun setAudioQuality(quality: AudioQuality) {
        prefs.audioQuality = quality
        _state.update { it.copy(audioQuality = quality) }
    }

    /** Saves the silence-skip switch and pushes it to the service players. */
    fun setSkipSilenceEnabled(enabled: Boolean) {
        prefs.skipSilenceEnabled = enabled
        _state.update { it.copy(skipSilenceEnabled = enabled) }
        val args = Bundle().apply {
            putBoolean(PlaybackService.EXTRA_SKIP_SILENCE, enabled)
        }
        sendSessionCommand(PlaybackService.ACTION_SKIP_SILENCE, args)
    }

    /** Applies the explicit filter and persists both switches behind it. */
    fun setExplicitFilter(filter: ExplicitFilter) {
        prefs.hideExplicitContent = filter == ExplicitFilter.HIDE_EXPLICIT
        prefs.explicitOnlyContent = filter == ExplicitFilter.EXPLICIT_ONLY
        _state.update { it.copy(explicitFilter = filter) }
    }
    /** Sets the sleep timer in minutes, or `null` to turn it off. */
    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        _state.update { it.copy(sleepMinutesLeft = minutes, sleepAtEndOfSong = false) }
        if (minutes == null || minutes <= 0) return
        sleepJob = scope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining -= 1
                _state.update { it.copy(sleepMinutesLeft = if (remaining > 0) remaining else null) }
            }
            controller?.pause()
            onStatus(UiMessage(R.string.sleep_timer_done))
        }
    }

    /** Pauses once the current song finishes instead of counting minutes. */
    fun setSleepAtEndOfSong(enabled: Boolean) {
        sleepJob?.cancel()
        _state.update {
            it.copy(
                sleepMinutesLeft = null,
                sleepAtEndOfSong = enabled
            )
        }
    }

    /** Applies a settings-only change to the shared player state. */
    fun updateState(transform: (PlayerUiState) -> PlayerUiState) = _state.update(transform)

    /** Drops the current listening session without recording it. */
    fun clearActiveSession() {
        activePlay = null
    }

    /** Stops the controller listener and flushes the last session. */
    fun release() {
        finalizeActivePlay()
        saveQueueSnapshot(force = true)
        playJob?.cancel()
        nextPrefetchJob?.cancel()
        sleepJob?.cancel()
        crossfadePendingId = null
        sendCrossfadeCommand(PlaybackService.ACTION_CANCEL_CROSSFADE)
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }

    private companion object {
        /** Remaining song count before the next radio page is loaded. */
        const val RADIO_PREFETCH_AHEAD = 3

        /** A queue up to this size is filled with radio when playback starts. */
        const val RADIO_INITIAL_QUEUE_MAX = 60

        /** Minimum delay before retrying after radio fails to load. */
        const val RADIO_RETRY_DELAY_MS = 30_000L

        /** Position save interval while a song is playing. */
        const val QUEUE_SAVE_INTERVAL_MS = 20_000L

        /** Minimum position change before the snapshot is rewritten. */
        const val POSITION_SAVE_STEP_MS = 5_000L

        /** Song limit in the snapshot so the queue file stays small. */
        const val QUEUE_SNAPSHOT_MAX_SONGS = 200

        /** Number of songs before the current position kept for context. */
        const val QUEUE_SNAPSHOT_CONTEXT_BEFORE = 20

        /** How early the next queue entry is queued for gapless playback. */
        const val NEXT_PREFETCH_BEFORE_END_MS = 20_000L

        /** How early the incoming track is prepared in the second player. */
        const val CROSSFADE_PREPARE_BEFORE_END_MS = 30_000L

        /** When the volume ramp starts before the current song ends. */
        const val CROSSFADE_START_BEFORE_END_MS = 6_000L

        /** Minimum duration before a track change counts as a skip. */
        const val SKIP_MIN_MS = 30_000L

        /** Minimum duration fraction before a track change counts as a skip. */
        const val SKIP_RATIO = 0.30
    }
}
