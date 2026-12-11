package me.yoganata.zyn.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstantSilenceDetectorTest {

    private val detector = InstantSilenceDetector(sampleRate = 10)

    private fun feed(peak: Int, frames: Int) {
        repeat(frames) { detector.frame(peak) }
    }

    @Test
    fun notSilentBeforeTwoSecondsOfQuiet() {
        feed(0, 19)
        assertFalse(detector.isSilent)
    }

    @Test
    fun silentAfterTwoSecondsOfQuiet() {
        feed(0, 20)
        assertTrue(detector.isSilent)
    }

    @Test
    fun loudFrameResetsTheRun() {
        feed(0, 19)
        detector.frame(1000)
        assertFalse(detector.isSilent)
        feed(0, 19)
        assertFalse(detector.isSilent)
    }

    @Test
    fun peakAtThresholdCountsAsSound() {
        feed(256, 20)
        assertFalse(detector.isSilent)
    }

    @Test
    fun resetClearsSilence() {
        feed(0, 20)
        assertTrue(detector.isSilent)
        detector.reset()
        assertFalse(detector.isSilent)
    }

    @Test
    fun seekTargetAdvancesFifteenSeconds() {
        assertEquals(35_000L, instantSilenceSeekTarget(20_000L, 180_000L))
    }

    @Test
    fun seekTargetStaysHalfSecondBeforeTheEnd() {
        assertEquals(
            179_500L,
            instantSilenceSeekTarget(170_000L, 180_000L)
        )
    }

    @Test
    fun seekTargetIsNullForShortTracks() {
        assertNull(instantSilenceSeekTarget(1_000L, 15_000L))
    }

    @Test
    fun seekTargetNeverGoesBackwards() {
        assertNull(instantSilenceSeekTarget(179_800L, 180_000L))
    }
}
