package me.yoganata.zyn.player

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.widget.PlaybackWidgetProvider
import java.util.Locale

/**
 * Background audio playback service based on Media3 [MediaLibraryService].
 *
 * The library half serves Android Auto and other media browsers from the
 * local Room tables; the session half keeps the existing queue, notification,
 * and crossfade behaviour. Uses [DefaultLoadControl] with a 15–30 second
 * buffer so playback stays stable with the screen off without wasting RAM on
 * Android 7–10 devices. Audio offload is enabled through
 * [TrackSelectionParameters] so the device DSP decodes AAC/MP3 while the
 * screen is off; ExoPlayer falls back to software decoding when the format
 * or device does not support it.
 *
 * The default gapless transition keeps one player. The optional crossfade
 * prepares a second player only when the user selects it, overlaps the two
 * songs for a few seconds, then promotes the incoming player to the session.
 * During a crossfade both players use PCM instead of offload: some devices
 * cannot open a second offloaded AudioTrack. Audio focus is managed by the
 * service because two ExoPlayers with automatic focus handling would pause
 * each other during the overlap.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibraryService.MediaLibrarySession? = null
    private var mediaLibrary: MediaLibrary? = null
    private lateinit var primaryPlayer: ExoPlayer
    private var secondaryPlayer: ExoPlayer? = null
    private lateinit var sessionPlayer: SwappablePlayer
    private lateinit var audioFocus: PlaybackAudioFocus
    private lateinit var audioAttributes: AudioAttributes

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var crossfadeJob: Job? = null
    private var crossfadePrepared = false
    private var crossfadeActive = false
    private var duckFactor = 1f
    private var pausedByFocus = false
    private var notificationFavorite = false
    private var notificationRepeat = RepeatOption.OFF
    private var skipSilenceEnabled = false

    /** PCM watcher shared by both players; reports confirmed silent passages. */
    private val silenceDetector = SilenceDetectorAudioProcessor()

    /** Generations the detector flagged; the service confirms and seeks. */
    private val silenceCandidates = Channel<Long>(Channel.CONFLATED)

    private var silenceJob: Job? = null

    /** Keeps the notification labels in the language picked in Settings. */
    override fun attachBaseContext(newBase: Context) {
        val language = AppPreferences(newBase).appLanguage
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(Locale.forLanguageTag(language.code))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate() {
        super.onCreate()

        audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        audioFocus = PlaybackAudioFocus(this) { handleAudioFocusChange(it) }
        skipSilenceEnabled = AppPreferences(this).skipSilenceEnabled
        silenceDetector.enabled = skipSilenceEnabled
        silenceDetector.onSilenceConfirmed = { generation ->
            silenceCandidates.trySend(generation)
        }
        silenceJob = scope.launch { watchForSilence() }
        primaryPlayer = createPlayer(audioAttributes)
        sessionPlayer = SwappablePlayer(primaryPlayer)

        mediaLibrary = MediaLibrary(this)
        mediaSession = MediaLibraryService.MediaLibrarySession.Builder(
            this,
            sessionPlayer,
            SessionCallback()
        ).build()
        applyNotificationButtons()
        sessionPlayer.addListener(widgetListener)
        PlaybackWidgetProvider.refresh(this, sessionPlayer)
    }

    /** Keeps the home screen widget on the same song and play state as the session. */
    private val widgetListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            PlaybackWidgetProvider.refresh(this@PlaybackService, sessionPlayer)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            PlaybackWidgetProvider.refresh(this@PlaybackService, sessionPlayer)
        }

        override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
            PlaybackWidgetProvider.refresh(this@PlaybackService, sessionPlayer)
        }
    }

    /** Rebuilds the notification buttons with the current favorite and repeat state. */
    private fun applyNotificationButtons() {
        mediaSession?.setMediaButtonPreferences(
            PlaybackNotificationButtons.build(this, notificationFavorite, notificationRepeat)
        )
        triggerNotificationUpdate()
    }

    /**
     * Creates the spare player only when a crossfade actually needs it. It is
     * always PCM: some devices cannot open a second offloaded AudioTrack, and
     * the overlap already needs a second decoder.
     */
    private fun ensureSecondaryPlayer(): ExoPlayer =
        secondaryPlayer ?: createPlayer(audioAttributes, offload = false)
            .also { secondaryPlayer = it }

    private fun createPlayer(
        audioAttributes: AudioAttributes,
        offload: Boolean = true
    ): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // Min buffer 15 seconds
                30_000, // Max buffer 30 seconds
                1_500,  // Initial buffer 1.5 seconds
                3_000   // Rebuffer 3 seconds
            )
            .build()

        // Audio offload: let the device DSP decode AAC/MP3 while the screen is off.
        // ExoPlayer falls back to software decoding when unsupported.
        val offloadParameters = TrackSelectionParameters.Builder()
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

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean
            ): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(silenceDetector))
                    .build()
        }

        val player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setRenderersFactory(renderersFactory)
            // Focus is managed by the service so two players can overlap.
            .setAudioAttributes(audioAttributes, false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.trackSelectionParameters = offloadParameters
        player.skipSilenceEnabled = skipSilenceEnabled
        return player
    }

    /**
     * A stable [MediaSession] player that forwards to one of the two ExoPlayer
     * instances. Keeping the wrapper alive means the notification and the
     * controller connection survive a crossfade handoff.
     */
    private inner class SwappablePlayer(player: Player) : ForwardingSimpleBasePlayer(player) {

        fun swapTo(newPlayer: Player) {
            setPlayer(newPlayer)
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            if (playWhenReady) {
                if (!audioFocus.request()) return Futures.immediateVoidFuture()
            } else {
                audioFocus.abandon()
                pausedByFocus = false
                cancelCrossfade()
            }
            return super.handleSetPlayWhenReady(playWhenReady)
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int
        ): ListenableFuture<*> {
            cancelCrossfade()
            return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
        }

        override fun handleSetMediaItems(
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<*> {
            cancelCrossfade()
            return super.handleSetMediaItems(mediaItems, startIndex, startPositionMs)
        }

        override fun handleStop(): ListenableFuture<*> {
            audioFocus.abandon()
            pausedByFocus = false
            cancelCrossfade()
            return super.handleStop()
        }
    }

    private fun handleAudioFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                pausedByFocus = primaryPlayer.playWhenReady || secondaryPlayer?.playWhenReady == true
                cancelCrossfade()
                primaryPlayer.pause()
                secondaryPlayer?.pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckFactor = 0.2f
                applyVolumes()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckFactor = 1f
                applyVolumes()
                if (pausedByFocus) {
                    pausedByFocus = false
                    primaryPlayer.play()
                }
            }
        }
    }

    private fun applyVolumes() {
        if (crossfadeActive) return // The ramp applies the current duck factor.
        primaryPlayer.volume = duckFactor
        secondaryPlayer?.volume = 0f
    }

    private fun prepareCrossfade(item: MediaItem) {
        cancelCrossfade()
        val incoming = ensureSecondaryPlayer()
        incoming.setMediaItem(item)
        incoming.prepare()
        incoming.volume = 0f
        incoming.playWhenReady = false
        crossfadePrepared = true
    }

    private fun startCrossfade(durationMs: Long) {
        if (!crossfadePrepared) return
        val incoming = secondaryPlayer ?: return
        crossfadePrepared = false
        crossfadeActive = true
        incoming.volume = 0f
        incoming.play()

        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            val ready = waitUntilReady(incoming, CROSSFADE_READY_TIMEOUT_MS)
            if (!ready) {
                cancelCrossfade()
                return@launch
            }
            val remaining = (primaryPlayer.duration - primaryPlayer.currentPosition)
                .takeIf { it > 0L }
                ?: durationMs
            val fadeMs = minOf(durationMs, remaining).coerceAtLeast(1_000L)
            val steps = (fadeMs / CROSSFADE_STEP_MS).toInt().coerceAtLeast(1)
            val startedAt = SystemClock.elapsedRealtime()
            for (step in 1..steps) {
                val (outgoingGain, incomingGain) = CrossfadeCurve.gains(step.toFloat() / steps)
                primaryPlayer.volume = outgoingGain * duckFactor
                incoming.volume = incomingGain * duckFactor
                val target = startedAt + step * CROSSFADE_STEP_MS
                val waitMs = target - SystemClock.elapsedRealtime()
                if (waitMs > 0L) delay(waitMs)
            }
            finishCrossfade()
        }
    }

    private suspend fun waitUntilReady(player: Player, timeoutMs: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (player.playerError != null) return false
            if (player.playbackState == Player.STATE_READY) return true
            delay(50L)
        }
        return player.playbackState == Player.STATE_READY
    }

    private fun finishCrossfade() {
        if (!crossfadeActive) return
        crossfadeActive = false
        crossfadePrepared = false
        crossfadeJob = null

        val incoming = secondaryPlayer ?: return
        primaryPlayer.pause()
        primaryPlayer.volume = 0f
        val outgoing = primaryPlayer
        sessionPlayer.swapTo(incoming)
        primaryPlayer = incoming
        secondaryPlayer = null

        outgoing.stop()
        outgoing.clearMediaItems()
        outgoing.release()
        primaryPlayer.volume = duckFactor
        primaryPlayer.playWhenReady = true
    }

    private fun cancelCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        val wasActive = crossfadeActive
        crossfadeActive = false
        crossfadePrepared = false
        secondaryPlayer?.let { incoming ->
            incoming.pause()
            incoming.stop()
            incoming.clearMediaItems()
            incoming.release()
        }
        secondaryPlayer = null
        if (wasActive) primaryPlayer.volume = duckFactor
    }

    private inner class SessionCallback : MediaLibraryService.MediaLibrarySession.Callback {

        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val base = if (controller.isTrusted) {
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
            } else {
                MediaSession.ConnectionResult.DEFAULT_UNTRUSTED_SESSION_COMMANDS
            }
            val commands = base.buildUpon()
                .add(SessionCommand(ACTION_PREPARE_CROSSFADE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_START_CROSSFADE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_CANCEL_CROSSFADE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_PREVIOUS, Bundle.EMPTY))
                .add(SessionCommand(ACTION_NEXT, Bundle.EMPTY))
                .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY))
                .add(SessionCommand(ACTION_UPDATE_NOTIFICATION, Bundle.EMPTY))
                .add(SessionCommand(ACTION_SKIP_SILENCE, Bundle.EMPTY))
                .build()
            val result = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(commands)
                .build()
            return Futures.immediateFuture(result)
        }

        override fun onGetLibraryRoot(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val library = mediaLibrary ?: return Futures.immediateFuture(
                LibraryResult.ofError(SessionError.ERROR_UNKNOWN, params)
            )
            return Futures.immediateFuture(
                LibraryResult.ofItem(library.rootItem, params)
            )
        }

        @Suppress("TooGenericExceptionCaught")
        override fun onGetChildren(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> =
            libraryFuture {
                val library = mediaLibrary ?: return@libraryFuture ioError(params)
                try {
                    val items = library.children(parentId, page, pageSize)
                    LibraryResult.ofItemList(
                        com.google.common.collect.ImmutableList.copyOf(items),
                        params
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("Zyn", "Auto children failed", e)
                    ioError(params)
                }
            }

        @Suppress("TooGenericExceptionCaught")
        override fun onGetItem(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> =
            libraryFuture {
                val library = mediaLibrary ?: return@libraryFuture ioError<MediaItem>(null)
                try {
                    val item = library.item(mediaId)
                    if (item == null) {
                        LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, null)
                    } else {
                        LibraryResult.ofItem(item, null)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("Zyn", "Auto item failed", e)
                    ioError<MediaItem>(null)
                }
            }

        @Suppress("TooGenericExceptionCaught")
        override fun onSearch(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> =
            libraryFuture {
                val library = mediaLibrary ?: return@libraryFuture ioError<Void>(params)
                try {
                    val count = library.search(query, 0, Int.MAX_VALUE).size
                    session.notifySearchResultChanged(browser, query, count, params)
                    LibraryResult.ofVoid(params)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("Zyn", "Auto search failed", e)
                    ioError<Void>(params)
                }
            }

        @Suppress("TooGenericExceptionCaught")
        override fun onGetSearchResult(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?
        ): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> =
            libraryFuture {
                val library = mediaLibrary ?: return@libraryFuture ioError(params)
                try {
                    val items = library.search(query, page, pageSize)
                    LibraryResult.ofItemList(
                        com.google.common.collect.ImmutableList.copyOf(items),
                        params
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("Zyn", "Auto search results failed", e)
                    ioError(params)
                }
            }

        override fun onSetMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            // Our own controller already resolved real URIs; never intercept it.
            if (controller.packageName == packageName) {
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
                )
            }
            return libraryFuture {
                val library = mediaLibrary ?: throw CancellationException()
                val firstId = mediaItems.firstOrNull()?.mediaId
                    ?: throw CancellationException()
                val request = library.resolveForPlayback(firstId)
                    ?: throw CancellationException()
                if (PlaybackCommandBus.sendPlayRequest(request)) {
                    // The coordinator owns the queue and resolves real URIs
                    // itself; keep the controller's resolved items so the
                    // session player loads the same queue the UI started.
                    MediaSession.MediaItemsWithStartPosition(
                        mediaItems,
                        startIndex.coerceIn(mediaItems.indices),
                        startPositionMs
                    )
                } else {
                    // No UI collector: play the one resolved song on this player.
                    val fallback = library.item(firstId)
                        ?: throw CancellationException()
                    MediaSession.MediaItemsWithStartPosition(
                        listOf(fallback),
                        0,
                        startPositionMs
                    )
                }
            }
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_PREPARE_CROSSFADE -> {
                    val bundle = args.getBundle(EXTRA_MEDIA_ITEM)
                    if (bundle != null) prepareCrossfade(MediaItem.fromBundle(bundle))
                }
                ACTION_START_CROSSFADE -> startCrossfade(
                    args.getLong(EXTRA_DURATION_MS, DEFAULT_CROSSFADE_MS)
                )
                ACTION_CANCEL_CROSSFADE -> cancelCrossfade()
                ACTION_PREVIOUS -> dispatch(PlaybackCommandBus.Command.PREVIOUS)
                ACTION_NEXT -> dispatch(PlaybackCommandBus.Command.NEXT)
                ACTION_TOGGLE_FAVORITE -> dispatch(PlaybackCommandBus.Command.TOGGLE_FAVORITE)
                ACTION_CYCLE_REPEAT -> dispatch(PlaybackCommandBus.Command.CYCLE_REPEAT)
                ACTION_UPDATE_NOTIFICATION -> {
                    notificationFavorite = args.getBoolean(
                        EXTRA_NOTIFICATION_FAVORITE,
                        notificationFavorite
                    )
                    notificationRepeat = RepeatOption.entries.getOrElse(
                        args.getInt(EXTRA_NOTIFICATION_REPEAT, notificationRepeat.ordinal)
                    ) { RepeatOption.OFF }
                    applyNotificationButtons()
                }
                ACTION_SKIP_SILENCE -> {
                    skipSilenceEnabled = args.getBoolean(
                        EXTRA_SKIP_SILENCE,
                        skipSilenceEnabled
                    )
                    primaryPlayer.skipSilenceEnabled = skipSilenceEnabled
                    secondaryPlayer?.skipSilenceEnabled = skipSilenceEnabled
                    silenceDetector.enabled = skipSilenceEnabled
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    /**
     * Confirms flagged silent passages and seeks past them. A passage is only
     * skipped when it is still confirmed after a short delay, so a quiet
     * musical break that resumes is left alone. Runs on the session player,
     * which is the same player the controller sees.
     */
    private suspend fun watchForSilence() {
        for (generation in silenceCandidates) {
            if (!skipSilenceEnabled) continue
            val player = sessionPlayer
            if (!player.isPlaying) continue
            if (!silenceDetector.isStillSilent(generation)) continue
            val mediaItemId = player.currentMediaItem?.mediaId
            delay(SILENCE_CONFIRM_DELAY_MS)
            if (!skipSilenceEnabled) continue
            if (!player.isPlaying) continue
            if (player.currentMediaItem?.mediaId != mediaItemId) continue
            if (!silenceDetector.isStillSilent(generation)) continue
            val target = instantSilenceSeekTarget(player.currentPosition, player.duration)
                ?: continue
            silenceDetector.resetTracking()
            player.seekTo(target)
        }
    }

    /**
     * Runs [block] on the service scope and completes a [SettableFuture] with
     * its result, so library callbacks stay one-liners without a coroutines
     * future bridge on the classpath. The broad catch is deliberate: any
     * library read failure completes the future exceptionally instead of
     * hanging the car browser.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun <T> libraryFuture(
        block: suspend () -> T
    ): ListenableFuture<T> {
        val future = com.google.common.util.concurrent.SettableFuture.create<T>()
        scope.launch {
            try {
                future.set(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Zyn", "Auto library call failed", e)
                future.setException(e)
            }
        }
        return future
    }

    /** IO failure result for Auto browsing; keeps the car UI usable. */
    private fun <T : Any> ioError(
        params: MediaLibraryService.LibraryParams?
    ): LibraryResult<T> =
        LibraryResult.ofError<T>(SessionError.ERROR_IO, params)

    /**
     * Sends a notification command to the UI queue. Without a collector (the
     * activity was removed but playback continues) previous still restarts the
     * current item on the session player; the other commands need the queue.
     */
    private fun dispatch(command: PlaybackCommandBus.Command) {
        if (PlaybackCommandBus.send(command)) return
        when (command) {
            PlaybackCommandBus.Command.PREVIOUS -> mediaSession?.player?.seekTo(0L)
            PlaybackCommandBus.Command.NEXT -> mediaSession?.player?.seekToNextMediaItem()
            else -> Unit
        }
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo
    ): MediaLibraryService.MediaLibrarySession? = mediaSession

    /**
     * Widget transport arrives as a service intent because a broadcast receiver
     * may not bind a controller. Playback runs inside this service, so the
     * command lands on the same player and queue the notification uses.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                val player = mediaSession?.player
                if (player != null && player.mediaItemCount > 0) {
                    if (player.isPlaying) player.pause() else player.play()
                }
            }
            ACTION_WIDGET_NEXT -> dispatch(PlaybackCommandBus.Command.NEXT)
            ACTION_WIDGET_PREVIOUS -> dispatch(PlaybackCommandBus.Command.PREVIOUS)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        if (::sessionPlayer.isInitialized) sessionPlayer.removeListener(widgetListener)
        silenceJob?.cancel()
        crossfadeJob?.cancel()
        mediaSession?.release()
        mediaLibrary?.close()
        mediaSession = null
        if (::primaryPlayer.isInitialized) primaryPlayer.release()
        secondaryPlayer?.release()
        secondaryPlayer = null
        if (::audioFocus.isInitialized) audioFocus.abandon()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Prepares the incoming track in the second ExoPlayer. */
        const val ACTION_PREPARE_CROSSFADE = "me.yoganata.zyn.CROSSFADE_PREPARE"

        /** Starts the volume ramp. */
        const val ACTION_START_CROSSFADE = "me.yoganata.zyn.CROSSFADE_START"

        /** Drops a prepared or running crossfade. */
        const val ACTION_CANCEL_CROSSFADE = "me.yoganata.zyn.CROSSFADE_CANCEL"

        /** Notification transport and state actions. */
        const val ACTION_PREVIOUS = "me.yoganata.zyn.NOTIFICATION_PREVIOUS"
        const val ACTION_NEXT = "me.yoganata.zyn.NOTIFICATION_NEXT"
        const val ACTION_TOGGLE_FAVORITE = "me.yoganata.zyn.NOTIFICATION_FAVORITE"
        const val ACTION_CYCLE_REPEAT = "me.yoganata.zyn.NOTIFICATION_REPEAT"
        const val ACTION_UPDATE_NOTIFICATION = "me.yoganata.zyn.NOTIFICATION_STATE"

        /** Home screen widget transport, delivered to the service. */
        const val ACTION_WIDGET_PLAY_PAUSE = "me.yoganata.zyn.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "me.yoganata.zyn.WIDGET_NEXT"
        const val ACTION_WIDGET_PREVIOUS = "me.yoganata.zyn.WIDGET_PREVIOUS"

        const val EXTRA_NOTIFICATION_FAVORITE = "notification_favorite"
        const val EXTRA_NOTIFICATION_REPEAT = "notification_repeat"

        /** Pushes the skip-silence switch from the UI to the service. */
        const val ACTION_SKIP_SILENCE = "me.yoganata.zyn.SKIP_SILENCE"
        const val EXTRA_SKIP_SILENCE = "skip_silence_enabled"

        const val EXTRA_MEDIA_ITEM = "media_item"
        const val EXTRA_DURATION_MS = "duration_ms"
        const val DEFAULT_CROSSFADE_MS = 6_000L

        private const val CROSSFADE_STEP_MS = 100L
        private const val CROSSFADE_READY_TIMEOUT_MS = 2_000L
        private const val SILENCE_CONFIRM_DELAY_MS = 200L
    }
}
