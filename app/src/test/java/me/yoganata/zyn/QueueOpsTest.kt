package me.yoganata.zyn

import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.player.QueueOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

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
    fun addToQueue_insertsInTheManualBlockBeforeSourceSongs() {
        val mutation = QueueOps.addToQueue(
            queue = listOf(a, b, c, d),
            origins = listOf(QueueOrigin.USER, QueueOrigin.USER, QueueOrigin.RADIO, QueueOrigin.RADIO),
            currentIndex = 0,
            song = song("e")
        )

        assertEquals(listOf(a, song("e"), b, c, d), mutation.queue)
        assertEquals(QueueOrigin.MANUAL, mutation.origins[1])
    }

    @Test
    fun addToQueue_insertsAfterExistingManualSongs() {
        val mutation = QueueOps.addToQueue(
            queue = listOf(a, b, c, d),
            origins = listOf(
                QueueOrigin.USER,
                QueueOrigin.PLAY_NEXT,
                QueueOrigin.USER,
                QueueOrigin.RADIO
            ),
            currentIndex = 0,
            song = song("e")
        )

        assertEquals(listOf(a, b, song("e"), c, d), mutation.queue)
        assertEquals(QueueOrigin.MANUAL, mutation.origins[2])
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
    fun sections_splitManualContinueAndRadio() {
        val sections = QueueOps.sections(
            queue = listOf(a, b, c, d, song("e")),
            origins = listOf(
                QueueOrigin.USER,
                QueueOrigin.USER,
                QueueOrigin.MANUAL,
                QueueOrigin.PLAY_NEXT,
                QueueOrigin.RADIO
            ),
            currentIndex = 1
        )

        assertEquals(1, sections.current)
        assertEquals(listOf(2, 3), sections.manualQueue)
        assertEquals(emptyList<Int>(), sections.continueQueue)
        assertEquals(listOf(4), sections.radio)
    }

    @Test
    fun sections_keepSourceSongsInContinuePlayingUntilRadio() {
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

        assertEquals(1, sections.current)
        assertEquals(emptyList<Int>(), sections.manualQueue)
        assertEquals(listOf(2), sections.continueQueue)
        assertEquals(listOf(3, 4), sections.radio)
    }

    @Test
    fun shuffleContinue_keepsManualAndRadioInOrder() {
        val queue = listOf(a, b, c, d, song("e"), song("f"))
        val origins = listOf(
            QueueOrigin.USER,
            QueueOrigin.PLAY_NEXT,
            QueueOrigin.USER,
            QueueOrigin.USER,
            QueueOrigin.RADIO,
            QueueOrigin.RADIO
        )

        val shuffled = QueueOps.shuffleContinue(queue, origins, 0, Random(7))!!

        assertEquals(a, shuffled.queue[0])
        assertEquals(b, shuffled.queue[1])
        assertEquals(QueueOrigin.RADIO, shuffled.origins[4])
        assertEquals(QueueOrigin.RADIO, shuffled.origins[5])
        assertEquals(queue.toSet(), shuffled.queue.toSet())
    }

    @Test
    fun restoreContinueOrder_undoesTheShuffle() {
        val queue = listOf(a, b, c, d, song("e"), song("f"))
        val origins = listOf(
            QueueOrigin.USER,
            QueueOrigin.PLAY_NEXT,
            QueueOrigin.USER,
            QueueOrigin.USER,
            QueueOrigin.RADIO,
            QueueOrigin.RADIO
        )
        val shuffled = QueueOps.shuffleContinue(queue, origins, 0, Random(7))!!
        val restored = QueueOps.restoreContinueOrder(
            shuffled.queue,
            shuffled.origins,
            0,
            listOf("c", "d", "e")
        )!!

        assertEquals(listOf(a, b, c, d, song("e"), song("f")), restored.queue)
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
    fun fromList_startsAtTappedSongInSourceOrder() {
        val mutation = QueueOps.fromList(
            songs = listOf(a, b, c, d),
            song = c
        )

        assertEquals(listOf(a, b, c, d), mutation.queue)
        assertEquals(List(4) { QueueOrigin.USER }, mutation.origins)
        assertEquals(2, mutation.currentIndex)
    }

    @Test
    fun fromList_keepsTappedSongFirstWhenShuffled() {
        val mutation = QueueOps.fromList(
            songs = listOf(a, b, c, d),
            song = c,
            shuffle = true,
            random = Random(7)
        )

        assertEquals(c, mutation.queue.first())
        assertEquals(0, mutation.currentIndex)
        assertEquals(listOf("a", "b", "c", "d"), mutation.queue.map { it.videoId }.sorted())
        assertEquals(List(4) { QueueOrigin.USER }, mutation.origins)
    }

    @Test
    fun fromList_fallsBackToTheTappedSongWhenMissing() {
        val mutation = QueueOps.fromList(songs = listOf(a, b), song = d)

        assertEquals(listOf(d), mutation.queue)
        assertEquals(0, mutation.currentIndex)
    }

    @Test
    fun shuffledOrder_containsEverySongOnce() {
        val shuffled = QueueOps.shuffledOrder(listOf(a, b, c, d), Random(11))

        assertEquals(listOf("a", "b", "c", "d"), shuffled.map { it.videoId }.sorted())
        assertEquals(4, shuffled.size)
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
