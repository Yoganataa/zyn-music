package me.yoganata.zyn.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSuggestionsTest {

    private fun artist(name: String, image: String = "img-$name") =
        ArtistSuggestion(name = name, imageUrl = image)

    @Test
    fun `merges genres in rounds and drops duplicates`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("A", "first"), artist("B"), artist("a", "second")),
                listOf(artist("C"), artist("B"))
            )
        )

        assertEquals(listOf("A", "C", "B"), result.map { it.name })
        assertEquals("first", result.first().imageUrl)
    }

    @Test
    fun `keeps every artist from every genre`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("A1"), artist("A2"), artist("A3")),
                listOf(artist("B1"), artist("B2"), artist("B3")),
                listOf(artist("C1"), artist("C2"), artist("C3"))
            )
        )

        assertEquals(
            listOf("A1", "B1", "C1", "A2", "B2", "C2", "A3", "B3", "C3"),
            result.map { it.name }
        )
    }

    @Test
    fun `names already seen are skipped when appending a page`() {
        val seen = mutableSetOf("a")
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("A"), artist("B")),
                listOf(artist("C"), artist("D"))
            ),
            seen = seen
        )

        assertEquals(listOf("C", "B", "D"), result.map { it.name })
        assertEquals(setOf("a", "b", "c", "d"), seen)
    }

    @Test
    fun `blank and untrimmed names are handled`() {
        val result = ArtistSuggestions.fromGenreArtists(
            genreArtists = listOf(
                listOf(artist("  "), artist(" Dua ", "image"), artist("Dua"))
            )
        )

        assertEquals(listOf("Dua"), result.map { it.name })
        assertEquals("image", result.single().imageUrl)
    }

    @Test
    fun `empty input returns nothing`() {
        assertEquals(
            emptyList<ArtistSuggestion>(),
            ArtistSuggestions.fromGenreArtists(emptyList())
        )
        assertEquals(
            emptyList<ArtistSuggestion>(),
            ArtistSuggestions.fromGenreArtists(listOf(emptyList()))
        )
    }

    private fun song(artist: String) = Song(
        videoId = "id-${artist.hashCode()}",
        title = "title",
        artist = artist,
        thumbnailUrl = "",
        durationSec = 0
    )

    @Test
    fun `song credits become trimmed distinct artist names`() {
        val result = ArtistSuggestions.fromSongs(
            listOf(
                song("Mahalini"),
                song("  Mahalini  "),
                song("Noah"),
                song("Unknown Artist"),
                song("   "),
                song("Tulus")
            )
        )

        assertEquals(listOf("Mahalini", "Noah", "Tulus"), result.map { it.name })
        assertEquals("", result.first().imageUrl)
    }

    @Test
    fun `no songs returns nothing`() {
        assertEquals(emptyList<ArtistSuggestion>(), ArtistSuggestions.fromSongs(emptyList()))
    }

    @Test
    fun `live search adds names the genre list does not have`() {
        val result = ArtistSuggestions.mergeSearch(
            suggestions = listOf(artist("Noah"), artist("NCT DREAM")),
            searchResults = listOf(
                artist("NCT", "nct-image"),
                artist("nct dream", "duplicate"),
                artist("NCT 127")
            ),
            query = "NCT"
        )

        assertEquals(listOf("NCT DREAM", "NCT", "NCT 127"), result.map { it.name })
        assertEquals("nct-image", result[1].imageUrl)
    }

    @Test
    fun `blank query keeps the genre list`() {
        val suggestions = listOf(artist("Noah"), artist("NCT"))
        assertEquals(
            suggestions,
            ArtistSuggestions.mergeSearch(suggestions, listOf(artist("Other")), "   ")
        )
    }
}
