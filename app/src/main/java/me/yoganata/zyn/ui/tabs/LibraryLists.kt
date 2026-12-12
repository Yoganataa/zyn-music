package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.LibraryAlbumEntity
import me.yoganata.zyn.data.local.LibraryArtistEntity
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.ui.CollectionSortOrder
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.sortAlbums
import me.yoganata.zyn.ui.sortArtists
import me.yoganata.zyn.ui.components.CollectionEmptyNote
import me.yoganata.zyn.ui.components.CollectionHero
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.rememberCoverStripBarAlpha
import me.yoganata.zyn.util.Formatters

@Composable
internal fun LibraryAlbumList(
    albums: List<LibraryAlbumEntity>,
    onBack: () -> Unit,
    onOpenAlbum: (LibraryAlbumEntity) -> Unit
) {
    val bottomPadding = LocalBottomContentPadding.current
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    val sortedAlbums = remember(albums, sortIndex) {
        sortAlbums(albums, CollectionSortOrder.entries[sortIndex])
    }
    val covers = remember(sortedAlbums) { sortedAlbums.map { it.thumbnailUrl } }
    val listState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
        ) {
            item(key = "hero") {
                CollectionHero(
                    title = stringResource(R.string.tab_albums),
                    subtitle = pluralStringResource(
                        R.plurals.library_album_count,
                        albums.size,
                        albums.size
                    ),
                    covers = covers
                )
            }
            if (sortedAlbums.isEmpty()) {
                item(key = "empty") {
                    CollectionEmptyNote(stringResource(R.string.library_empty_albums))
                }
            } else {
                items(
                    items = sortedAlbums.chunked(2),
                    key = { row -> row.joinToString("|") { it.browseId } }
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { album ->
                            LibraryAlbumTile(
                                album = album,
                                onClick = { onOpenAlbum(album) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        DetailHeader(
            title = stringResource(R.string.tab_collection),
            subtitle = "",
            onBack = onBack,
            sortOrder = CollectionSortOrder.entries[sortIndex],
            onSortChange = { sortIndex = it.ordinal },
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundAlpha = rememberCoverStripBarAlpha(listState)
        )
    }
}

@Composable
private fun LibraryAlbumTile(
    album: LibraryAlbumEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cover = remember(album.thumbnailUrl) {
        me.yoganata.zyn.util.Formatters.thumbnailUrlFor(album.thumbnailUrl, 226)
    }
    Column(modifier = modifier.clickable(onClick = onClick)) {
        BoxWithConstraints {
            SongThumbnail(
                url = cover,
                size = maxWidth,
                decodeSizePx = 226,
                cornerRadius = 12.dp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun LibraryArtistList(
    artists: List<LibraryArtistEntity>,
    onBack: () -> Unit,
    onOpenArtist: (LibraryArtistEntity) -> Unit
) {
    val bottomPadding = LocalBottomContentPadding.current
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    val sortedArtists = remember(artists, sortIndex) {
        sortArtists(artists, CollectionSortOrder.entries[sortIndex])
    }
    val covers = remember(sortedArtists) { sortedArtists.map { it.thumbnailUrl } }
    val listState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            cacheWindow = LazyLayoutCacheWindow(ahead = 240.dp, behind = 80.dp)
        ) {
            item(key = "hero") {
                CollectionHero(
                    title = stringResource(R.string.tab_artists),
                    subtitle = pluralStringResource(
                        R.plurals.library_artist_count,
                        artists.size,
                        artists.size
                    ),
                    covers = covers
                )
            }
            if (sortedArtists.isEmpty()) {
                item(key = "empty") {
                    CollectionEmptyNote(stringResource(R.string.library_empty_artists))
                }
            } else {
                items(
                    items = sortedArtists.chunked(2),
                    key = { row -> row.joinToString("|") { it.browseId } }
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { artist ->
                            LibraryArtistTile(
                                artist = artist,
                                onClick = { onOpenArtist(artist) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        DetailHeader(
            title = stringResource(R.string.tab_collection),
            subtitle = "",
            onBack = onBack,
            sortOrder = CollectionSortOrder.entries[sortIndex],
            onSortChange = { sortIndex = it.ordinal },
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundAlpha = rememberCoverStripBarAlpha(listState)
        )
    }
}

@Composable
private fun LibraryArtistTile(
    artist: LibraryArtistEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cover = remember(artist.thumbnailUrl) {
        me.yoganata.zyn.util.Formatters.thumbnailUrlFor(artist.thumbnailUrl, 226)
    }
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints {
            SongThumbnail(
                url = cover,
                size = maxWidth,
                decodeSizePx = 226,
                cornerRadius = maxWidth / 2
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Saved library rows open through the same remote summary shape as search. */
internal fun LibraryAlbumEntity.toRemoteSummary(): PlaylistSummary = PlaylistSummary(
    browseId = browseId,
    title = title,
    author = artist,
    subtitle = artist,
    thumbnailUrl = thumbnailUrl
)

internal fun LibraryArtistEntity.toRemoteSummary(): PlaylistSummary = PlaylistSummary(
    browseId = browseId,
    title = name,
    author = subtitle,
    subtitle = subtitle,
    thumbnailUrl = thumbnailUrl
)

