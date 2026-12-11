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
 * [translatedPlain] and [translatedLines] hold the optional translation of
 * the same lyrics; they stay empty until translation succeeds for the song.
 */
data class Lyrics(
    val plain: String,
    val lines: List<LyricLine>,
    val translatedPlain: String = "",
    val translatedLines: List<LyricLine> = emptyList(),
    val romanizedPlain: String = "",
    val romanizedLines: List<LyricLine> = emptyList()
)

/** Which lyrics text the player shows when several versions exist. */
enum class LyricsDisplayMode {
    ORIGINAL,
    TRANSLATED,
    ROMANIZED
}
