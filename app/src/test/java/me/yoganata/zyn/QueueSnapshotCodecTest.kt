package me.yoganata.zyn

import me.yoganata.zyn.data.local.QueueSnapshot
import me.yoganata.zyn.data.local.QueueSnapshotCodec
import me.yoganata.zyn.data.local.SongJson
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.RepeatOption
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the queue snapshot codec and song serialization for the Home cache. */
class QueueSnapshotCodecTest {

    private val songs = listOf(
        Song("a", "Song A", "Artist A", "https://example.com/a", 201L),
        Song("b", "Song B", "Artist B", "", 0L)
    )

    @Test
    fun encodeDecode_roundTripsQueueSettingsAndOrigins() {
        val snapshot = QueueSnapshot(
            songs = songs,
            origins = listOf(QueueOrigin.USER, QueueOrigin.RADIO),
            currentIndex = 1,
            positionMs = 42_500L,
            repeatOption = RepeatOption.ALL,
            shuffleEnabled = true,
            sourceLabel = "Mix Santai",
            sourceKey = "remote:MixSantai",
            savedAt = 123L,
            historyIds = listOf("a")
        )

        val decoded = QueueSnapshotCodec.decode(QueueSnapshotCodec.encode(snapshot))

        assertEquals(snapshot, decoded)
    }

    @Test
    fun decode_v1SnapshotTreatsAllSongsAsUserQueue() {
        val json = JSONObject().apply {
            put("version", 1)
            put("songs", SongJson.toJsonArray(songs))
            put("currentIndex", 1)
            put("repeat", "ALL")
        }

        val decoded = QueueSnapshotCodec.decode(json.toString())!!

        assertEquals(listOf(QueueOrigin.USER, QueueOrigin.USER), decoded.origins)
        assertEquals(RepeatOption.ALL, decoded.repeatOption)
        assertNull(decoded.sourceLabel)
        assertNull(decoded.sourceKey)
        assertEquals(emptyList<String>(), decoded.historyIds)
    }

    @Test
    fun decode_clampsIndexAndFallsBackToOffRepeat() {
        val json = JSONObject().apply {
            put("version", 2)
            put("songs", SongJson.toJsonArray(songs))
            put("origins", JSONArray().put("USER").put("TIDAK_DIKENAL"))
            put("currentIndex", 99)
            put("repeat", "TIDAK_DIKENAL")
        }

        val decoded = QueueSnapshotCodec.decode(json.toString())!!

        assertEquals(1, decoded.currentIndex)
        assertEquals(RepeatOption.OFF, decoded.repeatOption)
        assertEquals(QueueOrigin.USER, decoded.origins[1])
        assertEquals(emptyList<String>(), decoded.historyIds)
    }

    @Test
    fun decode_v3KeepsKnownHistoryIdsOnly() {
        val json = JSONObject().apply {
            put("version", 3)
            put("songs", SongJson.toJsonArray(songs))
            put("currentIndex", 1)
            put("historyIds", JSONArray().put("a").put("tidak-ada"))
        }

        val decoded = QueueSnapshotCodec.decode(json.toString())!!

        assertEquals(listOf("a"), decoded.historyIds)
        assertNull(decoded.sourceKey)
    }

    @Test
    fun decode_v4KeepsSourceKey() {
        val json = JSONObject().apply {
            put("version", 4)
            put("songs", SongJson.toJsonArray(songs))
            put("currentIndex", 0)
            put("sourceKey", "local:7")
        }

        val decoded = QueueSnapshotCodec.decode(json.toString())!!

        assertEquals("local:7", decoded.sourceKey)
    }

    @Test
    fun decode_rejectsWrongVersionEmptyQueueAndBrokenJson() {
        assertNull(QueueSnapshotCodec.decode("""{"version":5,"songs":[]}"""))
        assertNull(QueueSnapshotCodec.decode("""{"version":4,"songs":[]}"""))
        assertNull(QueueSnapshotCodec.decode("""{"version":3,"songs":[]}"""))
        assertNull(QueueSnapshotCodec.decode("bukan json"))
    }

    @Test
    fun songJson_skipsInvalidEntries() {
        val array = JSONArray().apply {
            put(SongJson.toJson(songs[0]))
            put(JSONObject().put("title", "Tanpa ID"))
        }

        val parsed = SongJson.listFromJson(array)

        assertEquals(1, parsed.size)
        assertEquals("a", parsed[0].videoId)
    }
}
