package me.yoganata.zyn.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ContentLocaleTest {

    @Test
    fun `supported country is used for the region`() {
        assertEquals("DE", ContentLocale.country(Locale.forLanguageTag("de-DE")))
        assertEquals("ID", ContentLocale.country(Locale.forLanguageTag("id-ID")))
        assertEquals("US", ContentLocale.country(Locale.forLanguageTag("en-US")))
    }

    @Test
    fun `unsupported or empty country falls back to US`() {
        assertEquals("US", ContentLocale.country(Locale.forLanguageTag("en-XX")))
        assertEquals("US", ContentLocale.country(Locale.ROOT))
    }

    @Test
    fun `cache key combines language and region`() {
        assertEquals(
            "id|ID",
            ContentLocale.cacheKey("id", Locale.forLanguageTag("id-ID"))
        )
        assertEquals(
            "en|US",
            ContentLocale.cacheKey("en", Locale.forLanguageTag("en-XX"))
        )
    }
}
