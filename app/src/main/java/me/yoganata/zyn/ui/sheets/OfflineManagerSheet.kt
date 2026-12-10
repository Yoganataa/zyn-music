package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.SongSubtitleText
import me.yoganata.zyn.util.Formatters

/**
 * Download manager: what is downloading now, what sits on the device with its
 * size, and removal for a picked batch or everything at once.
 */
@Composable
internal fun OfflineManagerSheet(
    songs: List<Song>,
    storage: Map<String, Long>,
    active: List<Song>,
    progress: Map<String, Float>,
    onRemoveSongs: (List<Song>) -> Unit,
    onRemoveAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    val songIds = remember(songs) { songs.map { it.videoId }.toSet() }
    val selectedSongs = remember(songs, selected) { songs.filter { it.videoId in selected } }
    val totalBytes = remember(storage) { storage.values.sum() }

    LaunchedEffect(songIds) {
        selected = selected.intersect(songIds)
    }

    AppBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = stringResource(R.string.offline_manage),
            subtitle = if (songs.isEmpty()) {
                null
            } else {
                pluralStringResource(R.plurals.playlist_song_count, songs.size, songs.size) +
                    " · " + Formatters.fileSize(totalBytes)
            }
        )
        Spacer(Modifier.height(8.dp))
        DownloadManagerList(
            songs = songs,
            storage = storage,
            active = active,
            progress = progress,
            selected = selected,
            onToggle = { videoId ->
                selected = if (videoId in selected) selected - videoId else selected + videoId
            }
        )
        Spacer(Modifier.height(8.dp))
        DownloadManagerActions(
            selectedCount = selectedSongs.size,
            canRemoveAll = songs.isNotEmpty(),
            onRemoveSelected = { confirmRemove = true },
            onRemoveAll = { confirmAll = true }
        )
    }

    if (confirmRemove) {
        RemoveDownloadsDialog(
            count = selectedSongs.size,
            onConfirm = {
                confirmRemove = false
                val picked = selectedSongs
                selected = emptySet()
                onRemoveSongs(picked)
            },
            onDismiss = { confirmRemove = false }
        )
    }
    if (confirmAll) {
        RemoveAllDownloadsDialog(
            onConfirm = {
                confirmAll = false
                selected = emptySet()
                onRemoveAll()
            },
            onDismiss = { confirmAll = false }
        )
    }
}

/** The scrolling half of the manager: in-flight songs, then the device list. */
@Composable
private fun DownloadManagerList(
    songs: List<Song>,
    storage: Map<String, Long>,
    active: List<Song>,
    progress: Map<String, Float>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
        if (active.isNotEmpty()) {
            item(key = "active_header") {
                SheetSectionTitle(stringResource(R.string.offline_downloading))
            }
            items(active, key = { "active_${it.videoId}" }) { song ->
                ActiveDownloadRow(song = song, progress = progress[song.videoId] ?: 0f)
            }
            item(key = "active_gap") { Spacer(Modifier.height(8.dp)) }
        }
        item(key = "device_header") {
            SheetSectionTitle(stringResource(R.string.offline_on_device))
        }
        if (songs.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.empty_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(songs, key = { it.videoId }) { song ->
                DownloadRow(
                    song = song,
                    bytes = storage[song.videoId] ?: 0L,
                    checked = song.videoId in selected,
                    onToggle = { onToggle(song.videoId) }
                )
            }
        }
    }
}

/** Remove actions; at 320 dp or large text each sits on its own full-width row. */
@Composable
private fun DownloadManagerActions(
    selectedCount: Int,
    canRemoveAll: Boolean,
    onRemoveSelected: () -> Unit,
    onRemoveAll: () -> Unit
) {
    val stacked = LocalConfiguration.current.screenWidthDp < 340 ||
        LocalDensity.current.fontScale > 1.15f
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (stacked) {
            Arrangement.spacedBy(8.dp)
        } else {
            Arrangement.SpaceBetween
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TextButton(
            onClick = onRemoveAll,
            enabled = canRemoveAll,
            modifier = if (stacked) Modifier.fillMaxWidth() else Modifier
        ) {
            Text(stringResource(R.string.offline_remove_all))
        }
        Button(
            onClick = onRemoveSelected,
            enabled = selectedCount > 0,
            modifier = if (stacked) Modifier.fillMaxWidth() else Modifier
        ) {
            Text(stringResource(R.string.offline_remove_selected, selectedCount))
        }
    }
}

@Composable
private fun RemoveDownloadsDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.offline_remove_selected_title)) },
        text = {
            Text(
                pluralStringResource(
                    R.plurals.offline_remove_selected_text,
                    count,
                    count
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.content_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}

@Composable
private fun RemoveAllDownloadsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.offline_remove_all_title)) },
        text = { Text(stringResource(R.string.offline_remove_all_text)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.content_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}

@Composable
private fun SheetSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun ActiveDownloadRow(song: Song, progress: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongThumbnail(
            url = Formatters.thumbnailUrlFor(song.thumbnailUrl, 60),
            size = 40.dp,
            decodeSizePx = 60,
            cornerRadius = 10.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DownloadRow(
    song: Song,
    bytes: Long,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SongThumbnail(
            url = Formatters.thumbnailUrlFor(song.thumbnailUrl, 60),
            size = 40.dp,
            decodeSizePx = 60,
            cornerRadius = 10.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            SongSubtitleText(text = song.artist)
        }
        Text(
            text = Formatters.fileSize(bytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
    }
}
