package me.yoganata.zyn.data.model

/**
 * Home chip helpers.
 *
 * The chips themselves come from YouTube Music's Home feed, so their labels,
 * browse params, and feeds already follow the user's content language and
 * region. This mapper only trims the cloud for display and provides search
 * fallbacks for the few moments when the feed has not arrived yet.
 */
object HomeChipMapper {

    /** The Home chip cloud can be long; keep the row scannable. */
    const val DISPLAY_LIMIT = 6

    /**
     * Keeps YouTube's own chips in their original order. Duplicate labels with
     * the same params are already removed by the parser.
     */
    fun forDisplay(source: List<HomeChip>): List<HomeChip> = source
        .asSequence()
        .filter { it.label.isNotBlank() }
        .distinctBy { it.id }
        .take(DISPLAY_LIMIT)
        .toList()

    /** Fallback search for the "chill" quick mix when the feed is not ready. */
    fun chillQuery(language: String): String =
        if (isIndonesian(language)) "lagu santai" else "chill songs"

    /** Fallback search for the "energetic" mood. */
    fun energeticQuery(language: String): String =
        if (isIndonesian(language)) "lagu semangat" else "energetic songs"

    /** Fallback search for the "heartbreak" mood. */
    fun heartbreakQuery(language: String): String =
        if (isIndonesian(language)) "lagu galau" else "heartbreak songs"

    /** Fallback search for the "focus" mood. */
    fun focusQuery(language: String): String =
        if (isIndonesian(language)) "musik fokus" else "focus music"

    /** Fallback search for the "trending" quick mix. */
    fun trendingQuery(language: String): String =
        if (isIndonesian(language)) "musik trending" else "trending music"

    private fun isIndonesian(language: String): Boolean =
        language == "id" || language == "in" ||
            language.startsWith("id-") || language.startsWith("in-")
}
