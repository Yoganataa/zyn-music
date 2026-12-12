package me.yoganata.zyn.ui

import me.yoganata.zyn.data.model.LyricLine
import me.yoganata.zyn.data.model.LyricsDisplayMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the lyrics version a song can actually show. */
class LyricsDisplayModeTest {

    private val loaded = LyricsState.Loaded(
        text = "Lirik asli",
        lines = listOf(LyricLine(0L, "Lirik asli"))
    )

    @Test
    fun hasTranslation_acceptsTextOrTimedLines() {
        assertFalse(loaded.hasTranslation)
        assertTrue(loaded.copy(translatedText = "Original lyrics").hasTranslation)
        assertTrue(
            loaded.copy(
                translatedLines = listOf(LyricLine(0L, "Original lyrics"))
            ).hasTranslation
        )
    }

    @Test
    fun hasRomanization_acceptsTextOrTimedLines() {
        assertFalse(loaded.hasRomanization)
        assertTrue(loaded.copy(romanizedText = "Lirik asli").hasRomanization)
        assertTrue(
            loaded.copy(romanizedLines = listOf(LyricLine(0L, "Lirik asli"))).hasRomanization
        )
    }

    @Test
    fun effectiveDisplayMode_keepsOriginal() {
        assertEquals(
            LyricsDisplayMode.ORIGINAL,
            loaded.effectiveDisplayMode(LyricsDisplayMode.ORIGINAL)
        )
        assertEquals(
            LyricsDisplayMode.ORIGINAL,
            loaded.copy(translatedText = "x").effectiveDisplayMode(LyricsDisplayMode.ORIGINAL)
        )
    }

    @Test
    fun effectiveDisplayMode_fallsBackWhenVersionIsMissing() {
        assertEquals(
            LyricsDisplayMode.ORIGINAL,
            loaded.effectiveDisplayMode(LyricsDisplayMode.TRANSLATED)
        )
        assertEquals(
            LyricsDisplayMode.ORIGINAL,
            loaded.effectiveDisplayMode(LyricsDisplayMode.ROMANIZED)
        )
    }

    @Test
    fun effectiveDisplayMode_usesAvailableVersion() {
        val translated = loaded.copy(translatedText = "Original lyrics")
        assertEquals(
            LyricsDisplayMode.TRANSLATED,
            translated.effectiveDisplayMode(LyricsDisplayMode.TRANSLATED)
        )
        assertEquals(
            LyricsDisplayMode.ORIGINAL,
            translated.effectiveDisplayMode(LyricsDisplayMode.ROMANIZED)
        )

        val romanized = loaded.copy(romanizedLines = listOf(LyricLine(0L, "Lirik asli")))
        assertEquals(
            LyricsDisplayMode.ROMANIZED,
            romanized.effectiveDisplayMode(LyricsDisplayMode.ROMANIZED)
        )
    }
}
