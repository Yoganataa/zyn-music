package me.yoganata.zyn.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the LRC parser for synchronized lyrics. */
class LrcParserTest {

    @Test
    fun parse_readsTimestampsAndText() {
        val lines = LrcParser.parse(
            """
            [00:12.50] Baris pertama
            [01:03.00] Baris kedua
            """.trimIndent()
        )

        assertEquals(2, lines.size)
        assertEquals(12_500L, lines[0].startMs)
        assertEquals("Baris pertama", lines[0].text)
        assertEquals(63_000L, lines[1].startMs)
    }

    @Test
    fun parse_supportsMultipleTimestampsOnOneLine() {
        val lines = LrcParser.parse("[00:10.00][00:40.00] Ulang")

        assertEquals(2, lines.size)
        assertEquals(10_000L, lines[0].startMs)
        assertEquals(40_000L, lines[1].startMs)
        assertTrue(lines.all { it.text == "Ulang" })
    }

    @Test
    fun parse_appliesOffsetAndClampsNegativeValues() {
        val lines = LrcParser.parse(
            """
            [offset:-500]
            [00:00.50] Awal
            """.trimIndent()
        )

        assertEquals(1, lines.size)
        assertEquals(0L, lines[0].startMs)
    }

    @Test
    fun parse_supportsCentisecondsAndMilliseconds() {
        val lines = LrcParser.parse(
            """
            [00:01.5] Sepuluh persepuluh
            [00:02.05] Lima perseratus
            [00:03.005] Lima milidetik
            """.trimIndent()
        )

        assertEquals(1_500L, lines[0].startMs)
        assertEquals(2_050L, lines[1].startMs)
        assertEquals(3_005L, lines[2].startMs)
    }

    @Test
    fun parse_ignoresMetadataAndBlankLines() {
        val lines = LrcParser.parse(
            """
            [ar:Artis]
            [ti:Judul]
            [00:05.00]
            [00:09.00] Isi
            """.trimIndent()
        )

        assertEquals(1, lines.size)
        assertEquals("Isi", lines[0].text)
    }

    @Test
    fun parse_returnsEmptyForPlainText() {
        assertTrue(LrcParser.parse("Lirik tanpa timing").isEmpty())
        assertTrue(LrcParser.parse("").isEmpty())
    }
}
