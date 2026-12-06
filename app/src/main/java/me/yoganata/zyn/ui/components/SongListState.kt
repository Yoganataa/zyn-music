package me.yoganata.zyn.ui.components

import androidx.compose.runtime.Immutable

/**
 * Playback and download state shared by every song list. The ViewModel replaces
 * the whole value on change, so rows that did not change can be skipped.
 */
@Immutable
data class SongListState(
    val currentSongId: String?,
    val favoriteIds: Set<String>,
    val offlineIds: Set<String>,
    val downloadProgress: Map<String, Float>
)
