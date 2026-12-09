package me.yoganata.zyn

import me.yoganata.zyn.player.PlaybackHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for [PlaybackHistory] back/forward and persistence. */
class PlaybackHistoryTest {

    @Test
    fun resetAndRecord_buildsOrderedHistory() {
        val history = PlaybackHistory()
        history.reset("d")
        history.record("e")
        history.record("f")

        assertEquals(listOf("d", "e"), history.beforeCurrent())
        assertEquals("f", history.currentId())
    }

    @Test
    fun backAndForward_followTheActualPlayedOrder() {
        val history = PlaybackHistory()
        history.reset("d")
        history.record("e")
        history.record("f")

        assertEquals("e", history.back("f") { true })
        assertEquals("d", history.back("e") { true })
        assertEquals("e", history.forward("d") { true })
        assertEquals("f", history.forward("e") { true })
        assertNull(history.forward("f") { true })
    }

    @Test
    fun peek_doesNotMoveTheCursorForPrefetch() {
        val history = PlaybackHistory()
        history.reset("a")
        history.record("b")
        history.record("c")

        assertEquals("b", history.peekBack("c") { true })
        assertEquals("c", history.currentId())
        history.back("c") { true }
        assertEquals("c", history.peekForward("b") { true })
        assertEquals("b", history.currentId())
    }

    @Test
    fun recordAfterBack_dropsForwardHistory() {
        val history = PlaybackHistory()
        history.reset("a")
        history.record("b")
        history.record("c")
        history.back("c") { true }
        history.record("x")

        assertEquals(listOf("a", "b"), history.beforeCurrent())
        assertNull(history.forward("x") { true })
    }

    @Test
    fun backAndForward_skipSongsRemovedFromTheQueue() {
        val history = PlaybackHistory()
        history.reset("a")
        history.record("b")
        history.record("c")

        assertEquals("a", history.back("c") { it != "b" })
        assertEquals("c", history.forward("a") { it != "b" })
    }

    @Test
    fun moveToMovesTheCursorForAQueueJump() {
        val history = PlaybackHistory()
        history.reset("a")
        history.record("b")
        history.record("c")

        assertTrue(history.moveTo("a"))
        assertEquals(listOf<String>(), history.beforeCurrent())
        assertEquals("b", history.forward("a") { true })
    }

    @Test
    fun restoreSeedsTheCurrentSongAndKeepsHistory() {
        val history = PlaybackHistory()
        history.restore(listOf("a", "b"), "c")

        assertEquals(listOf("a", "b"), history.beforeCurrent())
        assertEquals("c", history.currentId())
    }

    @Test
    fun historyIsBounded() {
        val history = PlaybackHistory(maxEntries = 3)
        history.reset("a")
        history.record("b")
        history.record("c")
        history.record("d")

        assertEquals(listOf("b", "c"), history.beforeCurrent())
        assertEquals("d", history.currentId())
    }
}
