package me.yoganata.zyn.data.model

/**
 * One artist row in the setup or Settings picker.
 *
 * @property name Display name from the artist search result.
 * @property imageUrl Square profile image, or blank when the result has none.
 */
data class ArtistSuggestion(
    val name: String,
    val imageUrl: String = ""
)

/**
 * Builds the artist list shown during setup from per-genre artist search
 * results.
 *
 * Results are merged in rounds: the first artist of each genre, then the
 * second, and so on, so every selected genre is visible from the top. Names
 * are trimmed and deduplicated without regard to case; blank names are
 * skipped. The list is never truncated here; the picker keeps paging until
 * YouTube Music runs out of matches.
 */
object ArtistSuggestions {

    /**
     * @param genreArtists Search hits for each selected genre, in selection order.
     * @param seen Lowercase names already shown; new names are added to it.
     */
    fun fromGenreArtists(
        genreArtists: List<List<ArtistSuggestion>>,
        seen: MutableSet<String> = HashSet()
    ): List<ArtistSuggestion> {
        val result = ArrayList<ArtistSuggestion>()
        val longest = genreArtists.maxOfOrNull { it.size } ?: 0
        for (index in 0 until longest) {
            for (artists in genreArtists) {
                val artist = artists.getOrNull(index) ?: continue
                val name = artist.name.trim()
                if (name.isEmpty() || !seen.add(name.lowercase())) continue
                result += artist.copy(name = name)
            }
        }
        return result
    }
}
