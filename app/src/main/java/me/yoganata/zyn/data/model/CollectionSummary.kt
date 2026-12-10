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
