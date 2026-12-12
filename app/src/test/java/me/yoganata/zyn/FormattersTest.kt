package me.yoganata.zyn

import me.yoganata.zyn.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for duration formatting and parsing utilities in [Formatters]. */
class FormattersTest {

    @Test
    fun formatSeconds_formatsMinutesAndHoursCorrectly() {
        assertEquals("0:00", Formatters.formatSeconds(0))
        assertEquals("0:00", Formatters.formatSeconds(-5))
        assertEquals("4:21", Formatters.formatSeconds(261))
        assertEquals("1:01:05", Formatters.formatSeconds(3665))
    }

    @Test
    fun parseDurationSeconds_parsesValidAndInvalidStrings() {
        assertEquals(261L, Formatters.parseDurationSeconds("4:21"))
        assertEquals(3665L, Formatters.parseDurationSeconds("1:01:05"))
        assertEquals(0L, Formatters.parseDurationSeconds("invalid"))
        assertEquals(0L, Formatters.parseDurationSeconds("-1:20"))
    }

    @Test
    fun thumbnailUrlFor_replacesOnlyTheSizeParameter() {
        assertEquals(
            "https://x/y=w544-h544-l90-rj",
            Formatters.thumbnailUrlFor("https://x/y=w120-h120-l90-rj", 544)
        )
        assertEquals("https://x/y", Formatters.thumbnailUrlFor("https://x/y", 544))
        assertEquals("", Formatters.thumbnailUrlFor("", 544))
        assertEquals(
            "https://x/y=w720-h300-l90-rj",
            Formatters.thumbnailUrlFor("https://x/y=w120-h120-l90-rj", 720, 300)
        )
    }

    @Test
    fun thumbnailUrlFor_swapsVideoRenditionsAndKeepsTheQuery() {
        val base = "https://i.ytimg.com/vi/abc/hqdefault.jpg?sqp=1&rs=2"
        assertEquals(
            "https://i.ytimg.com/vi/abc/mqdefault.jpg?sqp=1&rs=2",
            Formatters.thumbnailUrlFor(base, 132)
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc/hqdefault.jpg?sqp=1&rs=2",
            Formatters.thumbnailUrlFor(base, 360)
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc/sddefault.jpg?sqp=1&rs=2",
            Formatters.thumbnailUrlFor(base, 544)
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc/maxresdefault.jpg?sqp=1&rs=2",
            Formatters.thumbnailUrlFor(base, 720)
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc/maxresdefault.jpg",
            Formatters.thumbnailUrlFor("https://i.ytimg.com/vi/abc/sddefault.jpg", 1080)
        )
    }

    @Test
    fun thumbnailCandidates_fallBackToSmallerRenditions() {
        assertEquals(
            listOf(
                "https://i.ytimg.com/vi/abc/maxresdefault.jpg?sqp=1",
                "https://i.ytimg.com/vi/abc/sddefault.jpg?sqp=1",
                "https://i.ytimg.com/vi/abc/hqdefault.jpg?sqp=1",
                "https://i.ytimg.com/vi/abc/mqdefault.jpg?sqp=1"
            ),
            Formatters.thumbnailCandidates("https://i.ytimg.com/vi/abc/maxresdefault.jpg?sqp=1")
        )
        assertEquals(
            listOf(
                "https://i.ytimg.com/vi/abc/hqdefault.jpg",
                "https://i.ytimg.com/vi/abc/mqdefault.jpg"
            ),
            Formatters.thumbnailCandidates("https://i.ytimg.com/vi/abc/hqdefault.jpg")
        )
        assertEquals(
            listOf("https://x/y=w120-h120"),
            Formatters.thumbnailCandidates("https://x/y=w120-h120")
        )
    }
}
