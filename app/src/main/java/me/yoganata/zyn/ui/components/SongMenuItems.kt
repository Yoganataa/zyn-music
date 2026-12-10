package me.yoganata.zyn.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Song

/**
 * The six song actions shared by every row menu, the player header, and the
 * queue. Keeping one composable means a new action lands everywhere at once
 * instead of drifting between the four menus.
 */
@Composable
fun SongMenuItems(
    song: Song,
    actions: SongActions,
    onDismiss: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(stringResource(R.string.song_start_radio)) },
        leadingIcon = { Icon(Icons.Default.Radio, contentDescription = null) },
        onClick = {
            onDismiss()
            actions.startRadio(song)
        }
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.song_go_to_artist)) },
        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
        onClick = {
            onDismiss()
            actions.goToArtist(song)
        }
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.song_go_to_album)) },
        leadingIcon = { Icon(Icons.Default.Album, contentDescription = null) },
        onClick = {
            onDismiss()
            actions.goToAlbum(song)
        }
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.content_share)) },
        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
        onClick = {
            onDismiss()
            actions.share(song)
        }
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.song_copy_link)) },
        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
        onClick = {
            onDismiss()
            actions.copyLink(song)
        }
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.song_credits)) },
        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
        onClick = {
            onDismiss()
            actions.credits(song)
        }
    )
}
