package me.yoganata.zyn

import me.yoganata.zyn.data.local.LibraryPinEntity
import me.yoganata.zyn.data.local.LibraryPins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for pin keys, ordering, and backup kind parsing. */
class LibraryPinsTest {

    @Test
    fun keysSeparateTheSameIdAcrossKinds() {
        assertEquals("playlist:7", LibraryPins.playlistKey(7L))
        assertEquals("album:MPRE1", LibraryPins.albumKey("MPRE1"))
        assertEquals("artist:UC1", LibraryPins.artistKey("UC1"))
        assertEquals("playlist:MPRE1", LibraryPins.key(LibraryPins.PLAYLIST, "MPRE1"))
    }

    @Test
    fun sortedPutsTheOldestPinFirstAndBreaksTiesByKey() {
        val pins = listOf(
            LibraryPinEntity("artist:UC2", LibraryPins.ARTIST, "UC2", pinnedAt = 20L),
            LibraryPinEntity("album:MPRE2", LibraryPins.ALBUM, "MPRE2", pinnedAt = 10L),
            LibraryPinEntity("album:MPRE1", LibraryPins.ALBUM, "MPRE1", pinnedAt = 10L)
        )

        assertEquals(
            listOf("album:MPRE1", "album:MPRE2", "artist:UC2"),
            LibraryPins.sorted(pins).map { it.pinKey }
        )
    }

    @Test
    fun kindOrNullKeepsSupportedKindsOnly() {
        assertEquals(LibraryPins.PLAYLIST, LibraryPins.kindOrNull("playlist"))
        assertEquals(LibraryPins.ALBUM, LibraryPins.kindOrNull("album"))
        assertEquals(LibraryPins.ARTIST, LibraryPins.kindOrNull("artist"))
        assertNull(LibraryPins.kindOrNull("song"))
        assertNull(LibraryPins.kindOrNull(""))
    }
}
