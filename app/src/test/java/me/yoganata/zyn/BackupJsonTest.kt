package me.yoganata.zyn

import me.yoganata.zyn.data.backup.BackupJson
import me.yoganata.zyn.data.backup.BackupPin
import me.yoganata.zyn.data.backup.BackupPlaylist
import me.yoganata.zyn.data.backup.BackupSnapshot
import me.yoganata.zyn.data.local.FavoriteEntity
import me.yoganata.zyn.data.local.HiddenRecommendationEntity
import me.yoganata.zyn.data.local.HistoryEntity
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.local.LibraryPins
import me.yoganata.zyn.data.local.PlaylistSongEntity
import me.yoganata.zyn.data.local.SongStatsEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the backup file format. */
class BackupJsonTest {

    private fun sample(): BackupSnapshot = BackupSnapshot(
        favorites = listOf(
            FavoriteEntity(
                videoId = "fav1",
                title = "Favorite",
                artist = "Artist",
                thumbnailUrl = "https://x/fav",
                durationSec = 180L,
                addedAt = 100L
            )
        ),
        history = listOf(
            HistoryEntity(
                videoId = "his1",
                title = "Recent",
                artist = "Artist",
                thumbnailUrl = "https://x/his",
                durationSec = 200L,
                playedAt = 200L
            )
        ),
        stats = listOf(
            SongStatsEntity(
                videoId = "fav1",
                title = "Favorite",
                artist = "Artist",
                thumbnailUrl = "https://x/fav",
                durationSec = 180L,
                playCount = 7,
                totalPlayedMs = 1_200_000L,
                completedCount = 4,
                skipCount = 1,
                firstPlayedAt = 10L,
                lastPlayedAt = 300L,
                lastSource = "home",
                explicitPlayCount = 5,
                radioPlayCount = 2
            )
        ),
        hidden = listOf(
            HiddenRecommendationEntity(
                type = "artist",
                itemKey = "hidden-key",
                label = "Hidden",
                createdAt = 50L
            )
        ),
        playlists = listOf(
            BackupPlaylist(
                name = "Mix",
                createdAt = 1_000L,
                songs = listOf(
                    PlaylistSongEntity(
                        playlistId = 0L,
                        videoId = "fav1",
                        title = "Favorite",
                        artist = "Artist",
                        thumbnailUrl = "https://x/fav",
                        durationSec = 180L,
                        addedAt = 20L
                    ),
                    PlaylistSongEntity(
                        playlistId = 0L,
                        videoId = "his1",
                        title = "Recent",
                        artist = "Artist",
                        thumbnailUrl = "https://x/his",
                        durationSec = 200L,
                        addedAt = 30L
                    )
                )
            )
        ),
        albums = listOf(
            LibraryAlbumEntity(
                browseId = "MPRE1",
                title = "Album",
                artist = "Artist",
                thumbnailUrl = "https://x/album",
                addedAt = 400L
            )
        ),
        artists = listOf(
            LibraryArtistEntity(
                browseId = "UC1",
                name = "Artist",
                subtitle = "Singer",
                thumbnailUrl = "https://x/artist",
                addedAt = 500L
            )
        ),
        pins = listOf(
            BackupPin(kind = LibraryPins.PLAYLIST, target = "Mix", pinnedAt = 600L),
            BackupPin(kind = LibraryPins.ALBUM, target = "MPRE1", pinnedAt = 700L),
            BackupPin(kind = LibraryPins.ARTIST, target = "UC1", pinnedAt = 800L)
        )
    )

    @Test
    fun encodeAndDecode_roundTripsEverySection() {
        val decoded = BackupJson.decode(BackupJson.encode(sample()))

        assertEquals("fav1", decoded.favorites.single().videoId)
        assertEquals(100L, decoded.favorites.single().addedAt)
        assertEquals("his1", decoded.history.single().videoId)
        assertEquals(200L, decoded.history.single().playedAt)
        val stat = decoded.stats.single()
        assertEquals(7, stat.playCount)
        assertEquals(1_200_000L, stat.totalPlayedMs)
        assertEquals(4, stat.completedCount)
        assertEquals(1, stat.skipCount)
        assertEquals("home", stat.lastSource)
        assertEquals(5, stat.explicitPlayCount)
        assertEquals(2, stat.radioPlayCount)
        assertEquals("hidden-key", decoded.hidden.single().itemKey)
        assertEquals("Mix", decoded.playlists.single().name)
        assertEquals(
            listOf("fav1", "his1"),
            decoded.playlists.single().songs.map { it.videoId }
        )
        assertEquals(20L, decoded.playlists.single().songs.first().addedAt)
        assertEquals("MPRE1", decoded.albums.single().browseId)
        assertEquals("UC1", decoded.artists.single().browseId)
        assertEquals(500L, decoded.artists.single().addedAt)
        assertEquals(
            listOf(
                BackupPin(LibraryPins.PLAYLIST, "Mix", 600L),
                BackupPin(LibraryPins.ALBUM, "MPRE1", 700L),
                BackupPin(LibraryPins.ARTIST, "UC1", 800L)
            ),
            decoded.pins
        )
    }

    @Test
    fun decode_leavesMissingSourceNull() {
        val json = BackupJson.encode(sample()).replace("\"lastSource\":\"home\"", "\"lastSource\":null")
        assertNull(BackupJson.decode(json).stats.single().lastSource)
    }

    @Test
    fun decode_skipsPinsWithoutAKnownKindOrTarget() {
        val json = """
            {"app":"zyn","format":1,
             "pins":[
               {"kind":"song","target":"x","pinnedAt":1},
               {"kind":"album","target":"","pinnedAt":2},
               {"kind":"artist","target":"UC1","pinnedAt":3}
             ]}
        """.trimIndent()
        val decoded = BackupJson.decode(json)

        assertEquals(
            listOf(BackupPin(LibraryPins.ARTIST, "UC1", 3L)),
            decoded.pins
        )
    }

    @Test
    fun decode_rejectsOtherFiles() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupJson.decode("{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupJson.decode("""{"app":"zyn","format":99}""")
        }
        assertThrows(RuntimeException::class.java) {
            BackupJson.decode("not json")
        }
    }

    @Test
    fun decode_skipsRowsWithoutAUsableSong() {
        val json = """
            {"app":"zyn","format":1,
             "favorites":[{"videoId":"ok","title":"Good"},{"title":"Missing id"}],
             "playlists":[{"name":"","songs":[]},{"name":"Kept","songs":[]}],
             "albums":[{"browseId":"","title":"No id"},{"browseId":"MPRE2","title":"Album"}],
             "artists":[{"browseId":"UC2"}]}
        """.trimIndent()
        val decoded = BackupJson.decode(json)

        assertEquals(listOf("ok"), decoded.favorites.map { it.videoId })
        assertEquals(listOf("Kept"), decoded.playlists.map { it.name })
        assertEquals(listOf("MPRE2"), decoded.albums.map { it.browseId })
        assertTrue(decoded.artists.isEmpty())
    }
}
