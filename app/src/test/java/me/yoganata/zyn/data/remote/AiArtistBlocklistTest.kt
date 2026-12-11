package me.yoganata.zyn.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiArtistBlocklistTest {

    @Test
    fun parseKeepsHandlesAndChannelIds() {
        val body = """
            @SomeArtist
            UC12345678901234567890
            random comment line
            @UPPERCASE

            UCshort
        """.trimIndent()
        val entries = AiArtistBlocklist.parse(body)
        assertEquals(
            setOf("@someartist", "uc12345678901234567890", "@uppercase"),
            entries
        )
    }

    @Test
    fun matchesByHandleIgnoringCaseAndSpace() {
        val entries = setOf("@someartist")
        assertTrue(
            AiArtistBlocklist.matches(entries, artistName = " SomeArtist ", channelId = null)
        )
        assertFalse(
            AiArtistBlocklist.matches(entries, artistName = "Other", channelId = null)
        )
    }

    @Test
    fun matchesByChannelId() {
        val entries = setOf("uc12345678901234567890")
        assertTrue(
            AiArtistBlocklist.matches(
                entries,
                artistName = "Anyone",
                channelId = "UC12345678901234567890"
            )
        )
        assertFalse(AiArtistBlocklist.matches(emptySet(), "Anyone", "UC12345678901234567890"))
    }
}
