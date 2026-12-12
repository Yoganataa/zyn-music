package me.yoganata.zyn.ui

import me.yoganata.zyn.data.model.LyricLine
import me.yoganata.zyn.data.model.LyricsDisplayMode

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

/** True when this song already has a translated copy of its lyrics. */
val LyricsState.Loaded.hasTranslation: Boolean
    get() = translatedText.isNotBlank() || translatedLines.isNotEmpty()

/** True when this song already has a romanized copy of its lyrics. */
val LyricsState.Loaded.hasRomanization: Boolean
    get() = romanizedText.isNotBlank() || romanizedLines.isNotEmpty()

/**
 * The mode that can actually be shown for this song. A saved mode from an
 * earlier song falls back to the original until this one has that version.
 */
fun LyricsState.Loaded.effectiveDisplayMode(mode: LyricsDisplayMode): LyricsDisplayMode =
    when (mode) {
        LyricsDisplayMode.TRANSLATED ->
            if (hasTranslation) LyricsDisplayMode.TRANSLATED else LyricsDisplayMode.ORIGINAL
        LyricsDisplayMode.ROMANIZED ->
            if (hasRomanization) LyricsDisplayMode.ROMANIZED else LyricsDisplayMode.ORIGINAL
        LyricsDisplayMode.ORIGINAL -> LyricsDisplayMode.ORIGINAL
    }
