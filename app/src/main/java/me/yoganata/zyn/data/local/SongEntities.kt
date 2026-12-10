package me.yoganata.zyn.data.local

import me.yoganata.zyn.data.model.Song

/**
 * Maps a [Song] into the long-term stats row. Counters from [existing] are kept
 * so refreshing metadata never resets the local personalization signal.
 */
fun Song.toStatsEntity(
    now: Long,
    source: String?,
    existing: SongStatsEntity? = null,
    explicit: Boolean = true
): SongStatsEntity {
    val base = if (existing == null) {
        SongStatsEntity(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            durationSec = durationSec,
            playCount = 1,
            firstPlayedAt = now,
            lastPlayedAt = now,
            lastSource = source
        )
    } else {
        existing.copy(
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            durationSec = durationSec,
            playCount = existing.playCount + 1,
            firstPlayedAt = if (existing.firstPlayedAt > 0L) existing.firstPlayedAt else now,
            lastPlayedAt = now,
            lastSource = source
        )
    }
    return base.copy(
        explicitPlayCount = base.explicitPlayCount + if (explicit) 1 else 0,
        radioPlayCount = base.radioPlayCount + if (explicit) 0 else 1
    )
}

/** Maps a [Song] into the offline row stored after its audio file is saved. */
fun Song.toOfflineEntity(localPath: String): OfflineSongEntity = OfflineSongEntity(
    videoId = videoId,
    title = title,
    artist = artist,
    thumbnailUrl = thumbnailUrl,
    durationSec = durationSec,
    localPath = localPath
)

/** Maps a [Song] into a local favorite row. */
fun Song.toFavoriteEntity(addedAt: Long = System.currentTimeMillis()): FavoriteEntity =
    FavoriteEntity(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationSec = durationSec,
        addedAt = addedAt
    )

/** Maps a [Song] into a playback history row. */
fun Song.toHistoryEntity(playedAt: Long = System.currentTimeMillis()): HistoryEntity =
    HistoryEntity(
        videoId = videoId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationSec = durationSec,
        playedAt = playedAt
    )

/** Maps a [Song] into a playlist membership row. */
fun Song.toPlaylistSongEntity(
    playlistId: Long,
    position: Int = 0,
    addedAt: Long = System.currentTimeMillis()
): PlaylistSongEntity = PlaylistSongEntity(
    playlistId = playlistId,
    videoId = videoId,
    title = title,
    artist = artist,
    thumbnailUrl = thumbnailUrl,
    durationSec = durationSec,
    addedAt = addedAt,
    position = position
)
