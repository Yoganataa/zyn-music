package me.yoganata.zyn.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.theme.LocalCoverQuality
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.util.Formatters
import kotlin.math.roundToInt

/**
 * The same mark as the launcher icon: the adaptive foreground on its black
 * background, scaled by 1.5 so the glyph matches the launcher's masked viewport.
 */
@Composable
fun BrandLogo(modifier: Modifier = Modifier, size: Dp = 30.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(size * 1.5f)
        )
    }
}

/**
 * Thumbnail optimized for low-RAM devices.
 *
 * The decode target is the measured display size, capped by
 * [LocalCoverQuality]. The source URL is rewritten to that size as well: the
 * parser stores 120 px URLs, and only asking for a larger source makes a
 * higher quality setting visible. `crossfade` is always off so scrolling does
 * not trigger extra animations.
 */
@Composable
fun SongThumbnail(
    url: String,
    size: Dp,
    decodeSizePx: Int? = null,
    cornerRadius: Dp = 10.dp
) {
    val coverQuality = LocalCoverQuality.current
    val targetSizePx = decodeSizePx ?: with(LocalDensity.current) {
        size.toPx().roundToInt().coerceIn(64, coverQuality.maxDecodePx)
    }
    val sourceUrl = remember(url, targetSizePx) {
        Formatters.thumbnailUrlFor(url, targetSizePx)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (url.isBlank()) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.45f)
            )
        } else {
            CoverImage(
                url = sourceUrl,
                targetSizePx = targetSizePx,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Builds the square Coil request shared by every cover, including mosaics. */
@Composable
internal fun coverImageRequest(url: String, targetSizePx: Int): ImageRequest {
    val context = LocalContext.current
    return remember(url, targetSizePx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(targetSizePx, targetSizePx)
            .crossfade(false)
            .build()
    }
}

/**
 * Decode box for an image that will be centre-cropped. Coil's default `FIT`
 * scale shrinks a 16:9 still into a square box, and `ContentScale.Crop` then
 * upscales it again. A box twice as wide as it is tall keeps the full target
 * height for square, 4:3, and 16:9 sources alike; square art still decodes at
 * the same size as before.
 */
@Composable
internal fun coverCropRequest(url: String, targetSizePx: Int): ImageRequest {
    val context = LocalContext.current
    return remember(url, targetSizePx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(targetSizePx * 2, targetSizePx)
            .crossfade(false)
            .build()
    }
}

/**
 * Cover that retries a missing rendition with the next smaller one. Video
 * thumbnails only exist at fixed sizes, and older videos can lack the larger
 * files, so an `onError` must not leave an empty tile.
 */
@Composable
internal fun CoverImage(
    url: String,
    targetSizePx: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val candidates = remember(url) { Formatters.thumbnailCandidates(url) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    val index = attempt.coerceIn(0, candidates.lastIndex)
    AsyncImage(
        model = coverCropRequest(candidates[index], targetSizePx),
        contentDescription = null,
        contentScale = contentScale,
        onError = {
            if (attempt < candidates.lastIndex) attempt += 1
        },
        modifier = modifier
    )
}

/**
 * Capsule chip for tabs, moods, and settings choices.
 */
@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}

/**
 * Standard song row with queue, playlist, and offline actions.
 */
@Composable
fun SongRow(
    song: Song,
    isCurrent: Boolean,
    isFavorite: Boolean,
    isOffline: Boolean,
    onPlayClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onOfflineClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onPlayNextClick: (() -> Unit)? = null,
    onAddToQueueClick: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onDislikeClick: (() -> Unit)? = null,
    onHideArtistClick: (() -> Unit)? = null,
    downloadProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val actions = LocalSongActions.current
    val motion = LocalMotion.current
    val rowColor by animateColorAsState(
        targetValue = if (isCurrent) MaterialTheme.colorScheme.surfaceVariant
        else MaterialTheme.colorScheme.background,
        animationSpec = motion.spec(if (motion.enabled) 200 else 0),
        label = "song-row"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlayClick)
            .background(rowColor)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongThumbnail(url = song.thumbnailUrl, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            SongSubtitleText(
                text = if (song.durationSec > 0) {
                    "${song.artist} · ${Formatters.formatSeconds(song.durationSec)}"
                } else {
                    song.artist
                }
            )
        }
        IconButton(onClick = onFavoriteClick, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(R.string.content_favorite),
                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Box {
            if (downloadProgress != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { downloadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.content_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                if (onPlayNextClick != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.queue_play_next)) },
                        leadingIcon = { Icon(Icons.Default.SkipNext, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onPlayNextClick()
                        }
                    )
                }
                if (onAddToQueueClick != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.queue_add)) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onAddToQueueClick()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.content_add_playlist)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onAddPlaylistClick()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (isOffline) R.string.offline_remove else R.string.content_download_offline
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isOffline) Icons.Default.Check else Icons.Default.Download,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        showMenu = false
                        onOfflineClick()
                    }
                )
                if (actions != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.song_start_radio)) },
                        leadingIcon = { Icon(Icons.Default.Radio, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            actions.startRadio(song)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.content_share)) },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            actions.share(song)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.song_go_to_artist)) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            actions.goToArtist(song)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.song_go_to_album)) },
                        leadingIcon = { Icon(Icons.Default.Album, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            actions.goToAlbum(song)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.song_credits)) },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            actions.credits(song)
                        }
                    )
                }
                if (onDislikeClick != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.personal_dislike_song)) },
                        leadingIcon = { Icon(Icons.Default.ThumbDown, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onDislikeClick()
                        }
                    )
                }
                if (onHideArtistClick != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.personal_dislike_artist)) },
                        leadingIcon = { Icon(Icons.Default.PersonOff, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onHideArtistClick()
                        }
                    )
                }
                if (onRemoveFromPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_remove_song)) },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onRemoveFromPlaylist()
                        }
                    )
                }
            }
        }
    }
}

/** One-line artist or subtitle text shared by song rows and player cards. */
@Composable
fun SongSubtitleText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** Section header with an optional action on the right, for example "All". */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/** Centered empty state for a list without items. */
@Composable
fun SectionEmptyState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * One-line search field used inside a playlist or collection header. The close
 * button clears the filter and closes the field at once.
 */
@Composable
fun InlineSearchField(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.content_clear_search)
                )
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
    )
}
