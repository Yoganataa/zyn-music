package me.yoganata.zyn.util

import me.yoganata.zyn.data.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for active line and karaoke progress calculations. */
class KaraokeTimingTest {

    private val lines = listOf(
        LyricLine(startMs = 1_000L, text = "Satu"),
        LyricLine(startMs = 3_000L, text = "Dua"),
        LyricLine(startMs = 6_000L, text = "Tiga")
    )

    @Test
    fun activeLineIndex_handlesBeforeFirstAndExactBoundary() {
        assertEquals(-1, KaraokeTiming.activeLineIndex(lines, 999L))
        assertEquals(0, KaraokeTiming.activeLineIndex(lines, 1_000L))
        assertEquals(0, KaraokeTiming.activeLineIndex(lines, 2_999L))
        assertEquals(1, KaraokeTiming.activeLineIndex(lines, 3_000L))
        assertEquals(2, KaraokeTiming.activeLineIndex(lines, 9_000L))
    }

    @Test
    fun lineProgress_usesNextLineAndDuration() {
        assertEquals(0f, KaraokeTiming.lineProgress(lines, 0, 1_000L, 10_000L))
        assertEquals(0.5f, KaraokeTiming.lineProgress(lines, 0, 2_000L, 10_000L))
        assertEquals(1f, KaraokeTiming.lineProgress(lines, 0, 3_000L, 10_000L))
        assertEquals(0.5f, KaraokeTiming.lineProgress(lines, 2, 8_000L, 10_000L))
    }

    @Test
    fun lineProgress_clampsAndHandlesUnknownDuration() {
        assertEquals(1f, KaraokeTiming.lineProgress(lines, 2, 20_000L, 0L))
        assertEquals(0f, KaraokeTiming.lineProgress(lines, -1, 2_000L, 10_000L))
        assertEquals(0f, KaraokeTiming.lineProgress(emptyList(), 0, 2_000L, 10_000L))
    }
}
