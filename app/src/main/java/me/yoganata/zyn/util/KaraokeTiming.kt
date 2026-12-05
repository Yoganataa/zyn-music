package me.yoganata.zyn.util

import me.yoganata.zyn.data.model.LyricLine

/**
 * Pure calculations for the karaoke view: active line and line fill progress.
 * Kept outside the UI so it can be tested on the JVM.
 */
object KaraokeTiming {

    /**
     * Index of the last line that has started at [positionMs], or -1 when the
     * position is still before the first line.
     */
    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val middle = (low + high) ushr 1
            if (lines[middle].startMs <= positionMs) {
                result = middle
                low = middle + 1
            } else {
                high = middle - 1
            }
        }
        return result
    }

    /**
     * Progress 0..1 for line [index]. The last line uses [durationMs] as its
     * end boundary; when duration is unavailable the progress is immediately full.
     */
    fun lineProgress(
        lines: List<LyricLine>,
        index: Int,
        positionMs: Long,
        durationMs: Long
    ): Float {
        if (index !in lines.indices) return 0f
        val startMs = lines[index].startMs
        val endMs = when {
            index + 1 < lines.size -> lines[index + 1].startMs
            durationMs > startMs -> durationMs
            else -> startMs + 1L
        }
        if (endMs <= startMs) return 1f
        return ((positionMs - startMs).toFloat() / (endMs - startMs).toFloat())
            .coerceIn(0f, 1f)
    }
}
