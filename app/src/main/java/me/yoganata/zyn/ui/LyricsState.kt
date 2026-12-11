package me.yoganata.zyn.ui

import me.yoganata.zyn.data.model.LyricLine

/**
 * Lyrics loading state for the current song.
 */
sealed interface LyricsState {
    /** No lyrics request has been made for this song. */
    data object Idle : LyricsState

    /** A lyrics request is in progress. */
    data object Loading : LyricsState

    /**
     * Lyrics loaded successfully.
     *
     * @property text Plain text that can always be displayed.
     * @property lines Timed karaoke lines; empty when LRCLIB has no synchronized
     * lyrics for this song.
     * @property translatedText Translated plain text, empty until translation
     * succeeds for this song.
     * @property translatedLines Translated timed lines aligned with [lines].
     * @property isTranslating True while a translation request is running.
     */
    data class Loaded(
        val text: String,
        val lines: List<LyricLine> = emptyList(),
        val translatedText: String = "",
        val translatedLines: List<LyricLine> = emptyList(),
        val romanizedText: String = "",
        val romanizedLines: List<LyricLine> = emptyList(),
        val isTranslating: Boolean = false
    ) : LyricsState

    /** The lyrics service could not find this song. */
    data object NotFound : LyricsState

    /** The request failed because of the network or another error. */
    data object Error : LyricsState
}
