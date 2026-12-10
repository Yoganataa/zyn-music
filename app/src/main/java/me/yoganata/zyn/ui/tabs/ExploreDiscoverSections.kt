package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.ui.ExploreDiscover
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.util.Formatters

/** Autocomplete rows under the Explore search field. */
@Composable
internal fun SearchSuggestionList(
    suggestions: List<String>,
    onPick: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        suggestions.forEach { suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPick(suggestion) }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** The "Search for …" row that submits the typed text while suggestions load. */
@Composable
internal fun SearchForRow(query: String, onSearch: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSearch(query) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.explore_search_for, query),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A preview of the new-releases page on Explore. */
@Composable
internal fun NewReleasesSection(
    state: ExploreDiscover.NewReleasesState,
    onOpenAll: () -> Unit,
    onOpenAlbum: (CollectionSummary) -> Unit,
    onRetry: () -> Unit
) {
    val albums = state.data?.albums.orEmpty()
    if (albums.isEmpty() && !state.isLoading && !state.failed) return
    SectionHeader(
        title = stringResource(R.string.explore_new_releases),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        actionLabel = if (albums.isEmpty()) null else stringResource(R.string.explore_show_all),
        onAction = onOpenAll
    )
    when {
        albums.isNotEmpty() -> LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = albums, key = { it.browseId }) { album ->
                CollectionCard(
                    collection = album,
                    round = false,
                    onClick = { onOpenAlbum(album) }
                )
            }
        }
        state.failed -> DiscoverErrorRow(onRetry)
        else -> LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .padding(horizontal = 20.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.Transparent
        )
    }
}

/** A preview of the charts page: the first playlist shelf and top artists. */
@Composable
internal fun ChartsSection(
    state: ExploreDiscover.ChartsState,
    onOpenAll: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenArtist: (CollectionSummary) -> Unit,
    onRetry: () -> Unit
) {
    val page = state.data
    val playlistShelf = page?.shelves?.firstOrNull { it.playlists.isNotEmpty() }
    val artistShelf = page?.shelves?.firstOrNull { it.artists.isNotEmpty() }
    if (page == null && !state.isLoading && !state.failed) return
    SectionHeader(
        title = stringResource(R.string.explore_charts),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        actionLabel = if (page == null) null else stringResource(R.string.explore_show_all),
        onAction = onOpenAll
    )
    when {
        playlistShelf == null && artistShelf == null -> DiscoverErrorRow(onRetry)
        else -> {
            playlistShelf?.let { shelf ->
                DiscoverShelfTitle(shelf.title)
                PlaylistShelfRow(shelf.playlists, onOpenPlaylist)
            }
            artistShelf?.let { shelf ->
                DiscoverShelfTitle(shelf.title)
                ArtistShelfRow(shelf.artists, onOpenArtist)
            }
        }
    }
}

/** A titled horizontal row, used by the full charts page. */
@Composable
internal fun DiscoverShelfRow(
    title: String,
    playlists: List<PlaylistSummary>,
    artists: List<CollectionSummary>,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenArtist: (CollectionSummary) -> Unit
) {
    DiscoverShelfTitle(title)
    if (playlists.isNotEmpty()) {
        PlaylistShelfRow(playlists, onOpenPlaylist)
    } else if (artists.isNotEmpty()) {
        ArtistShelfRow(artists, onOpenArtist)
    }
}

@Composable
internal fun DiscoverShelfTitle(title: String) {
    if (title.isBlank()) return
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
    )
}

@Composable
private fun PlaylistShelfRow(
    playlists: List<PlaylistSummary>,
    onOpen: (PlaylistSummary) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = playlists, key = { it.browseId }) { playlist ->
            PlaylistCard(playlist = playlist, onClick = { onOpen(playlist) })
        }
    }
}

@Composable
private fun ArtistShelfRow(
    artists: List<CollectionSummary>,
    onOpen: (CollectionSummary) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = artists, key = { it.browseId }) { artist ->
            CollectionCard(collection = artist, round = true, onClick = { onOpen(artist) })
        }
    }
}

/** Two-row playlist card; charts and editorial lists both use this shape. */
@Composable
private fun PlaylistCard(playlist: PlaylistSummary, onClick: () -> Unit) {
    val cover = remember(playlist.thumbnailUrl) {
        Formatters.thumbnailUrlFor(playlist.thumbnailUrl, 226)
    }
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        SongThumbnail(
            url = cover,
            size = 136.dp,
            decodeSizePx = 226,
            cornerRadius = 12.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = playlist.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DiscoverErrorRow(onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.explore_load_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.search_retry))
        }
    }
}
