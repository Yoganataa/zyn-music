package me.yoganata.zyn.util

/**
 * Reusable time-formatting helpers used by the UI and the InnerTube parsers.
 */
object Formatters {

    /**
     * Formats a duration in seconds as `M:SS` or `H:MM:SS`.
     *
     * @param seconds Number of seconds (negative values are treated as 0).
     * @return Formatted time string, for example `"4:21"`.
     */
    fun formatSeconds(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, secs)
        } else {
            "%d:%02d".format(minutes, secs)
        }
    }

    /**
     * Formats a byte count for storage rows: `84.0 MB`, `1.2 GB`, or
     * `640 KB` under a megabyte.
     */
    fun fileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f GB", safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }

    /**
     * Converts a duration string (`"4:21"` or `"1:02:15"`) to total seconds.
     *
     * @param text Duration text from an InnerTube response.
     * @return Total seconds, or `0L` when the format is invalid.
     */
    fun parseDurationSeconds(text: String): Long {
        val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
        if (parts.any { it < 0L }) return 0L
        return when (parts.size) {
            2 -> parts[0] * 60L + parts[1]
            3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
            else -> 0L
        }
    }

    private val thumbSizeRegex = Regex("([?&=])w\\d+-h\\d+")

    /**
     * Replaces the YouTube thumbnail size parameter (`=w120-h120`) with [sizePx].
     * Used to fetch high-resolution artwork only for the full player and
     * notification, while song lists keep small images to save data.
     */
    fun thumbnailUrlFor(url: String, sizePx: Int): String =
        thumbnailUrlFor(url, sizePx, sizePx)

    /**
     * Replaces the thumbnail size with an explicit [widthPx] × [heightPx].
     * Artist banners are 12:5, so asking for a square would crop the photo.
     */
    fun thumbnailUrlFor(url: String, widthPx: Int, heightPx: Int): String {
        if (url.isBlank()) return url
        return thumbSizeRegex.replace(url) { match ->
            "${match.groupValues[1]}w${widthPx}-h${heightPx}"
        }
    }
}
