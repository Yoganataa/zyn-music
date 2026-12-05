package me.yoganata.zyn.util

import me.yoganata.zyn.data.model.LyricLine

/**
 * Simple LRC parser for synchronized lyrics from LRCLIB.
 *
 * Supports `[mm:ss.xx]`, `[mm:ss.xxx]`, multiple timestamps on one line, and
 * the `[offset:...]` tag. Metadata tags such as `[ar:...]` or `[ti:...]` are
 * ignored because they are not part of the lyrics.
 */
object LrcParser {

    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    /** Converts LRC text into a list of lines sorted by time. */
    fun parse(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()

        val offsetMs = offsetRegex.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val result = mutableListOf<LyricLine>()

        for (line in raw.lineSequence()) {
            val timestamps = timestampRegex.findAll(line).toList()
            if (timestamps.isEmpty()) continue

            val text = timestampRegex.replace(line, "").trim()
            if (text.isEmpty()) continue

            for (timestamp in timestamps) {
                val minutes = timestamp.groupValues[1].toLongOrNull() ?: continue
                val seconds = timestamp.groupValues[2].toLongOrNull() ?: continue
                val fraction = timestamp.groupValues[3]
                val fractionMs = when (fraction.length) {
                    0 -> 0L
                    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                    else -> fraction.take(3).toLongOrNull() ?: 0L
                }
                val startMs = ((minutes * 60L + seconds) * 1000L + fractionMs + offsetMs)
                    .coerceAtLeast(0L)
                result += LyricLine(startMs = startMs, text = text)
            }
        }

        return result.sortedBy { it.startMs }
    }
}
