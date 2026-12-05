package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.model.LyricLine
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.QueueRemoval
import me.yoganata.zyn.player.RepeatOption
import me.yoganata.zyn.ui.LyricsState
import me.yoganata.zyn.ui.PlayerUiState
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.rememberArtworkGradient
import me.yoganata.zyn.ui.theme.LocalLiteMode
import me.yoganata.zyn.ui.theme.LocalAnimations
import me.yoganata.zyn.ui.theme.AppColors
import me.yoganata.zyn.util.Formatters
import me.yoganata.zyn.util.KaraokeTiming

/**
 * Full player based on the "Now Playing" design: cover gradient, large artwork,
 * wave seek bar, transport controls, and Up Next/Lyrics/Related tabs.
 *
 * The tab panel uses the artwork area so no nested sheet is needed. Tapping the
 * same tab closes the panel and returns to the artwork.
 */
@Composable
fun PlayerScreen(
    song: Song,
    state: PlayerUiState,
    positionProvider: () -> Long,
    isFavorite: Boolean,
    isOffline: Boolean,
    downloadProgress: Float?,
    lyricsState: LyricsState,
    relatedSongs: List<Song>,
    isLoadingRelated: Boolean,
    queueUndo: QueueRemoval?,
    onSeek: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleOffline: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onLoadLyrics: () -> Unit,
    onLoadRelated: () -> Unit,
    onJumpQueue: (Int) -> Unit,
    onRemoveQueue: (Collection<Int>) -> Unit,
    onUndoRemove: () -> Unit,
    onClearUndo: () -> Unit,
    onMoveQueue: (Int, Int) -> Unit,
    onAddToPlaylist: () -> Unit,
    onDislikeSong: () -> Unit,
    onHideArtist: () -> Unit,
    onPlayRelated: (Song) -> Unit,
    onClose: () -> Unit
) {
    var activePanel by remember { mutableIntStateOf(0) } // 0=artwork, 1=queue, 2=lyrics, 3=related
    val animations = LocalAnimations.current
    val gradient = rememberArtworkGradient(song.thumbnailUrl)
    val snackbarHostState = remember { SnackbarHostState() }
    val undoMessage = stringResource(R.string.player_queue_removed)
    val undoLabel = stringResource(R.string.player_undo)

    BackHandler {
        if (activePanel != 0) activePanel = 0 else onClose()
    }

    LaunchedEffect(activePanel, song.videoId) {
        when (activePanel) {
            2 -> onLoadLyrics()
            3 -> onLoadRelated()
        }
    }

    LaunchedEffect(queueUndo) {
        val removal = queueUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = undoMessage,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            onUndoRemove()
        } else {
            onClearUndo()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(gradient))
    ) {
        val artworkSize = minOf(
            maxWidth - 48.dp,
            maxHeight - 400.dp
        ).coerceIn(180.dp, 340.dp)

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                PlayerHeader(
                    state = state,
                    onSetSleepTimer = onSetSleepTimer,
                    onToggleOffline = onToggleOffline,
                    onAddToPlaylist = onAddToPlaylist,
                    onDislikeSong = onDislikeSong,
                    onHideArtist = onHideArtist,
                    onClose = onClose
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (activePanel == 0) {
                        SongThumbnail(
                            url = song.thumbnailUrl,
                            size = artworkSize,
                            decodeSizePx = coverQualityPx(state.coverQuality),
                            cornerRadius = 28.dp
                        )
                    } else if (animations) {
                        AnimatedContent(
                            targetState = activePanel,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "player-panel"
                        ) { panel ->
                            PlayerPanel(
                                panel = panel,
                                state = state,
                                lyricsState = lyricsState,
                                relatedSongs = relatedSongs,
                                isLoadingRelated = isLoadingRelated,
                                positionProvider = positionProvider,
                                onSeek = onSeek,
                                onLoadLyrics = onLoadLyrics,
                                onLoadRelated = onLoadRelated,
                                onJumpQueue = onJumpQueue,
                                onRemoveQueue = onRemoveQueue,
                                onMoveQueue = onMoveQueue,
                                onPlayRelated = onPlayRelated
                            )
                        }
                    } else {
                        PlayerPanel(
                            panel = activePanel,
                            state = state,
                            lyricsState = lyricsState,
                            relatedSongs = relatedSongs,
                            isLoadingRelated = isLoadingRelated,
                            positionProvider = positionProvider,
                            onSeek = onSeek,
                            onLoadLyrics = onLoadLyrics,
                            onLoadRelated = onLoadRelated,
                            onJumpQueue = onJumpQueue,
                            onRemoveQueue = onRemoveQueue,
                            onMoveQueue = onMoveQueue,
                            onPlayRelated = onPlayRelated
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onAddToPlaylist) {
                        Icon(
                            Icons.Default.AddCircleOutline,
                            contentDescription = stringResource(R.string.content_add_playlist),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = stringResource(R.string.content_favorite),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                WaveSeekBar(
                    songId = song.videoId,
                    isPlaying = state.isPlaying,
                    durationMs = state.durationMs,
                    positionProvider = positionProvider,
                    onSeek = onSeek,
                    modifier = Modifier.padding(top = 8.dp)
                )

                TransportControls(
                    state = state,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat
                )

                PlayerTabs(
                    activePanel = activePanel,
                    onSelect = { panel -> activePanel = if (activePanel == panel) 0 else panel }
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun PlayerHeader(
    state: PlayerUiState,
    onSetSleepTimer: (Int?) -> Unit,
    onToggleOffline: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDislikeSong: () -> Unit,
    onHideArtist: () -> Unit,
    onClose: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val source = state.sourceLabel?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.player_playing_from_unknown)
    val timerText = state.sleepMinutesLeft?.let {
        stringResource(R.string.player_timer_minutes, it)
    } ?: stringResource(R.string.player_timer_off)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.player_collapse),
                modifier = Modifier.size(28.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.player_playing_from).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                maxLines = 1
            )
            Text(
                text = source,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.player_more)
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                DropdownMenuItem(
                    text = { Text("${stringResource(R.string.player_sleep_timer)} · $timerText") },
                    leadingIcon = { Icon(Icons.Default.Bedtime, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        val next = when (state.sleepMinutesLeft) {
                            null -> 15
                            in 1..15 -> 30
                            in 16..30 -> 60
                            else -> null
                        }
                        onSetSleepTimer(next)
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_download)) },
                    leadingIcon = {
                        Icon(
                            if (state.currentSong?.videoId != null) Icons.Default.Download
                            else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        showMenu = false
                        onToggleOffline()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.content_add_playlist)) },
                    leadingIcon = { Icon(Icons.Default.AddCircleOutline, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onAddToPlaylist()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.personal_dislike_song)) },
                    leadingIcon = { Icon(Icons.Default.ThumbDown, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onDislikeSong()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.personal_dislike_artist)) },
                    leadingIcon = { Icon(Icons.Default.PersonOff, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onHideArtist()
                    }
                )
            }
        }
    }
}

@Composable
private fun TransportControls(
    state: PlayerUiState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                Icons.Default.Shuffle,
                contentDescription = stringResource(R.string.content_shuffle),
                tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RoundTransportButton(
            icon = Icons.Default.SkipPrevious,
            contentDescription = stringResource(R.string.content_previous),
            size = 60.dp,
            onClick = onPrevious
        )
        Box(
            modifier = Modifier
                .size(width = 84.dp, height = 72.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            if (state.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.content_play_pause),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        RoundTransportButton(
            icon = Icons.Default.SkipNext,
            contentDescription = stringResource(R.string.content_next),
            size = 60.dp,
            onClick = onNext
        )
        IconButton(onClick = onCycleRepeat) {
            Icon(
                imageVector = if (state.repeatOption == RepeatOption.ONE) Icons.Default.RepeatOne
                else Icons.Default.Repeat,
                contentDescription = stringResource(R.string.content_repeat),
                tint = if (state.repeatOption != RepeatOption.OFF) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RoundTransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun PlayerTabs(activePanel: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        PlayerTab(
            label = stringResource(R.string.player_tab_next),
            selected = activePanel == 1,
            onClick = { onSelect(1) }
        )
        PlayerTab(
            label = stringResource(R.string.player_lyrics),
            selected = activePanel == 2,
            onClick = { onSelect(2) }
        )
        PlayerTab(
            label = stringResource(R.string.player_tab_related),
            selected = activePanel == 3,
            onClick = { onSelect(3) }
        )
    }
}

@Composable
private fun PlayerTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .width(20.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
        )
    }
}

@Composable
private fun PlayerPanel(
    panel: Int,
    state: PlayerUiState,
    lyricsState: LyricsState,
    relatedSongs: List<Song>,
    isLoadingRelated: Boolean,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    onLoadLyrics: () -> Unit,
    onLoadRelated: () -> Unit,
    onJumpQueue: (Int) -> Unit,
    onRemoveQueue: (Collection<Int>) -> Unit,
    onMoveQueue: (Int, Int) -> Unit,
    onPlayRelated: (Song) -> Unit
) {
    when (panel) {
        1 -> QueuePanel(
            state = state,
            onJumpQueue = onJumpQueue,
            onRemoveQueue = onRemoveQueue,
            onMoveQueue = onMoveQueue
        )
        2 -> LyricsPanel(
            lyricsState = lyricsState,
            positionProvider = positionProvider,
            durationMs = state.durationMs,
            karaokeEnabled = state.karaokeEnabled,
            liteMode = state.liteMode,
            isPlaying = state.isPlaying,
            onSeek = onSeek
        )
        else -> RelatedPanel(
            songs = relatedSongs,
            isLoading = isLoadingRelated,
            onPlay = onPlayRelated,
            onReload = onLoadRelated
        )
    }
}

@Composable
private fun QueuePanel(
    state: PlayerUiState,
    onJumpQueue: (Int) -> Unit,
    onRemoveQueue: (Collection<Int>) -> Unit,
    onMoveQueue: (Int, Int) -> Unit
) {
    val sections = QueueOps.sections(state.queue, state.queueOrigins, state.currentIndex)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp),
        cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 80.dp)
    ) {
        if (sections.played.isNotEmpty()) {
            item(key = "header_played") {
                QueueSectionLabel(stringResource(R.string.player_queue_played))
            }
            items(sections.played, key = { "played_$it" }) { index ->
                QueueRow(
                    song = state.queue[index],
                    isCurrent = false,
                    canRemove = false,
                    onClick = { onJumpQueue(index) }
                )
            }
        }
        sections.current?.let { index ->
            item(key = "header_now") {
                QueueSectionLabel(stringResource(R.string.player_queue_now))
            }
            item(key = "now_$index") {
                QueueRow(
                    song = state.queue[index],
                    isCurrent = true,
                    canRemove = false,
                    onClick = {}
                )
            }
        }
        if (sections.userQueue.isNotEmpty()) {
            item(key = "header_user") {
                QueueSectionLabel(stringResource(R.string.player_queue_user))
            }
            items(sections.userQueue, key = { "user_$it" }) { index ->
                QueueRow(
                    song = state.queue[index],
                    isCurrent = false,
                    canRemove = true,
                    onClick = { onJumpQueue(index) },
                    onRemove = { onRemoveQueue(listOf(index)) },
                    onMoveUp = if (sections.userQueue.first() != index) {
                        { onMoveQueue(index, index - 1) }
                    } else null,
                    onMoveDown = if (sections.userQueue.last() != index) {
                        { onMoveQueue(index, index + 1) }
                    } else null
                )
            }
        }
        if (sections.radio.isNotEmpty()) {
            item(key = "header_radio") {
                QueueSectionLabel(stringResource(R.string.player_queue_radio))
            }
            items(sections.radio, key = { "radio_$it" }) { index ->
                QueueRow(
                    song = state.queue[index],
                    isCurrent = false,
                    canRemove = true,
                    onClick = { onJumpQueue(index) },
                    onRemove = { onRemoveQueue(listOf(index)) }
                )
            }
        }
        if (state.queue.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.empty_history),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
    }
}

@Composable
private fun QueueSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun QueueRow(
    song: Song,
    isCurrent: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(
                if (isCurrent) AppColors.SurfaceStrong
                else Color.Transparent
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongThumbnail(url = song.thumbnailUrl, size = 40.dp, cornerRadius = 8.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onMoveUp != null) {
            IconButton(onClick = onMoveUp, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.player_move_up),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (canRemove && onRemove != null) {
            IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.player_remove_queue),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Shows plain lyrics or the karaoke view depending on the preference and whether
 * LRCLIB provides timing.
 */
@Composable
private fun LyricsPanel(
    lyricsState: LyricsState,
    positionProvider: () -> Long,
    durationMs: Long,
    karaokeEnabled: Boolean,
    liteMode: Boolean,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit
) {
    when (lyricsState) {
        LyricsState.Idle -> LyricsMessage(stringResource(R.string.lyrics_loading))
        LyricsState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        LyricsState.NotFound -> LyricsMessage(stringResource(R.string.lyrics_not_found))
        LyricsState.Error -> LyricsMessage(stringResource(R.string.lyrics_error))
        is LyricsState.Loaded -> {
            if (karaokeEnabled && lyricsState.lines.isNotEmpty()) {
                KaraokeLyrics(
                    lines = lyricsState.lines,
                    positionProvider = positionProvider,
                    durationMs = durationMs,
                    liteMode = liteMode,
                    isPlaying = isPlaying,
                    onSeek = onSeek
                )
            } else {
                PlainLyrics(
                    text = lyricsState.text,
                    showTimingNote = karaokeEnabled
                )
            }
        }
    }
}

@Composable
private fun LyricsMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlainLyrics(text: String, showTimingNote: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (showTimingNote) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.lyrics_timing_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Karaoke lyrics: only the active line is recomputed per tick while other lines
 * stay still. Lite mode uses a solid highlight without the fill effect.
 */
@Composable
private fun KaraokeLyrics(
    lines: List<LyricLine>,
    positionProvider: () -> Long,
    durationMs: Long,
    liteMode: Boolean,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    var positionMs by remember(lines) { mutableLongStateOf(positionProvider()) }

    LaunchedEffect(lines, liteMode, isPlaying) {
        while (true) {
            positionMs = positionProvider()
            delay(
                when {
                    !isPlaying -> 500L
                    liteMode -> 250L
                    else -> 60L
                }
            )
        }
    }

    val activeIndex = KaraokeTiming.activeLineIndex(lines, positionMs)
    val progress = if (activeIndex >= 0) {
        KaraokeTiming.lineProgress(lines, activeIndex, positionMs, durationMs)
    } else {
        0f
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val centerOffset = with(density) {
            -((maxHeight.toPx() / 2f) - 24.dp.toPx()).toInt()
        }
        LaunchedEffect(activeIndex, liteMode) {
            if (activeIndex >= 0) {
                if (liteMode) {
                    listState.scrollToItem(activeIndex, centerOffset)
                } else {
                    listState.animateScrollToItem(activeIndex, centerOffset)
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 48.dp),
            verticalArrangement = Arrangement.spacedBy(if (liteMode) 14.dp else 18.dp)
        ) {
            itemsIndexed(
                items = lines,
                key = { index, line -> "${line.startMs}:$index" }
            ) { index, line ->
                LyricLineItem(
                    text = line.text,
                    active = index == activeIndex,
                    progress = if (index == activeIndex) progress else 0f,
                    liteMode = liteMode,
                    onClick = { onSeek(line.startMs) }
                )
            }
        }
    }
}

/** One lyric line that can be tapped to seek to its time. */
@Composable
private fun LyricLineItem(
    text: String,
    active: Boolean,
    progress: Float,
    liteMode: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val baseColor = if (active) {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
    } else {
        inactiveColor
    }
    val style = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (active && !liteMode) {
            Box {
                Text(
                    text = text,
                    style = style,
                    color = baseColor,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = text,
                    style = style,
                    color = activeColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.drawWithContent {
                        clipRect(right = size.width * progress) {
                            this@drawWithContent.drawContent()
                        }
                    }
                )
            }
        } else {
            Text(
                text = text,
                style = style,
                color = if (active) activeColor else inactiveColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RelatedPanel(
    songs: List<Song>,
    isLoading: Boolean,
    onPlay: (Song) -> Unit,
    onReload: () -> Unit
) {
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_related_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    if (songs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.player_related_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.load_more),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onReload)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 80.dp)
    ) {
        items(songs, key = { it.videoId }) { song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPlay(song) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SongThumbnail(url = song.thumbnailUrl, size = 40.dp, cornerRadius = 8.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = Formatters.formatSeconds(song.durationSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Wave seek bar. Touch and accessibility are handled by Material3 [Slider], while
 * the track and thumb are drawn manually to match the design.
 */
@Composable
private fun WaveSeekBar(
    songId: String,
    isPlaying: Boolean,
    durationMs: Long,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var positionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember(songId) { mutableStateOf(false) }
    var seekPreview by remember(songId) { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val animations = LocalAnimations.current

    LaunchedEffect(songId, isPlaying, safeDuration, lifecycleOwner) {
        positionMs = positionProvider()
        if (!isPlaying) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                positionMs = positionProvider()
                delay(1_000L)
            }
        }
    }

    val displayedPosition = if (isSeeking) seekPreview.toLong() else positionMs.coerceIn(0L, safeDuration)
    val accent = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val thumbColor = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fraction = (displayedPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            val centerY = size.height / 2f
            val endX = size.width
            val progressX = endX * fraction
            drawLine(
                color = trackColor,
                start = Offset(progressX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (fraction > 0f) {
                val wave = buildWavePath(size.width, size.height)
                clipRect(right = progressX) {
                    drawPath(
                        path = wave,
                        color = accent,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(progressX - 2.dp.toPx(), centerY - 9.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(4.dp.toPx(), 18.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            )
        }
        Slider(
            value = displayedPosition.toFloat(),
            onValueChange = {
                isSeeking = true
                seekPreview = it
            },
            onValueChangeFinished = {
                isSeeking = false
                positionMs = seekPreview.toLong()
                onSeek(seekPreview.toLong())
            },
            valueRange = 0f..safeDuration.toFloat(),
            modifier = Modifier.fillMaxSize(),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = Formatters.formatSeconds(displayedPosition / 1000L),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.formatSeconds(safeDuration / 1000L),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun buildWavePath(width: Float, height: Float): Path {
    val path = Path()
    val centerY = height / 2f
    val step = 12.dp.value * 2.2f
    val amplitude = 4.5f
    path.moveTo(0f, centerY)
    var x = 0f
    var up = true
    while (x < width) {
        val controlX = x + step / 2f
        val endX = (x + step).coerceAtMost(width)
        path.quadraticTo(
            controlX,
            centerY + if (up) -amplitude else amplitude,
            endX,
            centerY
        )
        x = endX
        up = !up
    }
    return path
}

private fun coverQualityPx(quality: CoverQuality): Int = when (quality) {
    CoverQuality.LOW -> 160
    CoverQuality.MEDIUM -> 320
    CoverQuality.HIGH -> 544
}
