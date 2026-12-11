package me.yoganata.zyn.player

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import me.yoganata.zyn.data.model.Song

/**
 * Process-wide channel from the media notification to the queue that lives in
 * [me.yoganata.zyn.ui.PlaybackCoordinator]. The service and the UI share one
 * process, so a bus avoids teaching the session player about the app queue.
 * With no collector the service falls back to the session player, which keeps
 * play/pause and previous alive after the activity is gone.
 */
object PlaybackCommandBus {

    enum class Command { NEXT, PREVIOUS, TOGGLE_FAVORITE, CYCLE_REPEAT }

    /** Android Auto asked to play [songs] starting at [startIndex]. */
    data class PlayRequest(val songs: List<Song>, val startIndex: Int, val sourceLabel: String?)

    private val _commands = MutableSharedFlow<Command>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val commands: SharedFlow<Command> = _commands.asSharedFlow()

    /** Returns false when no UI is collecting, so the service can fall back. */
    fun send(command: Command): Boolean {
        if (_commands.subscriptionCount.value == 0) return false
        return _commands.tryEmit(command)
    }

    private val _playRequests = MutableSharedFlow<PlayRequest>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** Android Auto playback requests, owned by the same queue as the UI. */
    val playRequests: SharedFlow<PlayRequest> = _playRequests.asSharedFlow()

    /** True when a UI collector can start the requested queue. */
    fun sendPlayRequest(request: PlayRequest): Boolean {
        if (_playRequests.subscriptionCount.value == 0) return false
        return _playRequests.tryEmit(request)
    }
}
