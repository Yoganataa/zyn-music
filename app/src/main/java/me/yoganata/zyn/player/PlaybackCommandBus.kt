package me.yoganata.zyn.player

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Process-wide channel from the media notification to the queue that lives in
 * [me.yoganata.zyn.ui.PlaybackCoordinator]. The service and the UI share one
 * process, so a bus avoids teaching the session player about the app queue.
 */
object PlaybackCommandBus {

    enum class Command { NEXT, PREVIOUS, TOGGLE_FAVORITE, CYCLE_REPEAT }

    private val _commands = MutableSharedFlow<Command>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val commands: SharedFlow<Command> = _commands.asSharedFlow()

    fun send(command: Command) {
        _commands.tryEmit(command)
    }
}
