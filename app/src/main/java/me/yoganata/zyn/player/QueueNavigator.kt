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
     * Computes the next song index from the queue order and [repeatOption].
     * Shuffle is applied by reordering the queue before playback, so this stays
     * a simple forward step.
     *
     * @return The next index, or `null` when the queue ends.
     */
    fun nextIndex(
        queue: List<Song>,
        currentIndex: Int,
        repeatOption: RepeatOption,
        fromAutoEnd: Boolean
    ): Int? {
        if (queue.isEmpty()) return null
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
