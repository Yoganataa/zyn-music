package me.yoganata.zyn.ui.sheets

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.LyricLine
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.ui.LyricsState
import me.yoganata.zyn.ui.PlayerUiState
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.theme.AppColors
import me.yoganata.zyn.util.Formatters
import me.yoganata.zyn.util.KaraokeTiming

@Composable
internal fun PlayerPanel(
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
    val indexById = state.queue.withIndex().associate { (index, song) -> song.videoId to index }
    val historyIndices = state.queueHistory
        .mapNotNull { indexById[it] }
        .filter { it != sections.current }
        .distinct()
    val nowHeaderIndex = if (sections.current == null || historyIndices.isEmpty()) {
        0
    } else {
        historyIndices.size + 1
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = nowHeaderIndex)
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp),
        cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 80.dp)
    ) {
        if (historyIndices.isNotEmpty()) {
            item(key = "header_history") {
                QueueSectionLabel(stringResource(R.string.player_queue_played))
            }
            items(historyIndices, key = { "history_$it" }) { index ->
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
        if (sections.manualQueue.isNotEmpty()) {
            item(key = "header_manual") {
                QueueSectionLabel(stringResource(R.string.player_queue_user))
            }
            items(sections.manualQueue, key = { "manual_$it" }) { index ->
                QueueRow(
                    song = state.queue[index],
                    isCurrent = false,
                    canRemove = true,
                    onClick = { onJumpQueue(index) },
                    onRemove = { onRemoveQueue(listOf(index)) },
                    onMoveUp = if (sections.manualQueue.first() != index) {
                        { onMoveQueue(index, index - 1) }
                    } else null,
                    onMoveDown = if (sections.manualQueue.last() != index) {
                        { onMoveQueue(index, index + 1) }
                    } else null
                )
            }
        }
        if (sections.continueQueue.isNotEmpty()) {
            item(key = "header_continue") {
                QueueSectionLabel(
                    text = stringResource(R.string.player_queue_continue),
                    subtitle = state.sourceLabel?.let {
                        stringResource(R.string.player_queue_from, it)
                    }
                )
            }
            items(sections.continueQueue, key = { "continue_$it" }) { index ->
                QueueRow(
                    song = state.queue[index],
                    isCurrent = false,
                    canRemove = true,
                    onClick = { onJumpQueue(index) },
                    onRemove = { onRemoveQueue(listOf(index)) },
                    onMoveUp = if (sections.continueQueue.first() != index) {
                        { onMoveQueue(index, index - 1) }
                    } else null,
                    onMoveDown = if (sections.continueQueue.last() != index) {
                        { onMoveQueue(index, index + 1) }
                    } else null
                )
            }
        }
        if (sections.radio.isNotEmpty()) {
            item(key = "header_radio") {
                QueueSectionLabel(
                    text = stringResource(R.string.player_queue_radio),
                    subtitle = stringResource(R.string.player_queue_similar)
                )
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
private fun QueueSectionLabel(text: String, subtitle: String? = null) {
    Column(modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Keep the duration clear of the ellipsized title at
                    // large font scales.
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}
