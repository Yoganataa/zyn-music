package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.PlaylistWithSongs
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.components.PlaylistMosaic

/**
 * Playlist picker for a song. The field both filters the list and names a new
 * playlist, like YouTube Music, and the list scrolls on its own so a 320 dp
 * phone can still reach everything with the keyboard open.
 */
@Composable
internal fun AddToPlaylistSheet(
    song: Song,
    playlists: List<PlaylistWithSongs>,
    onDismiss: () -> Unit,
    onPickPlaylist: (Long) -> Unit,
    onCreateNew: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    val term = filter.trim()
    val visible = remember(playlists, term) {
        if (term.isEmpty()) {
            // Recently touched playlists first, like YouTube Music's suggested list.
            playlists.sortedByDescending { playlist ->
                playlist.songs.maxOfOrNull { it.addedAt } ?: playlist.playlist.createdAt
            }
        } else {
            playlists.filter { it.playlist.name.contains(term, ignoreCase = true) }
        }
    }
    val exactMatch = playlists.any { it.playlist.name.equals(term, ignoreCase = true) }
    AppBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = stringResource(R.string.dialog_save_song_title, song.title),
            subtitle = song.artist
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text(stringResource(R.string.dialog_playlist_search_hint)) },
            singleLine = true,
            leadingIcon = {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        PlaylistPickerList(
            term = term,
            exactMatch = exactMatch,
            visible = visible,
            song = song,
            onShowCreate = { showCreate = true },
            onCreateNew = onCreateNew,
            onPickPlaylist = onPickPlaylist
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_close))
            }
        }
    }
    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onCreate = { name ->
                showCreate = false
                onCreateNew(name)
            }
        )
    }
}

/** The scrolling playlist list inside [AddToPlaylistSheet]. */
@Composable
private fun PlaylistPickerList(
    term: String,
    exactMatch: Boolean,
    visible: List<PlaylistWithSongs>,
    song: Song,
    onShowCreate: () -> Unit,
    onCreateNew: (String) -> Unit,
    onPickPlaylist: (Long) -> Unit
) {
    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
        if (term.isEmpty()) {
            item(key = "create_playlist") {
                PickerActionRow(
                    label = stringResource(R.string.dialog_new_playlist_action),
                    onClick = onShowCreate
                )
            }
        }
        if (term.isNotEmpty() && !exactMatch) {
            item(key = "create_new") {
                PickerActionRow(
                    label = stringResource(R.string.dialog_create_playlist_with, term),
                    onClick = { onCreateNew(term) }
                )
            }
        }
        items(items = visible, key = { it.playlist.playlistId }) { playlist ->
            val alreadyContains = playlist.songs.any { it.videoId == song.videoId }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !alreadyContains) {
                        onPickPlaylist(playlist.playlist.playlistId)
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlaylistMosaic(
                    thumbnails = playlist.songs.map { it.thumbnailUrl },
                    size = 44.dp,
                    decodeSizePx = 120,
                    cornerRadius = 12.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.playlist.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.playlist_song_count,
                            playlist.songs.size,
                            playlist.songs.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                if (alreadyContains) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** A "new playlist" row with the plus icon, shared by both create entries. */
@Composable
private fun PickerActionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
