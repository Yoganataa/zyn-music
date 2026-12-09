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
     * Reads the lead artist from each song row. YouTube's artist filter often
     * ends after one page, while the matching song search has more names, so
     * the picker uses this as a second, still dynamic source.
     */
    fun fromSongs(songs: List<Song>): List<ArtistSuggestion> {
        val seen = HashSet<String>()
        val result = ArrayList<ArtistSuggestion>()
        for (song in songs) {
            val name = song.artist.trim()
            if (name.isEmpty() || name.equals("Unknown Artist", ignoreCase = true)) continue
            if (!seen.add(name.lowercase())) continue
            result += ArtistSuggestion(name)
        }
        return result
    }

    /**
     * Merges the local genre suggestions with a live artist search for
     * [query]. Local matches stay first so a row that already has a profile
     * image keeps it; names are deduplicated without regard to case. A blank
     * query returns [suggestions] unchanged.
     */
    fun mergeSearch(
        suggestions: List<ArtistSuggestion>,
        searchResults: List<ArtistSuggestion>,
        query: String
    ): List<ArtistSuggestion> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return suggestions
        val seen = HashSet<String>()
        val result = ArrayList<ArtistSuggestion>()
        for (artist in suggestions) {
            val name = artist.name.trim()
            if (!name.contains(trimmed, ignoreCase = true)) continue
            if (!seen.add(name.lowercase())) continue
            result += artist.copy(name = name)
        }
        for (artist in searchResults) {
            val name = artist.name.trim()
            if (name.isEmpty() || !seen.add(name.lowercase())) continue
            result += artist.copy(name = name)
        }
        return result
    }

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
