package me.yoganata.zyn

import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.player.QueueOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for pure queue operations: play next, add, remove/undo, and grouping. */
class QueueOpsTest {

    private fun song(id: String) = Song(id, "Song $id", "Artist", "", 180L)

    private val a = song("a")
    private val b = song("b")
    private val c = song("c")
    private val d = song("d")

    @Test
    fun playNext_insertsAfterCurrentAndKeepsOriginsAligned() {
        val mutation = QueueOps.playNext(
            queue = listOf(a, b, c),
            origins = listOf(QueueOrigin.USER, QueueOrigin.USER, QueueOrigin.RADIO),
            currentIndex = 0,
            song = d
        )

        assertEquals(listOf(a, d, b, c), mutation.queue)
        assertEquals(
            listOf(QueueOrigin.USER, QueueOrigin.PLAY_NEXT, QueueOrigin.USER, QueueOrigin.RADIO),
            mutation.origins
        )
        assertEquals(0, mutation.currentIndex)
    }

    @Test
    fun playNext_movesExistingSongInsteadOfDuplicating() {
        val mutation = QueueOps.playNext(
            queue = listOf(a, b, c, d),
            origins = List(4) { QueueOrigin.USER },
            currentIndex = 0,
            song = d
        )

        assertEquals(listOf(a, d, b, c), mutation.queue)
        assertEquals(QueueOrigin.PLAY_NEXT, mutation.origins[1])
    }

    @Test
    fun addToQueue_insertsAfterUserBlockBeforeRadio() {
        val mutation = QueueOps.addToQueue(
            queue = listOf(a, b, c, d),
            origins = listOf(QueueOrigin.USER, QueueOrigin.USER, QueueOrigin.RADIO, QueueOrigin.RADIO),
            currentIndex = 0,
            song = song("e")
        )

        assertEquals(listOf(a, b, song("e"), c, d), mutation.queue)
        assertEquals(QueueOrigin.USER, mutation.origins[2])
    }

    @Test
    fun remove_skipsCurrentAndUndoRestoresExactQueue() {
        val result = QueueOps.remove(
            queue = listOf(a, b, c, d),
            origins = listOf(QueueOrigin.USER, QueueOrigin.USER, QueueOrigin.USER, QueueOrigin.RADIO),
            currentIndex = 1,
            indices = listOf(0, 1, 2)
        )
        assertNotNull(result)
        val (mutation, removal) = result!!

        assertEquals(listOf(b, d), mutation.queue)
        assertEquals(0, mutation.currentIndex)

        val restored = QueueOps.restore(removal)
        assertEquals(listOf(a, b, c, d), restored.queue)
        assertEquals(1, restored.currentIndex)
    }

    @Test
    fun move_updatesCurrentIndexWhenCurrentSongMoves() {
        val mutation = QueueOps.move(
            queue = listOf(a, b, c, d),
            origins = List(4) { QueueOrigin.USER },
            currentIndex = 1,
            from = 1,
            to = 3
        )!!

        assertEquals(listOf(a, c, d, b), mutation.queue)
        assertEquals(3, mutation.currentIndex)
    }

    @Test
    fun sections_groupUserQueueAndRadioSeparately() {
        val sections = QueueOps.sections(
            queue = listOf(a, b, c, d, song("e")),
            origins = listOf(
                QueueOrigin.USER,
                QueueOrigin.USER,
                QueueOrigin.USER,
                QueueOrigin.RADIO,
                QueueOrigin.RADIO
            ),
            currentIndex = 1
        )

        assertEquals(listOf(0), sections.played)
        assertEquals(1, sections.current)
        assertEquals(listOf(2), sections.userQueue)
        assertEquals(listOf(3, 4), sections.radio)
    }

    @Test
    fun trimRadioAfter_removesStaleRadioButKeepsExplicitSongs() {
        val mutation = QueueOps.trimRadioAfter(
            queue = listOf(a, b, c, d),
            origins = listOf(
                QueueOrigin.USER,
                QueueOrigin.USER,
                QueueOrigin.RADIO,
                QueueOrigin.USER
            ),
            fromIndex = 1
        )

        assertEquals(listOf(a, b, d), mutation.queue)
        assertEquals(
            listOf(QueueOrigin.USER, QueueOrigin.USER, QueueOrigin.USER),
            mutation.origins
        )
        assertEquals(1, mutation.currentIndex)
    }

    @Test
    fun trimRadioAfter_keepsEverythingAtOrBeforeIndex() {
        val mutation = QueueOps.trimRadioAfter(
            queue = listOf(a, b, c),
            origins = listOf(QueueOrigin.USER, QueueOrigin.RADIO, QueueOrigin.RADIO),
            fromIndex = 2
        )

        assertEquals(listOf(a, b, c), mutation.queue)
        assertEquals(2, mutation.currentIndex)
    }

    @Test
    fun remove_returnsNullWhenOnlyCurrentIsSelected() {
        assertNull(
            QueueOps.remove(
                queue = listOf(a),
                origins = listOf(QueueOrigin.USER),
                currentIndex = 0,
                indices = listOf(0)
            )
        )
    }
}
