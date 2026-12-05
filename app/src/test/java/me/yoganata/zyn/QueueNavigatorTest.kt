package me.yoganata.zyn

import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueNavigator
import me.yoganata.zyn.player.RepeatOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for [QueueNavigator] queue navigation logic. */
class QueueNavigatorTest {

    private val sampleQueue = listOf(
        Song("1", "Song A", "Artist", "", 180),
        Song("2", "Song B", "Artist", "", 200),
        Song("3", "Song C", "Artist", "", 220)
    )

    @Test
    fun nextIndex_respectsRepeatModes() {
        assertEquals(1, QueueNavigator.nextIndex(sampleQueue, 0, false, RepeatOption.OFF, true))
        assertNull(QueueNavigator.nextIndex(sampleQueue, 2, false, RepeatOption.OFF, true))
        assertEquals(0, QueueNavigator.nextIndex(sampleQueue, 2, false, RepeatOption.OFF, false))
        assertEquals(0, QueueNavigator.nextIndex(sampleQueue, 2, false, RepeatOption.ALL, true))
    }

    @Test
    fun nextIndex_shuffleNeverRepeatsSameSongWhenMultipleExist() {
        repeat(10) {
            val next = QueueNavigator.nextIndex(sampleQueue, 1, true, RepeatOption.OFF, true)
            assertNotEquals(1, next)
        }
    }

    @Test
    fun previousIndex_wrapsAroundCorrectly() {
        assertEquals(2, QueueNavigator.previousIndex(sampleQueue, 0))
        assertEquals(0, QueueNavigator.previousIndex(sampleQueue, 1))
        assertNull(QueueNavigator.previousIndex(emptyList(), 0))
    }
}
