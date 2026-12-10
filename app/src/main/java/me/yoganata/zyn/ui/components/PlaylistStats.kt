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
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val duration = when {
        hours <= 0L -> stringResource(R.string.duration_minutes, minutes.coerceAtLeast(1L))
        minutes <= 0L -> stringResource(R.string.duration_hours, hours)
        else -> stringResource(R.string.duration_hours_minutes, hours, minutes)
    }
    return "$count · $duration"
}
