package me.yoganata.zyn.player

/**
 * Tracks the songs that were actually played, in order, with a cursor for
 * Previous/Next. Pure JVM so the navigation rules stay testable.
 *
 * Media3 keeps this information in its materialized shuffle order. Zyn owns
 * its queue outside the player, so it keeps the same information in video ids.
 */
class PlaybackHistory(private val maxEntries: Int = 100) {

    private val entries = ArrayList<String>()
    private var cursor = -1

    /** The song currently at the history cursor. */
    fun currentId(): String? = entries.getOrNull(cursor)

    /** Starts a new listening session at [currentId]. */
    fun reset(currentId: String?) {
        entries.clear()
        cursor = -1
        if (!currentId.isNullOrBlank()) {
            entries.add(currentId)
            cursor = 0
        }
    }

    /** Records a new song and drops any forward history. */
    fun record(currentId: String) {
        if (currentId.isBlank()) return
        if (entries.getOrNull(cursor) == currentId) return
        if (cursor < entries.lastIndex) {
            entries.subList(cursor + 1, entries.size).clear()
        }
        entries.add(currentId)
        cursor = entries.lastIndex
        trimToLimit()
    }

    /**
     * Moves the cursor one song back. [exists] filters ids that were removed
     * from the queue; [currentId] is the song playing now.
     */
    fun back(currentId: String?, exists: (String) -> Boolean): String? {
        val index = backIndex(currentId, exists) ?: return null
        cursor = index
        return entries[index]
    }

    /**
     * The song before the cursor without moving it. Navigation peeks first so
     * prefetching the next track cannot change what Previous resolves to.
     */
    fun peekBack(currentId: String?, exists: (String) -> Boolean): String? {
        val index = backIndex(currentId, exists) ?: return null
        return entries[index]
    }

    private fun backIndex(currentId: String?, exists: (String) -> Boolean): Int? {
        if (entries.isEmpty()) return null
        var index = if (entries.getOrNull(cursor) == currentId) {
            cursor - 1
        } else {
            val known = currentId?.let { id -> entries.indexOfLast { it == id } } ?: -1
            if (known >= 0) known - 1 else cursor - 1
        }
        while (index >= 0) {
            val id = entries[index]
            if (id != currentId && exists(id)) return index
            index -= 1
        }
        return null
    }

    /**
     * Moves the cursor one song forward. Returns `null` when there is no
     * forward history, so the caller can pick a new song.
     */
    fun forward(currentId: String?, exists: (String) -> Boolean): String? {
        val index = forwardIndex(currentId, exists) ?: return null
        cursor = index
        return entries[index]
    }

    /** The song after the cursor without moving it. */
    fun peekForward(currentId: String?, exists: (String) -> Boolean): String? {
        val index = forwardIndex(currentId, exists) ?: return null
        return entries[index]
    }

    private fun forwardIndex(currentId: String?, exists: (String) -> Boolean): Int? {
        if (entries.isEmpty()) return null
        var index = if (entries.getOrNull(cursor) == currentId) {
            cursor + 1
        } else {
            val known = currentId?.let { id -> entries.indexOfFirst { it == id } } ?: -1
            if (known >= 0) known + 1 else cursor + 1
        }
        while (index <= entries.lastIndex) {
            val id = entries[index]
            if (id != currentId && exists(id)) return index
            index += 1
        }
        return null
    }

    /**
     * Moves the cursor to [currentId] when the user taps a queue row that is
     * already in the history. Returns false when the song is not in history.
     */
    fun moveTo(currentId: String): Boolean {
        var best = -1
        var bestDistance = Int.MAX_VALUE
        entries.forEachIndexed { index, id ->
            if (id != currentId) return@forEachIndexed
            val distance = kotlin.math.abs(index - cursor)
            if (distance < bestDistance || (distance == bestDistance && index > best)) {
                best = index
                bestDistance = distance
            }
        }
        if (best < 0) return false
        cursor = best
        return true
    }

    /** Songs before the cursor, i.e. the History section. */
    fun beforeCurrent(): List<String> =
        if (cursor <= 0) emptyList() else entries.subList(0, cursor).toList()

    /** All entries, used by the queue snapshot. */
    fun ids(): List<String> = entries.toList()

    /** Restores the saved played history and puts [currentId] at the cursor. */
    fun restore(playedIds: List<String>, currentId: String?) {
        entries.clear()
        playedIds
            .filter { it.isNotBlank() && it != currentId }
            .forEach { entries.add(it) }
        if (!currentId.isNullOrBlank()) entries.add(currentId)
        cursor = entries.lastIndex
        trimToLimit()
    }

    private fun trimToLimit() {
        while (entries.size > maxEntries) {
            entries.removeAt(0)
            if (cursor > 0) cursor -= 1
        }
    }
}
