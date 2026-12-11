package me.yoganata.zyn.data.model

/**
 * Which explicit tracks the library shows.
 *
 * Mirrors the two switches other YouTube Music clients expose: hiding
 * explicit tracks, or showing only explicit tracks. [EXPLICIT_ONLY] wins
 * when both are stored, matching the reference clients.
 */
enum class ExplicitFilter {
    /** Show everything, explicit or not. */
    ALL,

    /** Hide tracks YouTube marks as explicit. */
    HIDE_EXPLICIT,

    /** Show only explicit tracks. */
    EXPLICIT_ONLY;

    /** True when a track with this explicit mark survives the filter. */
    fun allows(isExplicit: Boolean): Boolean = when (this) {
        ALL -> true
        HIDE_EXPLICIT -> !isExplicit
        EXPLICIT_ONLY -> isExplicit
    }

    companion object {
        /** Resolves the persisted pair of switches; explicit-only wins. */
        fun fromPreferences(hideExplicit: Boolean, explicitOnly: Boolean): ExplicitFilter =
            when {
                explicitOnly -> EXPLICIT_ONLY
                hideExplicit -> HIDE_EXPLICIT
                else -> ALL
            }
    }
}
