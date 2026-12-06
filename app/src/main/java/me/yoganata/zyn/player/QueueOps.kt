package me.yoganata.zyn.player

import me.yoganata.zyn.data.model.Song

/**
 * Origin of a queue entry. Used to group "Up Next" (user-added songs) and
 * "Radio" (automatic recommendations).
 */
enum class QueueOrigin {
    /** Song from a list the user played (playlist, search, Home). */
    USER,

    /** Song chosen with "Play next". */
    PLAY_NEXT,

    /** Song added automatically by YouTube Music radio. */
    RADIO
}

/** Queue operation result that always keeps `queue` and `origins` the same length. */
data class QueueMutation(
    val queue: List<Song>,
    val origins: List<QueueOrigin>,
    val currentIndex: Int
)

/** Snapshot before removal, used by the "Undo" action. */
data class QueueRemoval(
    val queue: List<Song>,
    val origins: List<QueueOrigin>,
    val currentIndex: Int
)

/** Queue sections for the "Up Next" tab. */
data class QueueSections(
    val played: List<Int>,
    val current: Int?,
    val userQueue: List<Int>,
    val radio: List<Int>
)

/**
 * Pure queue operations with no Android dependency so they can be tested on the JVM.
 *
 * The model is intentionally simple: a [Song] list and a parallel [QueueOrigin]
 * list. There are no duplicate `videoId` values; an existing song is skipped or
 * moved, matching the behavior of the previous Zyn player.
 */
object QueueOps {

    /** Ensures the origin list is always as long as the queue. */
    fun normalizeOrigins(queueSize: Int, origins: List<QueueOrigin>): List<QueueOrigin> {
        if (origins.size == queueSize) return origins
        return List(queueSize) { index ->
            origins.getOrElse(index) { QueueOrigin.USER }
        }
    }

    /**
     * Inserts [song] right after the current song.
     * If the song is already queued, it is moved to that position.
     */
    fun playNext(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        song: Song
    ): QueueMutation {
        val safeOrigins = normalizeOrigins(queue.size, origins)
        if (queue.isEmpty()) {
            return QueueMutation(listOf(song), listOf(QueueOrigin.PLAY_NEXT), 0)
        }
        val current = currentIndex.coerceIn(0, queue.lastIndex)
        val existing = queue.indexOfFirst { it.videoId == song.videoId }
        if (existing == current) {
            return QueueMutation(queue, safeOrigins, current)
        }

        val workingQueue = queue.toMutableList()
        val workingOrigins = safeOrigins.toMutableList()
        var adjustedCurrent = current
        if (existing >= 0) {
            workingQueue.removeAt(existing)
            workingOrigins.removeAt(existing)
            if (existing < current) adjustedCurrent -= 1
        }
        val insertAt = (adjustedCurrent + 1).coerceIn(0, workingQueue.size)
        workingQueue.add(insertAt, song)
        workingOrigins.add(insertAt, QueueOrigin.PLAY_NEXT)
        return QueueMutation(workingQueue, workingOrigins, adjustedCurrent)
    }

    /**
     * Adds [song] to the end of the user queue block, before radio songs.
     * If there is no user queue yet, the song is inserted after the active song.
     */
    fun addToQueue(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        song: Song
    ): QueueMutation {
        val safeOrigins = normalizeOrigins(queue.size, origins)
        if (queue.isEmpty()) {
            return QueueMutation(listOf(song), listOf(QueueOrigin.USER), 0)
        }
        if (queue.any { it.videoId == song.videoId }) {
            return QueueMutation(queue, safeOrigins, currentIndex.coerceIn(0, queue.lastIndex))
        }
        val current = currentIndex.coerceIn(0, queue.lastIndex)
        val lastUserIndex = queue.indices.lastOrNull { safeOrigins[it] != QueueOrigin.RADIO }
        val insertAt = when {
            lastUserIndex != null -> (lastUserIndex + 1).coerceIn(0, queue.size)
            else -> (current + 1).coerceIn(0, queue.size)
        }
        val workingQueue = queue.toMutableList().apply { add(insertAt, song) }
        val workingOrigins = safeOrigins.toMutableList().apply { add(insertAt, QueueOrigin.USER) }
        val newCurrent = if (insertAt <= current) current + 1 else current
        return QueueMutation(workingQueue, workingOrigins, newCurrent)
    }

    /**
     * Removes entries at [indices], except the current song.
     * Returns `null` when nothing can be removed.
     */
    fun remove(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        indices: Collection<Int>
    ): Pair<QueueMutation, QueueRemoval>? {
        if (queue.isEmpty()) return null
        val safeOrigins = normalizeOrigins(queue.size, origins)
        val current = currentIndex.coerceIn(0, queue.lastIndex)
        val removeSet = indices
            .filter { it in queue.indices && it != current }
            .toSet()
        if (removeSet.isEmpty()) return null

        val removal = QueueRemoval(queue, safeOrigins, current)
        val workingQueue = queue.filterIndexed { index, _ -> index !in removeSet }
        val workingOrigins = safeOrigins.filterIndexed { index, _ -> index !in removeSet }
        val removedBeforeCurrent = removeSet.count { it < current }
        val newCurrent = (current - removedBeforeCurrent).coerceIn(0, workingQueue.lastIndex)
        return QueueMutation(workingQueue, workingOrigins, newCurrent) to removal
    }

    /** Restores the queue to the state before [removal]. */
    fun restore(removal: QueueRemoval): QueueMutation = QueueMutation(
        queue = removal.queue,
        origins = removal.origins,
        currentIndex = removal.currentIndex.coerceIn(0, removal.queue.lastIndex)
    )

    /**
     * Moves one entry. The active song index is adjusted so the current song
     * does not change.
     */
    fun move(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        from: Int,
        to: Int
    ): QueueMutation? {
        if (from !in queue.indices || to !in queue.indices || from == to) return null
        val safeOrigins = normalizeOrigins(queue.size, origins)
        val current = currentIndex.coerceIn(0, queue.lastIndex)
        val workingQueue = queue.toMutableList()
        val workingOrigins = safeOrigins.toMutableList()
        val movedSong = workingQueue.removeAt(from)
        val movedOrigin = workingOrigins.removeAt(from)
        workingQueue.add(to, movedSong)
        workingOrigins.add(to, movedOrigin)
        val newCurrent = when {
            current == from -> to
            from < current && to >= current -> current - 1
            from > current && to <= current -> current + 1
            else -> current
        }
        return QueueMutation(workingQueue, workingOrigins, newCurrent)
    }

    /**
     * Removes radio entries after [fromIndex] so a new explicit song does not
     * inherit the previous song's radio chain. Explicit songs after it stay.
     */
    fun trimRadioAfter(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        fromIndex: Int
    ): QueueMutation {
        val current = fromIndex.coerceIn(0, maxOf(queue.lastIndex, 0))
        val safeOrigins = normalizeOrigins(queue.size, origins)
        if (queue.isEmpty()) return QueueMutation(queue, safeOrigins, current)
        val keep = queue.indices.filter { index ->
            index <= current || safeOrigins[index] != QueueOrigin.RADIO
        }
        if (keep.size == queue.size) return QueueMutation(queue, safeOrigins, current)
        return QueueMutation(
            queue = keep.map { queue[it] },
            origins = keep.map { safeOrigins[it] },
            currentIndex = current
        )
    }

    /** Groups the queue for the "Up Next" tab. */
    fun sections(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int
    ): QueueSections {
        if (queue.isEmpty()) return QueueSections(emptyList(), null, emptyList(), emptyList())
        val safeOrigins = normalizeOrigins(queue.size, origins)
        val current = currentIndex.takeIf { it in queue.indices }
        val played = if (current != null) (0 until current).toList() else emptyList()
        val after = if (current != null) {
            (current + 1 until queue.size).toList()
        } else {
            queue.indices.toList()
        }
        return QueueSections(
            played = played,
            current = current,
            userQueue = after.filter { safeOrigins[it] != QueueOrigin.RADIO },
            radio = after.filter { safeOrigins[it] == QueueOrigin.RADIO }
        )
    }
}
