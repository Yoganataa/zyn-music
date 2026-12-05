package me.yoganata.zyn.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeChipMapperTest {

    @Test
    fun `display keeps YouTube chips in order and limits the row`() {
        val chips = (1..8).map { index ->
            HomeChip(
                id = "id$index",
                label = "Chip $index",
                browseId = "browse",
                params = "params$index"
            )
        }

        val result = HomeChipMapper.forDisplay(chips)

        assertEquals(HomeChipMapper.DISPLAY_LIMIT, result.size)
        assertEquals("Chip 1", result.first().label)
        assertEquals("params1", result.first().params)
    }

    @Test
    fun `blank labels and duplicate ids are removed`() {
        val chips = listOf(
            HomeChip(id = "a", label = "Chill", params = "p1"),
            HomeChip(id = "a", label = "Duplicate", params = "p2"),
            HomeChip(id = "b", label = "  "),
            HomeChip(id = "c", label = "Focus", params = "p3")
        )

        val result = HomeChipMapper.forDisplay(chips)

        assertEquals(listOf("Chill", "Focus"), result.map { it.label })
    }

    @Test
    fun `fallback queries follow the content language`() {
        assertEquals("lagu santai", HomeChipMapper.chillQuery("id"))
        assertEquals("lagu santai", HomeChipMapper.chillQuery("id-ID"))
        assertEquals("chill songs", HomeChipMapper.chillQuery("en"))
        assertEquals("musik trending", HomeChipMapper.trendingQuery("id"))
        assertEquals("trending music", HomeChipMapper.trendingQuery("de"))
    }
}
