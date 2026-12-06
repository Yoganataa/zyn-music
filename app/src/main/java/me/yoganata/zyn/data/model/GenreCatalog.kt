package me.yoganata.zyn.data.model

/**
 * Optional onboarding genres. Only the query is local; the songs that become
 * recommendation seeds still come from YouTube search and radio.
 */
enum class Genre(
    val id: String,
    private val indonesianQuery: String,
    private val englishQuery: String
) {
    POP("pop", "lagu pop populer", "popular pop songs"),
    POP_INDONESIA("pop_indonesia", "pop indonesia populer", "popular indonesian pop"),
    DANGDUT("dangdut", "dangdut populer", "popular dangdut songs"),
    ROCK("rock", "lagu rock populer", "popular rock songs"),
    INDIE("indie", "lagu indie populer", "popular indie songs"),
    HIP_HOP("hip_hop", "lagu hip hop populer", "popular hip hop songs"),
    RNB("rnb", "lagu r&b populer", "popular r&b songs"),
    JAZZ("jazz", "lagu jazz populer", "popular jazz songs"),
    KPOP("kpop", "kpop populer", "popular kpop songs"),
    JPOP("jpop", "jpop populer", "popular jpop songs"),
    EDM("edm", "edm populer", "popular edm songs"),
    ACOUSTIC("acoustic", "lagu akustik populer", "popular acoustic songs"),
    LOFI("lofi", "musik lofi", "lofi music");

    /** Search term for the active content language. */
    fun query(language: String): String =
        if (ContentLanguage.isIndonesian(language)) indonesianQuery else englishQuery
}

/** Genre ids stored in preferences and the setup flow. */
object GenreCatalog {

    /** Keep the network and seed budget bounded. */
    const val MAX_SELECTED = 3

    val all: List<Genre> = Genre.entries

    fun byId(id: String): Genre? = all.firstOrNull { it.id == id }

    /** Removes unknown ids, duplicates, and anything over the selection limit. */
    fun sanitize(ids: List<String>): List<String> = ids
        .asSequence()
        .map { it.trim() }
        .filter { byId(it) != null }
        .distinct()
        .take(MAX_SELECTED)
        .toList()
}
