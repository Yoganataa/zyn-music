package me.yoganata.zyn.data.model

/**
 * Builds the artist list shown during setup from per-genre search results.
 *
 * Order follows the selected genres, then the search results, so one genre
 * cannot crowd out the others. Names are trimmed and deduplicated without
 * regard to case; blank uploader names are skipped.
 */
object ArtistSuggestions {

    /**
     * @param genreSongs Search hits for each selected genre, in selection order.
     * @param perGenre Maximum number of artists taken from one genre.
     * @param limit Overall suggestion limit.
     */
    fun fromGenreSongs(
        genreSongs: List<List<Song>>,
        perGenre: Int,
        limit: Int
    ): List<String> {
        if (perGenre <= 0 || limit <= 0) return emptyList()
        val result = LinkedHashSet<String>()
        val seen = HashSet<String>()
        for (songs in genreSongs) {
            var taken = 0
            for (song in songs) {
                val name = song.artist.trim()
                if (name.isEmpty() || !seen.add(name.lowercase())) continue
                result += name
                taken += 1
                if (taken >= perGenre || result.size >= limit) break
            }
            if (result.size >= limit) break
        }
        return result.toList()
    }
}
