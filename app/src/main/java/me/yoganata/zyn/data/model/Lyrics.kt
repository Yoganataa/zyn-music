package me.yoganata.zyn.data.model

/**
 * A lyric line with its start time.
 *
 * @property startMs Line start time in milliseconds.
 * @property text Lyric line text.
 */
data class LyricLine(
    val startMs: Long,
    val text: String
)

/**
 * Result of a lyrics request from LRCLIB.
 *
 * [plain] always contains displayable text without timing, while [lines]
 * contains the synchronized version when the provider has it.
 */
data class Lyrics(
    val plain: String,
    val lines: List<LyricLine>
)
