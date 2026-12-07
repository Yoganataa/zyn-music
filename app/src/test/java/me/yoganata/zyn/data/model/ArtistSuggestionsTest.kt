package me.yoganata.zyn.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSuggestionsTest {

    private fun artist(name: String, image: String = "img-$name") =
        ArtistSuggestion(name = name, imageUrl = image)

    @Test
    fun `artists follow genre order and drop duplicates`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("A", "first"), artist("B"), artist("a", "second")),
                listOf(artist("C"), artist("B"))
            ),
            perGenre = 3,
            limit = 10
        )

        assertEquals(listOf("A", "B", "C"), result.map { it.name })
        assertEquals("first", result.first().imageUrl)
    }

    @Test
    fun `one genre cannot take more than its share`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("A"), artist("B"), artist("C")),
                listOf(artist("D"))
            ),
            perGenre = 2,
            limit = 10
        )

        assertEquals(listOf("A", "B", "D"), result.map { it.name })
    }

    @Test
    fun `overall limit is respected`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("A"), artist("B")),
                listOf(artist("C"), artist("D"))
            ),
            perGenre = 2,
            limit = 3
        )

        assertEquals(listOf("A", "B", "C"), result.map { it.name })
    }

    @Test
    fun `blank and untrimmed names are handled`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("  "), artist(" Dua ", "image"), artist("Dua"))
            ),
            perGenre = 4,
            limit = 10
        )

        assertEquals(listOf("Dua"), result.map { it.name })
        assertEquals("image", result.single().imageUrl)
    }

    @Test
    fun `non-positive limits return nothing`() {
        val artists = listOf(listOf(artist("A")))

        assertEquals(
            emptyList<ArtistSuggestion>(),
            ArtistSuggestions.fromGenreArtists(artists, 0, 10)
        )
        assertEquals(
            emptyList<ArtistSuggestion>(),
            ArtistSuggestions.fromGenreArtists(artists, 2, 0)
        )
    }
}
