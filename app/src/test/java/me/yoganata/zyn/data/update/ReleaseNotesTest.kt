package me.yoganata.zyn.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    @Test
    fun `headings and bullets become plain lines`() {
        val notes = """
            ### Added

            - Local Quick Picks built from the last 30 days of plays.
            - Paged artist suggestions.
        """.trimIndent()

        val lines = parseReleaseNotes(notes)

        assertEquals(3, lines.size)
        assertEquals("Added", lines[0].text)
        assertTrue(lines[0].heading)
        assertEquals("Local Quick Picks built from the last 30 days of plays.", lines[1].text)
        assertTrue(lines[1].bullet)
        assertEquals("Paged artist suggestions.", lines[2].text)
        assertTrue(lines[2].bullet)
    }

    @Test
    fun `wrapped bullet text is joined into one line`() {
        val notes = """
            - Home seeds follow recent plays, top plays, and favorites, matching
              stable players. Genres and artists are cold-start signals.
        """.trimIndent()

        val lines = parseReleaseNotes(notes)

        assertEquals(1, lines.size)
        assertEquals(
            "Home seeds follow recent plays, top plays, and favorites, matching " +
                "stable players. Genres and artists are cold-start signals.",
            lines[0].text
        )
        assertTrue(lines[0].bullet)
    }

    @Test
    fun `plain text and blank lines are preserved as paragraphs`() {
        val notes = "Playback fix\n\nSecond paragraph"

        val lines = parseReleaseNotes(notes)

        assertEquals(2, lines.size)
        assertEquals("Playback fix", lines[0].text)
        assertEquals("Second paragraph", lines[1].text)
        assertTrue(!lines[0].bullet && !lines[0].heading)
    }

    @Test
    fun `blank notes produce no lines`() {
        assertTrue(parseReleaseNotes("  \n\n ").isEmpty())
    }
}
