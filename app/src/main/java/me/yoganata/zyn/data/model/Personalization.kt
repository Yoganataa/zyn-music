package me.yoganata.zyn.data.model

/**
 * Local recommendation exploration level.
 *
 * [FAMILIAR] prioritizes known artists, [BALANCED] mixes both, and [DISCOVER]
 * gives new artists more room.
 */
enum class DiscoveryLevel {
    FAMILIAR,
    BALANCED,
    DISCOVER
}

/**
 * Local playback statistics for one song. Used by
 * [me.yoganata.zyn.data.personalization.RecommendationEngine] to score taste
 * without sending any data over the network.
 *
 * @property song Song metadata.
 * @property playCount How many times the song was started.
 * @property totalPlayedMs Total time actually played.
 * @property completedCount How many times the song completed (≥85% of duration).
 * @property skipCount How many times the song was skipped before 30% of duration.
 * @property firstPlayedAt First playback time.
 * @property lastPlayedAt Most recent playback time.
 * @property explicitPlayCount Starts chosen by the user (not radio autoplay).
 * @property radioPlayCount Starts that came from the radio chain.
 */
data class ArtistPlayStat(
    val name: String,
    val plays: Int,
    val totalPlayedMs: Long
)

data class PlayStat(
    val song: Song,
    val playCount: Int,
    val totalPlayedMs: Long,
    val completedCount: Int,
    val skipCount: Int,
    val firstPlayedAt: Long,
    val lastPlayedAt: Long,
    val explicitPlayCount: Int = 0,
    val radioPlayCount: Int = 0
)

/**
 * One Home recommendation row. The title is not stored here so it can be
 * localized when rendered; [id], [artist], and [genre] are the display keys.
 *
 * @property id Stable row type from [PersonalRowIds].
 * @property artist Artist name for an artist row, or `null`.
 * @property genre Stable [Genre] id for a genre row, or `null`.
 * @property songs Songs shown in the row.
 */
data class PersonalRow(
    val id: String,
    val artist: String? = null,
    val genre: String? = null,
    val songs: List<Song>
)

/** Recommendation row IDs known to the UI. */
object PersonalRowIds {
    const val QUICK_PICKS = "quick_picks"
    const val FOR_YOU = "for_you"
    const val TOP = "top"
    const val FORGOTTEN = "forgotten"
    const val ARTIST = "artist"
    const val GENRE = "genre"
}
