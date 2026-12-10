package me.yoganata.zyn

import me.yoganata.zyn.ui.Recap
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for the recap listening-time conversion. */
class RecapTest {

    @Test
    fun listeningMinutes_keepsWholeMinutes() {
        assertEquals(0L, Recap.listeningMinutes(0L))
        assertEquals(1L, Recap.listeningMinutes(60_000L))
        assertEquals(760L, Recap.listeningMinutes(12L * 60L * 60_000L + 40L * 60_000L))
    }

    @Test
    fun listeningMinutes_roundsPartialMinutesUp() {
        assertEquals(1L, Recap.listeningMinutes(1L))
        assertEquals(1L, Recap.listeningMinutes(59_999L))
    }

    @Test
    fun listeningMinutes_treatsNegativeAsZero() {
        assertEquals(0L, Recap.listeningMinutes(-5_000L))
    }
}
