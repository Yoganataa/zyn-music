package me.yoganata.zyn.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ContentLocaleTest {

    @Test
    fun `supported locale keeps its language tag`() {
        assertEquals("de-DE", ContentLocale.language(Locale.forLanguageTag("de-DE")))
        assertEquals("id-ID", ContentLocale.language(Locale.forLanguageTag("id-ID")))
        assertEquals("en-GB", ContentLocale.language(Locale.forLanguageTag("en-GB")))
    }

    @Test
    fun `language-only locale keeps the language`() {
        assertEquals("de", ContentLocale.language(Locale.forLanguageTag("de")))
    }

    @Test
    fun `unsupported language falls back to English`() {
        assertEquals("en", ContentLocale.language(Locale.forLanguageTag("xx-YY")))
        assertEquals("en", ContentLocale.language(Locale.ROOT))
    }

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
            "id-ID|ID",
            ContentLocale.cacheKey(Locale.forLanguageTag("id-ID"))
        )
        assertEquals(
            "en|US",
            ContentLocale.cacheKey(Locale.forLanguageTag("en-XX"))
        )
    }
}
