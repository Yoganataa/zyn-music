package me.yoganata.zyn.data.local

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
        data class Start(val song: Song, val source: String?, val now: Long) : Event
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
                } catch (_: Exception) {
                    // Stats are best-effort; never disturb playback.
                }
            }
        }
    }

    /** Records that [song] started playing. */
    fun start(song: Song, source: String?, now: Long = System.currentTimeMillis()) {
        channel.trySend(Event.Start(song, source, now))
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
        val existing = dao.get(song.videoId)
        val entity = if (existing != null) {
            existing.copy(
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.thumbnailUrl,
                durationSec = song.durationSec,
                playCount = existing.playCount + 1,
                firstPlayedAt = if (existing.firstPlayedAt > 0L) existing.firstPlayedAt else event.now,
                lastPlayedAt = event.now,
                lastSource = event.source
            )
        } else {
            SongStatsEntity(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.thumbnailUrl,
                durationSec = song.durationSec,
                playCount = 1,
                firstPlayedAt = event.now,
                lastPlayedAt = event.now,
                lastSource = event.source
            )
        }
        dao.upsert(entity)
    }
}
