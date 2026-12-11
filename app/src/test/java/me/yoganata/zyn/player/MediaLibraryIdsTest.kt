package me.yoganata.zyn.player

import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLibraryIdsTest {

    private fun song(id: String) = Song(id, "Song $id", "Artist", "", 180L)

    private fun playlist(id: Long, name: String, vararg songs: Song) = PlaylistWithSongs(
        playlist = PlaylistEntity(playlistId = id, name = name),
        songs = songs.map { song ->
            me.yoganata.zyn.data.local.PlaylistSongEntity(
                playlistId = id,
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.thumbnailUrl,
                durationSec = song.durationSec
            )
        }
    )

    @Test
    fun idsRoundTrip() {
        assertEquals(42L, MediaLibraryIds.playlistIdOf(MediaLibraryIds.playlist(42L)))
        assertEquals("abc", MediaLibraryIds.songVideoIdOf(MediaLibraryIds.song("abc")))
        assertNull(MediaLibraryIds.playlistIdOf(MediaLibraryIds.FAVORITES))
        assertNull(MediaLibraryIds.songVideoIdOf(MediaLibraryIds.ROOT))
    }

    @Test
    fun rootGroupsIncludePlaylists() {
        val groups = rootGroups(
            favoriteCount = 3,
            historyCount = 0,
            downloadCount = 1,
            localCount = 0,
            playlists = listOf(playlist(7L, "Mix", song("a"), song("b")))
        )
        assertTrue(groups.any { it.mediaId == MediaLibraryIds.FAVORITES })
        assertTrue(groups.any { it.mediaId == MediaLibraryIds.playlist(7L) })
        assertTrue(groups.none { it.mediaId == MediaLibraryIds.LOCAL })
    }

    @Test
    fun browsePageSlicesAndFlagsMore() {
        val all = (0 until 250).map { it.toString() }
        val first = browsePage(all, page = 0, pageSize = 100)
        assertEquals(100, first.items.size)
        assertTrue(first.hasMore)
        val last = browsePage(all, page = 2, pageSize = 100)
        assertEquals(50, last.items.size)
        assertTrue(last.hasMore.not())
    }

    @Test
    fun browsePageRejectsBadPaging() {
        assertEquals(
            emptyList<String>(),
            browsePage(listOf("a"), page = -1, pageSize = 10).items
        )
        assertEquals(
            emptyList<String>(),
            browsePage(listOf("a"), page = 0, pageSize = 0).items
        )
    }

    @Test
    fun songMetadataIsPlayableMusic() {
        val metadata = songMetadata(song("x"))
        assertEquals("Song x", metadata.title)
        assertTrue(metadata.isPlayable == true)
    }
}
