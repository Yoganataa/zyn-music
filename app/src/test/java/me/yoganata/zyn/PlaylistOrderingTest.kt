package me.yoganata.zyn

import me.yoganata.zyn.data.local.PlaylistEntity
import me.yoganata.zyn.data.local.PlaylistSongEntity
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.local.orderedSongs
import org.junit.Assert.assertEquals
import org.junit.Test

/** Playlist rows must follow the saved position, not Room's row order. */
class PlaylistOrderingTest {

    @Test
    fun orderedSongs_sortsBySavedPosition() {
        val playlist = playlistWith(
            song("c", position = 2, addedAt = 3L),
            song("a", position = 0, addedAt = 1L),
            song("b", position = 1, addedAt = 2L)
        )

        assertEquals(
            listOf("a", "b", "c"),
            playlist.orderedSongs().map { it.videoId }
        )
    }

    @Test
    fun orderedSongs_usesAddedAtWhenPositionsMatch() {
        val playlist = playlistWith(
            song("newer", position = 0, addedAt = 20L),
            song("older", position = 0, addedAt = 10L)
        )

        assertEquals(
            listOf("older", "newer"),
            playlist.orderedSongs().map { it.videoId }
        )
    }

    private fun playlistWith(vararg songs: PlaylistSongEntity): PlaylistWithSongs =
        PlaylistWithSongs(
            playlist = PlaylistEntity(playlistId = 1L, name = "Test"),
            songs = songs.toList()
        )

    private fun song(videoId: String, position: Int, addedAt: Long): PlaylistSongEntity =
        PlaylistSongEntity(
            playlistId = 1L,
            videoId = videoId,
            title = videoId,
            artist = "Artist",
            thumbnailUrl = "",
            durationSec = 200L,
            addedAt = addedAt,
            position = position
        )
}
