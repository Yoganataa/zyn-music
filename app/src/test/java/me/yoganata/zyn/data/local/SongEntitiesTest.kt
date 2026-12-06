package me.yoganata.zyn.data.local

import me.yoganata.zyn.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class SongEntitiesTest {

    private val song = Song(
        videoId = "v1",
        title = "Title",
        artist = "Artist",
        thumbnailUrl = "https://img/v1",
        durationSec = 180L
    )

    @Test
    fun statsEntity_newSongStartsCounters() {
        val entity = song.toStatsEntity(now = 1_000L, source = "search")

        assertEquals("v1", entity.videoId)
        assertEquals("Title", entity.title)
        assertEquals("Artist", entity.artist)
        assertEquals("https://img/v1", entity.thumbnailUrl)
        assertEquals(180L, entity.durationSec)
        assertEquals(1, entity.playCount)
        assertEquals(1_000L, entity.firstPlayedAt)
        assertEquals(1_000L, entity.lastPlayedAt)
        assertEquals("search", entity.lastSource)
        assertEquals(1, entity.explicitPlayCount)
        assertEquals(0, entity.radioPlayCount)
    }

    @Test
    fun statsEntity_radioPlayIncrementsRadioCount() {
        val entity = song.toStatsEntity(now = 1_000L, source = "Radio", explicit = false)

        assertEquals(0, entity.explicitPlayCount)
        assertEquals(1, entity.radioPlayCount)
    }

    @Test
    fun statsEntity_existingSongKeepsPlaybackCounters() {
        val existing = SongStatsEntity(
            videoId = "v1",
            title = "Old title",
            artist = "Old artist",
            thumbnailUrl = "",
            durationSec = 0L,
            playCount = 4,
            totalPlayedMs = 12_000L,
            completedCount = 2,
            skipCount = 1,
            firstPlayedAt = 100L,
            lastPlayedAt = 900L,
            lastSource = "radio",
            explicitPlayCount = 4,
            radioPlayCount = 2
        )

        val entity = song.toStatsEntity(now = 2_000L, source = "playlist", existing = existing)

        assertEquals(5, entity.playCount)
        assertEquals(12_000L, entity.totalPlayedMs)
        assertEquals(2, entity.completedCount)
        assertEquals(1, entity.skipCount)
        assertEquals(100L, entity.firstPlayedAt)
        assertEquals(2_000L, entity.lastPlayedAt)
        assertEquals("playlist", entity.lastSource)
        assertEquals(5, entity.explicitPlayCount)
        assertEquals(2, entity.radioPlayCount)
        assertEquals("Title", entity.title)
        assertEquals("Artist", entity.artist)
        assertEquals(180L, entity.durationSec)
    }

    @Test
    fun offlineEntity_preservesSongMetadata() {
        val entity = song.toOfflineEntity("/files/offline/v1.audio")

        assertEquals("v1", entity.videoId)
        assertEquals("Title", entity.title)
        assertEquals("Artist", entity.artist)
        assertEquals("https://img/v1", entity.thumbnailUrl)
        assertEquals(180L, entity.durationSec)
        assertEquals("/files/offline/v1.audio", entity.localPath)
    }

    @Test
    fun favoriteEntity_preservesSongMetadata() {
        val entity = song.toFavoriteEntity(addedAt = 500L)

        assertEquals("v1", entity.videoId)
        assertEquals("Title", entity.title)
        assertEquals("Artist", entity.artist)
        assertEquals("https://img/v1", entity.thumbnailUrl)
        assertEquals(180L, entity.durationSec)
        assertEquals(500L, entity.addedAt)
    }

    @Test
    fun historyEntity_preservesSongMetadata() {
        val entity = song.toHistoryEntity(playedAt = 600L)

        assertEquals("v1", entity.videoId)
        assertEquals("Title", entity.title)
        assertEquals("Artist", entity.artist)
        assertEquals("https://img/v1", entity.thumbnailUrl)
        assertEquals(180L, entity.durationSec)
        assertEquals(600L, entity.playedAt)
    }

    @Test
    fun playlistSongEntity_keepsPlaylistId() {
        val entity = song.toPlaylistSongEntity(playlistId = 7L, addedAt = 700L)

        assertEquals(7L, entity.playlistId)
        assertEquals("v1", entity.videoId)
        assertEquals("Title", entity.title)
        assertEquals("Artist", entity.artist)
        assertEquals("https://img/v1", entity.thumbnailUrl)
        assertEquals(180L, entity.durationSec)
        assertEquals(700L, entity.addedAt)
    }
}
