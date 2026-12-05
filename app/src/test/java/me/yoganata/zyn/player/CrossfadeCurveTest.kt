package me.yoganata.zyn.player

import org.junit.Assert.assertEquals
import org.junit.Test

class CrossfadeCurveTest {

    @Test
    fun startsWithOnlyTheOutgoingTrack() {
        val (outgoing, incoming) = CrossfadeCurve.gains(0f)

        assertEquals(1f, outgoing, 0.0001f)
        assertEquals(0f, incoming, 0.0001f)
    }

    @Test
    fun endsWithOnlyTheIncomingTrack() {
        val (outgoing, incoming) = CrossfadeCurve.gains(1f)

        assertEquals(0f, outgoing, 0.0001f)
        assertEquals(1f, incoming, 0.0001f)
    }

    @Test
    fun midpointUsesEqualPower() {
        val (outgoing, incoming) = CrossfadeCurve.gains(0.5f)
        val expected = 0.70710677f

        assertEquals(expected, outgoing, 0.0001f)
        assertEquals(expected, incoming, 0.0001f)
    }

    @Test
    fun gainsKeepConstantPowerAcrossTheCurve() {
        for (step in 0..20) {
            val (outgoing, incoming) = CrossfadeCurve.gains(step / 20f)
            assertEquals(1f, outgoing * outgoing + incoming * incoming, 0.0001f)
        }
    }

    @Test
    fun clampsProgressOutsideTheUnitRange() {
        assertEquals(CrossfadeCurve.gains(0f), CrossfadeCurve.gains(-1f))
        assertEquals(CrossfadeCurve.gains(1f), CrossfadeCurve.gains(2f))
    }
}
