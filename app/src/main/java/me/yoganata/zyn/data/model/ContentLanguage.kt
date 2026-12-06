package me.yoganata.zyn.data.model

/** Helpers for the app content language used by localized search fallbacks. */
object ContentLanguage {

    /** True for Indonesian, including legacy `in` tags and regional variants. */
    fun isIndonesian(code: String): Boolean =
        code == "id" || code == "in" ||
            code.startsWith("id-") || code.startsWith("in-")
}
