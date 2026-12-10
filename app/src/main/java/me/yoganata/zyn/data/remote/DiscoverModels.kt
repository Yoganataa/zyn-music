package me.yoganata.zyn.data.remote

import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song

/**
 * What `FEmusic_new_releases` returns: a mixed "Album & single" carousel and a
 * "Music videos" carousel. Both are live YouTube data; the page has no
 * continuation.
 */
data class NewReleases(
    val albums: List<CollectionSummary>,
    val videos: List<Song>
)

/** One country in the charts picker; [code] is the two-letter form value. */
data class ChartCountry(
    val code: String,
    val label: String
)

/**
 * One carousel on the charts page. A shelf holds playlists (video, genre, or
 * language charts) or artists; regions add their own shelves, so the UI renders
 * the list in the order YouTube returned it.
 */
data class ChartShelf(
    val title: String,
    val playlists: List<PlaylistSummary> = emptyList(),
    val artists: List<CollectionSummary> = emptyList()
)

/** `FEmusic_charts` after a country has been selected. */
data class ChartsPage(
    val selectedCountryCode: String,
    val selectedCountryLabel: String,
    val countries: List<ChartCountry>,
    val shelves: List<ChartShelf>
)
