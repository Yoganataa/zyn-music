package me.yoganata.zyn.data.model

/**
 * Maps YouTube Home chips (for example "Chill", "Energize") to the five chips
 * shown in the Zyn design. A chip that is not mapped still has [HomeChip.query]
 * as a search fallback, so the mood row is never empty.
 */
object HomeChipMapper {

    private data class DisplayMood(
        val label: String,
        val keywords: List<String>,
        val query: String
    )

    private val moods = listOf(
        DisplayMood("Santai", listOf("bersantai", "santai", "relaksasi"), "lagu santai indonesia"),
        DisplayMood("Semangat", listOf("energi", "semangat", "olahraga", "pesta"), "lagu semangat indonesia"),
        DisplayMood("Galau", listOf("sedih", "galau", "romansa"), "lagu galau indonesia"),
        DisplayMood("Fokus", listOf("fokus", "belajar"), "musik fokus"),
        DisplayMood("Dangdut", listOf("dangdut"), "dangdut terbaru")
    )

    fun toDisplayChips(source: List<HomeChip>): List<HomeChip> = moods.map { mood ->
        val match = source.firstOrNull { chip ->
            mood.keywords.any { keyword -> chip.label.contains(keyword, ignoreCase = true) }
        }
        HomeChip(
            id = mood.label,
            label = mood.label,
            browseId = match?.browseId,
            params = match?.params,
            query = if (match?.params.isNullOrBlank()) mood.query else null
        )
    }

    /** Extra chip for the "Indonesian pop today" quick action. */
    fun popIndonesiaChip(): HomeChip = HomeChip(
        id = "Pop Indonesia",
        label = "Pop Indonesia",
        query = "pop indonesia terbaru"
    )
}
