package me.yoganata.zyn.data.model

/**
 * A playlist row returned by YouTube Music search. The browse id points at the
 * full playlist page and is kept opaque so both editorial and community
 * playlists open the same way.
 */
data class PlaylistSummary(
    val browseId: String,
    val title: String,
    val author: String,
    val subtitle: String,
    val thumbnailUrl: String
)
