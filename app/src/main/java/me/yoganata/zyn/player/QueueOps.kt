package me.yoganata.zyn.player

import me.yoganata.zyn.data.model.Song
import kotlin.random.Random

/**
 * Origin of a queue entry. Used to group "Up Next" (user-added songs) and
 * "Radio" (automatic recommendations).
 */
enum class QueueOrigin {
    /** Song from a list the user played (playlist, search, Home). */
    USER,

    /** Song chosen with "Play next". */
    PLAY_NEXT,

    /** Song added with "Add to queue". */
    MANUAL,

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
    val current: Int?,
    val manualQueue: List<Int>,
    val continueQueue: List<Int>,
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

    /** True for songs added manually with Play next or Add to queue. */
    fun isManual(origin: QueueOrigin): Boolean =
        origin == QueueOrigin.PLAY_NEXT || origin == QueueOrigin.MANUAL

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
     * Adds [song] to the manual block after the current song, before the
     * source queue and radio songs. Play next and Add to queue share the
     * "Next in Queue" section.
     */
    fun addToQueue(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        song: Song
    ): QueueMutation {
        val safeOrigins = normalizeOrigins(queue.size, origins)
        if (queue.isEmpty()) {
            return QueueMutation(listOf(song), listOf(QueueOrigin.MANUAL), 0)
        }
        if (queue.any { it.videoId == song.videoId }) {
            return QueueMutation(queue, safeOrigins, currentIndex.coerceIn(0, queue.lastIndex))
        }
        val current = currentIndex.coerceIn(0, queue.lastIndex)
        var insertAt = (current + 1).coerceIn(0, queue.size)
        while (insertAt < queue.size && isManual(safeOrigins[insertAt])) {
            insertAt += 1
        }
        val workingQueue = queue.toMutableList().apply { add(insertAt, song) }
        val workingOrigins = safeOrigins.toMutableList().apply {
            add(insertAt, QueueOrigin.MANUAL)
        }
        return QueueMutation(workingQueue, workingOrigins, current)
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
        if (queue.isEmpty()) {
            return QueueSections(null, emptyList(), emptyList(), emptyList())
        }
        val safeOrigins = normalizeOrigins(queue.size, origins)
        val current = currentIndex.takeIf { it in queue.indices }
            ?: return QueueSections(null, emptyList(), emptyList(), emptyList())
        val upcoming = (current + 1 until queue.size).toList()
        val manualQueue = upcoming.takeWhile { isManual(safeOrigins[it]) }
        val rest = upcoming.drop(manualQueue.size)
        val continueQueue = rest.takeWhile { safeOrigins[it] != QueueOrigin.RADIO }
        val radio = rest.drop(continueQueue.size)
        return QueueSections(
            current = current,
            manualQueue = manualQueue,
            continueQueue = continueQueue,
            radio = radio
        )
    }

    /**
     * Builds a fresh source queue from a list the user tapped, keeping
     * [song] as the current item. With shuffle on, the tapped song stays first
     * and every other song is shuffled behind it, matching YouTube Music's
     * "start this playlist from here" behavior.
     */
    fun fromList(
        songs: List<Song>,
        song: Song,
        shuffle: Boolean = false,
        random: Random = Random.Default
    ): QueueMutation {
        if (songs.isEmpty()) {
            return QueueMutation(listOf(song), listOf(QueueOrigin.USER), 0)
        }
        val index = songs.indexOfFirst { it.videoId == song.videoId }
        if (index < 0) {
            return QueueMutation(listOf(song), listOf(QueueOrigin.USER), 0)
        }
        val queue = if (shuffle) {
            listOf(song) + songs
                .filter { it.videoId != song.videoId }
                .shuffled(random)
        } else {
            songs
        }
        return QueueMutation(
            queue = queue,
            origins = List(queue.size) { QueueOrigin.USER },
            currentIndex = if (shuffle) 0 else index
        )
    }

    /** A full shuffle for the header "Shuffle" action; the first song is random. */
    fun shuffledOrder(songs: List<Song>, random: Random = Random.Default): List<Song> =
        if (songs.size < 2) songs else songs.shuffled(random)

    /** Video ids of the songs in the Continue Playing block. */
    fun continueIds(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int
    ): List<String> = sections(queue, origins, currentIndex)
        .continueQueue
        .map { queue[it].videoId }

    /**
     * Shuffles only the Continue Playing block once. Manual queue entries and
     * the radio/autoplay tail keep their order.
     */
    fun shuffleContinue(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        random: Random = Random.Default
    ): QueueMutation? {
        val safeOrigins = normalizeOrigins(queue.size, origins)
        val sections = sections(queue, origins, currentIndex)
        val current = sections.current ?: return null
        val indices = sections.continueQueue
        if (indices.size < 2) return null
        var shuffled = indices.shuffled(random)
        if (shuffled == indices) {
            // A shuffle that changes nothing feels broken; rotate instead.
            shuffled = indices.drop(1) + indices.first()
        }
        val newQueue = queue.toMutableList()
        val newOrigins = safeOrigins.toMutableList()
        indices.forEachIndexed { position, target ->
            newQueue[target] = queue[shuffled[position]]
            newOrigins[target] = safeOrigins[shuffled[position]]
        }
        return QueueMutation(newQueue, newOrigins, current)
    }

    /** Restores the saved source order of the Continue Playing block on unshuffle. */
    fun restoreContinueOrder(
        queue: List<Song>,
        origins: List<QueueOrigin>,
        currentIndex: Int,
        baseIds: List<String>
    ): QueueMutation? {
        val safeOrigins = normalizeOrigins(queue.size, origins)
        val sections = sections(queue, origins, currentIndex)
        val current = sections.current ?: return null
        val indices = sections.continueQueue
        if (indices.size < 2 || baseIds.isEmpty()) return null
        val rank = HashMap<String, Int>(baseIds.size)
        baseIds.forEachIndexed { index, id -> rank.putIfAbsent(id, index) }
        val sorted = indices.sortedWith(
            compareBy({ rank[queue[it].videoId] ?: Int.MAX_VALUE }, { it })
        )
        if (sorted == indices) return null
        val newQueue = queue.toMutableList()
        val newOrigins = safeOrigins.toMutableList()
        indices.forEachIndexed { position, target ->
            newQueue[target] = queue[sorted[position]]
            newOrigins[target] = safeOrigins[sorted[position]]
        }
        return QueueMutation(newQueue, newOrigins, current)
    }
}
