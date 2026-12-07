package me.yoganata.zyn.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSuggestionsTest {

    private fun song(artist: String, id: String = artist) = Song(
        videoId = id,
        title = "Song",
        artist = artist,
        thumbnailUrl = "",
        durationSec = 180
    )

    @Test
    fun `artists follow genre order and drop duplicates`() {
        val result = ArtistSuggestions.fromGenreSongs(
            genreSongs = listOf(
                listOf(song("A", "1"), song("B", "2"), song("a", "3")),
                listOf(song("C", "4"), song("B", "5"))
            ),
            perGenre = 3,
            limit = 10
        )

        assertEquals(listOf("A", "B", "C"), result)
    }

    @Test
    fun `one genre cannot take more than its share`() {
        val result = ArtistSuggestions.fromGenreSongs(
            genreSongs = listOf(
                listOf(song("A", "1"), song("B", "2"), song("C", "3")),
                listOf(song("D", "4"))
            ),
            perGenre = 2,
            limit = 10
        )

        assertEquals(listOf("A", "B", "D"), result)
    }

    @Test
    fun `overall limit is respected`() {
        val result = ArtistSuggestions.fromGenreSongs(
            genreSongs = listOf(
                listOf(song("A", "1"), song("B", "2")),
                listOf(song("C", "3"), song("D", "4"))
            ),
            perGenre = 2,
            limit = 3
        )

        assertEquals(listOf("A", "B", "C"), result)
    }

    @Test
    fun `blank and untrimmed artists are handled`() {
        val result = ArtistSuggestions.fromGenreSongs(
            genreSongs = listOf(
                listOf(song("  "), song(" Dua ", "2"), song("Dua", "3"))
            ),
            perGenre = 4,
            limit = 10
        )

        assertEquals(listOf("Dua"), result)
    }

    @Test
    fun `non-positive limits return nothing`() {
        val songs = listOf(listOf(song("A")))

        assertEquals(emptyList<String>(), ArtistSuggestions.fromGenreSongs(songs, 0, 10))
        assertEquals(emptyList<String>(), ArtistSuggestions.fromGenreSongs(songs, 2, 0))
    }
}
