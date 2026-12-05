package me.yoganata.zyn.data.local

import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.Song
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for personal row cache freshness rules. */
class PersonalHomeCacheTest {

    private fun cached(savedAt: Long, signalPlays: Int) = CachedPersonalHome(
        rows = listOf(
            PersonalRow(
                id = "for_you",
                songs = listOf(
                    Song("a", "Song", "Artist", "", 200L)
                )
            )
        ),
        savedAt = savedAt,
        signalPlays = signalPlays
    )

    @Test
    fun isFresh_acceptsCacheWithinTtlAndPlayTolerance() {
        val now = System.currentTimeMillis()
        assertTrue(cached(now, signalPlays = 10).isFresh(6 * 60 * 60 * 1000L, currentPlays = 12))
    }

    @Test
    fun isFresh_rejectsExpiredCache() {
        val now = System.currentTimeMillis()
        assertFalse(cached(now - 7 * 60 * 60 * 1000L, signalPlays = 10).isFresh(
            maxAgeMs = 6 * 60 * 60 * 1000L,
            currentPlays = 10
        ))
    }

    @Test
    fun isFresh_rejectsAfterThreeNewPlays() {
        val now = System.currentTimeMillis()
        assertFalse(cached(now, signalPlays = 10).isFresh(
            maxAgeMs = 6 * 60 * 60 * 1000L,
            currentPlays = 13
        ))
    }
}
