package me.yoganata.zyn.data.remote

import java.util.Locale

/**
 * Resolves the InnerTube `hl`/`gl` values from the device locale.
 *
 * YouTube rejects unsupported language tags and regions with HTTP 400, so both
 * values are validated against the supported sets. Unknown locales fall back to
 * English and the US, matching InnerTube's own defaults.
 */
object ContentLocale {

    fun language(locale: Locale = Locale.getDefault()): String {
        val tag = locale.toLanguageTag()
        if (tag in SUPPORTED_LANGUAGES) return tag
        val language = locale.language
        return if (language in SUPPORTED_LANGUAGES) language else "en"
    }

    fun country(locale: Locale = Locale.getDefault()): String {
        val country = locale.country.uppercase(Locale.ROOT)
        return if (country in SUPPORTED_COUNTRIES) country else "US"
    }

    /** Identifies the active content locale so stale Home caches can be dropped. */
    fun cacheKey(locale: Locale = Locale.getDefault()): String =
        "${language(locale)}|${country(locale)}"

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

    private val SUPPORTED_LANGUAGES = setOf(
        "af", "af-ZA", "am", "am-ET", "ar", "ar-EG", "as", "as-IN",
        "az", "be", "be-BY", "bg", "bg-BG", "bn", "bn-BD", "bs",
        "ca", "ca-ES", "cs", "cs-CZ", "da", "da-DK", "de", "de-DE",
        "el", "el-GR", "en", "en-AU", "en-GB", "en-IN", "en-US", "es",
        "es-419", "es-AR", "es-BO", "es-CL", "es-CO", "es-CR", "es-DO", "es-EC",
        "es-ES", "es-GT", "es-HN", "es-MX", "es-NI", "es-PA", "es-PE", "es-PR",
        "es-PY", "es-SV", "es-US", "es-UY", "es-VE", "et", "et-EE", "eu",
        "eu-ES", "fa", "fa-IR", "fi", "fi-FI", "fil", "fil-PH", "fr",
        "fr-CA", "fr-FR", "gl", "gl-ES", "gu", "gu-IN", "he", "he-IL",
        "hi", "hi-IN", "hr", "hr-HR", "hu", "hu-HU", "hy", "hy-AM",
        "id", "id-ID", "in", "is", "is-IS", "it", "it-IT", "iw",
        "ja", "ja-JP", "ka", "ka-GE", "kk", "kk-Cyrl-KZ", "kk-KZ", "km",
        "km-KH", "kn", "kn-IN", "ko", "ko-KR", "ky", "ky-KG", "lo",
        "lo-LA", "lt", "lt-LT", "lv", "lv-LV", "mk", "mk-MK", "ml",
        "ml-IN", "mn", "mn-MN", "mo", "mr", "mr-IN", "ms", "ms-MY",
        "my", "my-MM", "nb", "nb-NO", "ne", "ne-NP", "nl", "nl-NL",
        "no", "or", "or-IN", "pa", "pl", "pl-PL", "pt", "pt-BR",
        "pt-PT", "ro", "ro-RO", "ru", "ru-RU", "si", "si-LK", "sk",
        "sk-SK", "sl", "sl-SI", "sq", "sq-AL", "sr", "sr-Cyrl", "sr-Cyrl-RS",
        "sr-Latn", "sr-Latn-RS", "sv", "sv-SE", "sw", "sw-TZ", "ta", "ta-IN",
        "te", "te-IN", "th", "th-TH", "tl", "tr", "tr-TR", "uk",
        "uk-UA", "ur", "ur-PK", "uz", "vi", "vi-VN", "zh", "zh-CN",
        "zh-Hans", "zh-Hans-CN", "zh-Hant", "zh-Hant-HK", "zh-Hant-TW", "zh-HK", "zh-TW", "zu",
        "zu-ZA",
    )
}
