package me.yoganata.zyn.data.model

import androidx.compose.runtime.Immutable

/**
 * Song model marked `@Immutable` so Jetpack Compose can skip unnecessary
 * recomposition in song lists (`LazyColumn`).
 *
 * @property videoId Unique YouTube Music video/song ID.
 * @property title Song title.
 * @property artist Artist or uploader name.
 * @property thumbnailUrl Cover image URL (bounded during Coil decode).
 * @property durationSec Song duration in seconds.
 * @property creditsBrowseId YouTube's opaque `MPTC…` id for the song credits
 *   dialog, captured from the row menu. It is not always the video id, and
 *   rows loaded from storage do not carry it, so the client can resolve it by
 *   search when the credits sheet opens.
 */
@Immutable
data class Song(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val creditsBrowseId: String? = null
)
