package me.yoganata.zyn.player

import me.yoganata.zyn.data.model.Song

/**
 * Queue playback repeat mode.
 */
enum class RepeatOption { OFF, ALL, ONE }

/**
 * Pure queue navigation logic with no Android SDK dependency, so it is easy to test on the JVM.
 */
object QueueNavigator {

    /**
     * Computes the next song index from [shuffleEnabled] and [repeatOption].
     *
     * @return The next index, or `null` when the queue ends.
     */
    fun nextIndex(
        queue: List<Song>,
        currentIndex: Int,
        shuffleEnabled: Boolean,
        repeatOption: RepeatOption,
        fromAutoEnd: Boolean
    ): Int? {
        if (queue.isEmpty()) return null
        if (shuffleEnabled && queue.size > 1) {
            return queue.indices.filter { it != currentIndex }.random()
        }
        val candidate = currentIndex + 1
        return when {
            candidate < queue.size -> candidate
            repeatOption == RepeatOption.ALL || !fromAutoEnd -> 0
            else -> null
        }
    }

    /**
     * Computes the previous song index (jumps to the end of the queue from the start).
     */
    fun previousIndex(queue: List<Song>, currentIndex: Int): Int? {
        if (queue.isEmpty()) return null
        return if (currentIndex - 1 >= 0) currentIndex - 1 else queue.lastIndex
    }
}
