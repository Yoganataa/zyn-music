package me.yoganata.zyn.data.remote

import java.util.Locale

/**
 * Resolves the InnerTube `gl` region from the device locale.
 *
 * The content language comes from the app language (`id`/`en`), so the UI and
 * the catalog stay in the same language. YouTube rejects unsupported regions
 * with HTTP 400, so [country] falls back to the US.
 */
object ContentLocale {

    fun country(locale: Locale = Locale.getDefault()): String {
        val country = locale.country.uppercase(Locale.ROOT)
        return if (country in SUPPORTED_COUNTRIES) country else "US"
    }

    /** Identifies the active content locale so stale Home caches can be dropped. */
    fun cacheKey(language: String, locale: Locale = Locale.getDefault()): String =
        "$language|${country(locale)}"

    private val SUPPORTED_COUNTRIES = setOf(
        "AE", "AM", "AR", "AT", "AU", "AZ", "BA", "BD",
        "BE", "BG", "BH", "BO", "BR", "BY", "CA", "CH",
        "CL", "CO", "CR", "CY", "CZ", "DE", "DK", "DO",
        "DZ", "EC", "EE", "EG", "ES", "FI", "FR", "GB",
        "GE", "GH", "GR", "GT", "HK", "HN", "HR", "HU",
        "ID", "IE", "IL", "IN", "IQ", "IS", "IT", "JM",
        "JO", "JP", "KE", "KH", "KR", "KW", "KZ", "LA",
        "LB", "LI", "LK", "LT", "LU", "LV", "LY", "MA",
        "MD", "ME", "MK", "MT", "MX", "MY", "NG", "NI",
        "NL", "NO", "NP", "NZ", "OM", "PA", "PE", "PG",
        "PH", "PK", "PL", "PR", "PT", "PY", "QA", "RO",
        "RS", "RU", "SA", "SE", "SG", "SI", "SK", "SN",
        "SV", "TH", "TN", "TR", "TW", "TZ", "UA", "UG",
        "US", "UY", "VE", "VN", "YE", "ZA", "ZW",
    )
}
