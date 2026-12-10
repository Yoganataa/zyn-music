package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.PlaylistSongEntity

/** Dialog for creating a new local playlist. */
@Composable
fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_playlist_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(R.string.dialog_playlist_name_hint)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.dialog_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}

/** Dialog for renaming an existing local playlist. */
@Composable
fun RenamePlaylistDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_rename_playlist_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(R.string.dialog_playlist_name_hint)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onRename(name) },
                enabled = name.isNotBlank() && name.trim() != currentName
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        }
    )
}

/** Sort, rename, and delete confirmations for one local playlist. */
@Composable
internal fun PlaylistDetailDialogs(
    playlistName: String,
    ordered: List<PlaylistSongEntity>,
    showSort: Boolean,
    showRename: Boolean,
    confirmDelete: Boolean,
    onSort: (List<String>) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDismissSort: () -> Unit,
    onDismissRename: () -> Unit,
    onDismissDelete: () -> Unit
) {
    if (showSort) {
        PlaylistSortSheet(
            ordered = ordered,
            onSort = onSort,
            onDismiss = onDismissSort
        )
    }
    if (showRename) {
        RenamePlaylistDialog(
            currentName = playlistName,
            onDismiss = onDismissRename,
            onRename = onRename
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.playlist_delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.playlist_delete_confirm_text, playlistName))
            },
            confirmButton = {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.playlist_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDelete) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

/** Sort choices that rewrite the stored playlist order, like YouTube Music. */
@Composable
private fun PlaylistSortSheet(
    ordered: List<PlaylistSongEntity>,
    onSort: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        R.string.playlist_sort_title to { list: List<PlaylistSongEntity> ->
            list.sortedBy { it.title.lowercase() }
        },
        R.string.playlist_sort_artist to { list: List<PlaylistSongEntity> ->
            list.sortedBy { it.artist.lowercase() }
        },
        R.string.playlist_sort_shortest to { list: List<PlaylistSongEntity> ->
            list.sortedBy { it.durationSec }
        },
        R.string.playlist_sort_newest to { list: List<PlaylistSongEntity> ->
            list.sortedByDescending { it.addedAt }
        },
        R.string.playlist_sort_oldest to { list: List<PlaylistSongEntity> ->
            list.sortedBy { it.addedAt }
        }
    )
    AppBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(title = stringResource(R.string.playlist_sort))
        Spacer(Modifier.height(6.dp))
        options.forEach { (labelRes, sorter) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onSort(sorter(ordered).map { it.videoId })
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
