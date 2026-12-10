package me.yoganata.zyn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import me.yoganata.zyn.R

/**
 * "12 songs · 48 min" for a playlist or collection header. The duration is
 * omitted when the list has not reported any lengths yet, so the subtitle never
 * reads "0 min".
 */
@Composable
internal fun playlistStatsText(songCount: Int, totalSeconds: Long): String {
    val count = pluralStringResource(R.plurals.playlist_song_count, songCount, songCount)
    if (totalSeconds <= 0L) return count
    val minutes = if (totalSeconds < 60L) 1L else totalSeconds / 60L
    return "$count · ${durationMinutesText(minutes)}"
}

/** "1 h 5 min" from whole minutes; zero minutes still reads as "0 min". */
@Composable
internal fun durationMinutesText(totalMinutes: Long): String {
    val minutes = totalMinutes.coerceAtLeast(0L)
    val hours = minutes / 60L
    val rest = minutes % 60L
    return when {
        hours <= 0L -> stringResource(R.string.duration_minutes, minutes)
        rest == 0L -> stringResource(R.string.duration_hours, hours)
        else -> stringResource(R.string.duration_hours_minutes, hours, rest)
    }
}
