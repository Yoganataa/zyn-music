package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.PlayerLayout
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueRemoval
import me.yoganata.zyn.player.RepeatOption
import me.yoganata.zyn.ui.LyricsState
import me.yoganata.zyn.ui.PlayerUiState
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.LocalSongActions
import me.yoganata.zyn.ui.components.SongMenuItems
import me.yoganata.zyn.ui.components.coverImageRequest
import me.yoganata.zyn.ui.components.rememberAnimatedArtworkGradient
import me.yoganata.zyn.ui.components.rememberReadyCover
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.ui.theme.Motion
import me.yoganata.zyn.util.Formatters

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
    isInPlaylist: Boolean,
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
    onOpenSleepTimer: () -> Unit,
    onLoadLyrics: () -> Unit,
    onTranslateLyrics: () -> Unit,
    onRomanizeLyrics: () -> Unit,
    lyricsDisplayMode: me.yoganata.zyn.data.model.LyricsDisplayMode,
    onSelectLyricsMode: (me.yoganata.zyn.data.model.LyricsDisplayMode) -> Unit,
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
    val motion = LocalMotion.current
    val gradient = rememberAnimatedArtworkGradient(song.thumbnailUrl, motion)
    // Full-bleed art spans the screen width, so the hero cover follows the
    // measured width instead of the 544 px card size. Lite mode stays at 720 px
    // to keep the bitmap near 2 MB on the 2 GB target.
    var playerSize by remember { mutableStateOf(IntSize.Zero) }
    var headerAndArtHeight by remember { mutableIntStateOf(0) }
    val fullBleed = state.playerLayout == PlayerLayout.FULL_BLEED
    val heroDecodePx = if (fullBleed) {
        val cap = if (state.liteMode) FULL_BLEED_COVER_PX_LITE else FULL_BLEED_COVER_PX
        val width = playerSize.width
        if (width > 0) width.coerceIn(PLAYER_COVER_PX, cap) else PLAYER_COVER_PX
    } else {
        PLAYER_COVER_PX
    }
    val coverUrl = remember(song.thumbnailUrl, heroDecodePx) {
        Formatters.thumbnailUrlFor(song.thumbnailUrl, heroDecodePx)
    }
    val readyCover = rememberReadyCover(coverUrl, heroDecodePx)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { playerSize = it }
            .background(Brush.verticalGradient(gradient))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // The artwork region owns the header in full-bleed mode, so the
                // cover can run to the top edge behind it.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds()
                        .onSizeChanged { headerAndArtHeight = it.height }
                ) {
                    if (fullBleed && activePanel == 0) {
                        FullBleedCover(
                            url = readyCover,
                            decodePx = heroDecodePx,
                            gradient = gradient,
                            heightFraction = if (playerSize.height > 0) {
                                headerAndArtHeight.toFloat() / playerSize.height
                            } else {
                                0.6f
                            },
                            motion = motion,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        PlayerHeader(
                            state = state,
                            isInPlaylist = isInPlaylist,
                            onOpenSleepTimer = onOpenSleepTimer,
                            onToggleOffline = onToggleOffline,
                            onAddToPlaylist = onAddToPlaylist,
                            onDislikeSong = onDislikeSong,
                            onHideArtist = onHideArtist,
                            onClose = onClose,
                            lyricsModeAction = if (activePanel == 2) {
                                {
                                    LyricsModeButton(
                                        lyricsState = lyricsState,
                                        mode = lyricsDisplayMode,
                                        onSelect = onSelectLyricsMode,
                                        onTranslate = onTranslateLyrics,
                                        onRomanize = onRomanizeLyrics
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(horizontal = 24.dp)
                        )

                        var panelSize by remember { mutableStateOf(IntSize.Zero) }
                        val density = LocalDensity.current
                        val artworkSize = with(density) {
                            minOf(panelSize.width, panelSize.height).toDp()
                        }.coerceAtMost(340.dp)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clipToBounds()
                                .onSizeChanged { panelSize = it },
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = activePanel,
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                                transitionSpec = {
                                    (fadeIn(motion.spec(motion.medium)) +
                                        scaleIn(
                                            animationSpec = motion.spec(motion.long),
                                            initialScale = motion.scale
                                        )) togetherWith
                                        (fadeOut(motion.spec(motion.short)) +
                                            scaleOut(
                                                animationSpec = motion.spec(motion.medium),
                                                targetScale = motion.scale
                                            ))
                                },
                                label = "player-panel"
                            ) { panel ->
                                if (panel == 0) {
                                    // Full-bleed artwork is the backdrop above;
                                    // only the card layout draws a cover here.
                                    if (!fullBleed) {
                                        AnimatedContent(
                                            targetState = readyCover,
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                            transitionSpec = {
                                                fadeIn(motion.spec(motion.medium)) togetherWith
                                                    fadeOut(motion.spec(motion.short))
                                            },
                                            label = "player-cover"
                                        ) { coverUrl ->
                                            // The panel enforces tight constraints,
                                            // which would stretch the cover to its
                                            // full width. Loosen the minimums so
                                            // the square artwork keeps its size.
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                                propagateMinConstraints = false
                                            ) {
                                                SongThumbnail(
                                                    url = coverUrl,
                                                    size = artworkSize,
                                                    decodeSizePx = heroDecodePx,
                                                    cornerRadius = 28.dp
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    PlayerPanel(
                                        panel = panel,
                                        state = state,
                                        lyricsState = lyricsState,
                                        relatedSongs = relatedSongs,
                                        isLoadingRelated = isLoadingRelated,
                                        positionProvider = positionProvider,
                                        onSeek = onSeek,
                                        onLoadLyrics = onLoadLyrics,
                                        lyricsDisplayMode = lyricsDisplayMode,
                                        onSelectLyricsMode = onSelectLyricsMode,
                                        onLoadRelated = onLoadRelated,
                                        onJumpQueue = onJumpQueue,
                                        onRemoveQueue = onRemoveQueue,
                                        onMoveQueue = onMoveQueue,
                                        onPlayRelated = onPlayRelated
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    AnimatedContent(
                        targetState = song,
                        contentKey = { it.videoId },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        transitionSpec = {
                            fadeIn(motion.spec(motion.medium)) togetherWith
                                fadeOut(motion.spec(motion.short))
                        },
                        label = "player-track"
                    ) { current ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // The title owns the full width so long names get their
                            // two lines at the largest font scale. The actions ride
                            // with the artist line instead of squeezing it.
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = current.artist,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onAddToPlaylist) {
                                    Icon(
                                        imageVector = if (isInPlaylist) Icons.Default.CheckCircle
                                        else Icons.Default.AddCircleOutline,
                                        contentDescription = stringResource(
                                            if (isInPlaylist) R.string.content_saved_playlist
                                            else R.string.content_add_playlist
                                        ),
                                        tint = if (isInPlaylist) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                IconButton(onClick = onToggleFavorite) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Default.Favorite
                                        else Icons.Default.FavoriteBorder,
                                        contentDescription = stringResource(R.string.content_favorite),
                                        tint = if (isFavorite) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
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

/**
 * Full-bleed artwork: the cover runs to the top edge, a scrim keeps the header
 * readable, and the bottom fades into the exact color the page gradient has at
 * that height so the artwork and the page never show a seam.
 */
@Composable
private fun FullBleedCover(
    url: String,
    decodePx: Int,
    gradient: List<Color>,
    heightFraction: Float,
    motion: Motion,
    modifier: Modifier = Modifier
) {
    val fadeColor = remember(gradient, heightFraction) {
        gradientColorAt(gradient, heightFraction)
    }
    Box(modifier = modifier.background(Brush.verticalGradient(gradient))) {
        AnimatedContent(
            targetState = url,
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                fadeIn(motion.spec(motion.medium)) togetherWith
                    fadeOut(motion.spec(motion.short))
            },
            label = "player-full-bleed"
        ) { coverUrl ->
            if (coverUrl.isNotBlank()) {
                AsyncImage(
                    model = coverImageRequest(coverUrl, decodePx),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.62f to Color.Transparent,
                        1f to fadeColor
                    )
                )
        )
        // The header floats on the artwork, so the top needs its own scrim.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.38f),
                        1f to Color.Transparent
                    )
                )
        )
    }
}

/** Color of the page [gradient] at [fraction], using its evenly spaced stops. */
private fun gradientColorAt(colors: List<Color>, fraction: Float): Color {
    if (colors.size < 2) return colors.firstOrNull() ?: Color.Black
    val scaled = fraction.coerceIn(0f, 1f) * (colors.size - 1)
    val index = scaled.toInt().coerceAtMost(colors.size - 2)
    return lerp(colors[index], colors[index + 1], scaled - index)
}

@Composable
private fun PlayerHeader(
    state: PlayerUiState,
    isInPlaylist: Boolean,
    onOpenSleepTimer: () -> Unit,
    onToggleOffline: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDislikeSong: () -> Unit,
    onHideArtist: () -> Unit,
    onClose: () -> Unit,
    lyricsModeAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val song = state.currentSong
    val actions = LocalSongActions.current
    val source = state.sourceLabel?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.player_playing_from_unknown)
    val timerText = when {
        state.sleepAtEndOfSong -> stringResource(R.string.sleep_timer_end_of_song)
        state.sleepMinutesLeft != null ->
            stringResource(R.string.player_timer_minutes, state.sleepMinutesLeft)
        else -> stringResource(R.string.player_timer_off)
    }

    Row(
        modifier = modifier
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
        lyricsModeAction?.invoke()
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
                if (song != null && actions != null) {
                    SongMenuItems(
                        song = song,
                        actions = actions,
                        onDismiss = { showMenu = false }
                    )
                }
                DropdownMenuItem(
                    text = { Text("${stringResource(R.string.player_sleep_timer)} · $timerText") },
                    leadingIcon = { Icon(Icons.Default.Bedtime, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onOpenSleepTimer()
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
                    leadingIcon = {
                        Icon(
                            if (isInPlaylist) Icons.Default.CheckCircle
                            else Icons.Default.AddCircleOutline,
                            contentDescription = null
                        )
                    },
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
            .padding(top = 8.dp)
    ) {
        PlayerTab(
            label = stringResource(R.string.player_tab_next),
            selected = activePanel == 1,
            onClick = { onSelect(1) },
            modifier = Modifier.weight(1f)
        )
        PlayerTab(
            label = stringResource(R.string.player_lyrics),
            selected = activePanel == 2,
            onClick = { onSelect(2) },
            modifier = Modifier.weight(1f)
        )
        PlayerTab(
            label = stringResource(R.string.player_tab_related),
            selected = activePanel == 3,
            onClick = { onSelect(3) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PlayerTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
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

/**
 * Card artwork asks for the 544 px square it draws, which costs about 1.2 MB
 * on the 2 GB target. Full-bleed art spans the screen, so it follows the
 * measured width up to 1080 px; lite mode caps it at 720 px.
 */
private const val PLAYER_COVER_PX = 544
private const val FULL_BLEED_COVER_PX = 1080
private const val FULL_BLEED_COVER_PX_LITE = 720
