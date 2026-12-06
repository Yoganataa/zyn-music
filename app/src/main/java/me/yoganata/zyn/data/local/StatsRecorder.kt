package me.yoganata.zyn.data.local

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.model.Song

/**
 * Playback stats writer processed sequentially through one channel.
 *
 * Playback can switch tracks very quickly (especially on slow devices), so
 * start/progress/result events must not overwrite each other. One consumer on
 * [Dispatchers.IO] processes every event so ordering stays consistent without
 * blocking the main thread.
 */
class StatsRecorder(
    private val dao: SongStatsDao,
    scope: CoroutineScope
) {

    private sealed interface Event {
        data class Start(
            val song: Song,
            val source: String?,
            val explicit: Boolean,
            val now: Long
        ) : Event
        data class Progress(val videoId: String, val deltaMs: Long) : Event
        data class Result(val videoId: String, val completed: Boolean, val skipped: Boolean) : Event
        data class Clear(val ack: CompletableDeferred<Unit>) : Event
    }

    private val channel = Channel<Event>(Channel.UNLIMITED)

    init {
        scope.launch(Dispatchers.IO) {
            for (event in channel) {
                try {
                    handle(event)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Stats are best-effort; never disturb playback.
                    Log.w("Zyn", "Stats write failed", e)
                }
            }
        }
    }

    /**
     * Records that [song] started playing. [explicit] is false for radio
     * autoplay so recommendation seeds never come from the radio chain.
     */
    fun start(
        song: Song,
        source: String?,
        explicit: Boolean,
        now: Long = System.currentTimeMillis()
    ) {
        channel.trySend(Event.Start(song, source, explicit, now))
    }

    /** Adds actual listening time (a delta, not an absolute position). */
    fun progress(videoId: String, deltaMs: Long) {
        if (deltaMs > 0L) channel.trySend(Event.Progress(videoId, deltaMs))
    }

    /** Records the final result of one playback session. */
    fun result(videoId: String, completed: Boolean, skipped: Boolean) {
        if (!completed && !skipped) return
        channel.trySend(Event.Result(videoId, completed, skipped))
    }

    /** Clears all statistics and waits until previous events finish. */
    suspend fun clear() {
        val ack = CompletableDeferred<Unit>()
        channel.send(Event.Clear(ack))
        ack.await()
    }

    private suspend fun handle(event: Event) {
        when (event) {
            is Event.Start -> recordStart(event)
            is Event.Progress -> dao.addPlayedTime(event.videoId, event.deltaMs)
            is Event.Result -> dao.addResult(event.videoId, event.completed, event.skipped)
            is Event.Clear -> {
                try {
                    dao.clear()
                } finally {
                    event.ack.complete(Unit)
                }
            }
        }
    }

    private suspend fun recordStart(event: Event.Start) {
        val song = event.song
        dao.upsert(
            song.toStatsEntity(
                now = event.now,
                source = event.source,
                existing = dao.get(song.videoId),
                explicit = event.explicit
            )
        )
    }
}
