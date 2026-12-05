package me.yoganata.zyn.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageTest {

    @Test
    fun `indonesian devices start in Indonesian`() {
        assertEquals(
            AppLanguage.INDONESIAN,
            AppLanguage.fromDeviceLocale(Locale.forLanguageTag("id-ID"))
        )
        assertEquals(
            AppLanguage.INDONESIAN,
            AppLanguage.fromDeviceLocale(Locale.forLanguageTag("in-ID"))
        )
    }

    @Test
    fun `other locales start in English`() {
        assertEquals(
            AppLanguage.ENGLISH,
            AppLanguage.fromDeviceLocale(Locale.forLanguageTag("en-US"))
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppLanguage.fromDeviceLocale(Locale.forLanguageTag("de-DE"))
        )
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromDeviceLocale(Locale.ROOT))
    }
}
