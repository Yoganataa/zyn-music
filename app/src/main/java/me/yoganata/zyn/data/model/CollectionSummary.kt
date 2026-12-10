package me.yoganata.zyn.data.model

/**
 * An album or artist row from a YouTube Music search. The browse id is kept
 * opaque: albums open their browse page, artists open their top songs.
 */
data class CollectionSummary(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val kind: Kind
) {
    enum class Kind { ALBUM, ARTIST }
}

/**
 * The same card in the shape the remote detail page opens. Albums and artists
 * keep their own kind on the detail state; this only carries the header data.
 */
fun CollectionSummary.asPlaylistSummary(): PlaylistSummary = PlaylistSummary(
    browseId = browseId,
    title = title,
    author = subtitle,
    subtitle = subtitle,
    thumbnailUrl = thumbnailUrl
)
