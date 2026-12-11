package me.yoganata.zyn.player

/**
 * Stable identities for lists that can become the playback queue. The key lets
 * the playlist screen tell whether its Play button should toggle the queue that
 * is already playing or start a new one; the display label is not enough
 * because two playlists can share a title.
 */
object QueueSourceKey {
    const val FAVORITES = "favorites"
    const val OFFLINE = "offline"
    const val HISTORY = "history"

    fun localPlaylist(id: Long): String = "local:$id"

    fun remotePlaylist(browseId: String): String = "remote:$browseId"

    /** The full artist page queue keyed by the artist's `UC` browse id. */
    fun remoteArtist(browseId: String): String = "artist:$browseId"

    /** A radio queue seeded by one song, so Play can tell it is already active. */
    fun radio(seedVideoId: String): String = "radio:$seedVideoId"

    /** The device-local library queue, so Play can tell it is already active. */
    const val LOCAL_LIBRARY = "local_library"
}
