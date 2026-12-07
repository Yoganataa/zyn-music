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
 * Order follows the selected genres, then the search results, so one genre
 * cannot crowd out the others. Names are trimmed and deduplicated without
 * regard to case; blank names are skipped.
 */
object ArtistSuggestions {

    /**
     * @param genreArtists Search hits for each selected genre, in selection order.
     * @param perGenre Maximum number of artists taken from one genre.
     * @param limit Overall suggestion limit.
     */
    fun fromGenreArtists(
        genreArtists: List<List<ArtistSuggestion>>,
        perGenre: Int,
        limit: Int
    ): List<ArtistSuggestion> {
        if (perGenre <= 0 || limit <= 0) return emptyList()
        val result = ArrayList<ArtistSuggestion>()
        val seen = HashSet<String>()
        for (artists in genreArtists) {
            var taken = 0
            for (artist in artists) {
                val name = artist.name.trim()
                if (name.isEmpty() || !seen.add(name.lowercase())) continue
                result += artist.copy(name = name)
                taken += 1
                if (taken >= perGenre || result.size >= limit) break
            }
            if (result.size >= limit) break
        }
        return result
    }
}
