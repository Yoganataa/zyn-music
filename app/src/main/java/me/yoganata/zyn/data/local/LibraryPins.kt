package me.yoganata.zyn.data.local

/**
 * Stable keys and ordering for [LibraryPinEntity]. Playlist targets use the
 * local playlist id; albums and artists use their browse id, which survives a
 * backup and restore. The helpers stay free of Android APIs so the backup and
 * pin ordering can be unit tested.
 */
object LibraryPins {
    const val PLAYLIST = "playlist"
    const val ALBUM = "album"
    const val ARTIST = "artist"

    fun key(kind: String, targetId: String): String = "$kind:$targetId"

    fun playlistKey(playlistId: Long): String = key(PLAYLIST, playlistId.toString())

    fun albumKey(browseId: String): String = key(ALBUM, browseId)

    fun artistKey(browseId: String): String = key(ARTIST, browseId)

    /** Oldest pin first; the key breaks ties so the shelf never reshuffles. */
    fun sorted(pins: List<LibraryPinEntity>): List<LibraryPinEntity> =
        pins.sortedWith(compareBy({ it.pinnedAt }, { it.pinKey }))

    /** Returns a supported kind, or null for a row from a newer backup. */
    fun kindOrNull(value: String): String? = when (value) {
        PLAYLIST, ALBUM, ARTIST -> value
        else -> null
    }
}
