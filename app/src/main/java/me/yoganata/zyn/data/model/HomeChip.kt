package me.yoganata.zyn.data.model

import androidx.compose.runtime.Immutable

/**
 * Mood/genre chip from a YouTube Music Home response.
 *
 * [params] is the `browseEndpoint` parameter used to load that chip's feed.
 * If a chip has no [params] (for example a local curated chip), [query] is
 * used as a search fallback.
 */
@Immutable
data class HomeChip(
    val id: String,
    val label: String,
    val browseId: String? = null,
    val params: String? = null,
    val query: String? = null
)
