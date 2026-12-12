package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.LyricLine
import me.yoganata.zyn.data.model.LyricsDisplayMode
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.ui.LyricsState
import me.yoganata.zyn.ui.PlayerUiState
import me.yoganata.zyn.ui.effectiveDisplayMode
import me.yoganata.zyn.ui.hasRomanization
import me.yoganata.zyn.ui.hasTranslation
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.components.LocalSongActions
import me.yoganata.zyn.ui.components.SongMenuItems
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
    lyricsDisplayMode: me.yoganata.zyn.data.model.LyricsDisplayMode,
    onSelectLyricsMode: (me.yoganata.zyn.data.model.LyricsDisplayMode) -> Unit,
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
            onSeek = onSeek,
            lyricsDisplayMode = lyricsDisplayMode,
            onSelectLyricsMode = onSelectLyricsMode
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
                    onClick = {}
                )
            }
        }
        if (sections.manualQueue.isNotEmpty()) {
            item(key = "header_manual") {
                QueueSectionLabel(stringResource(R.string.player_queue_user))
            }
            items(sections.manualQueue, key = { "manual_${state.queue[it].videoId}" }) { index ->
                QueueMovableRow(
                    state = state,
                    index = index,
                    sectionIndices = sections.manualQueue,
                    onJumpQueue = onJumpQueue,
                    onRemoveQueue = onRemoveQueue,
                    onMoveQueue = onMoveQueue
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
            items(sections.continueQueue, key = { "continue_${state.queue[it].videoId}" }) { index ->
                QueueMovableRow(
                    state = state,
                    index = index,
                    sectionIndices = sections.continueQueue,
                    onJumpQueue = onJumpQueue,
                    onRemoveQueue = onRemoveQueue,
                    onMoveQueue = onMoveQueue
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

/** A row of the Next-in-queue or Continue-playing block; dragging moves it. */
@Composable
private fun QueueMovableRow(
    state: PlayerUiState,
    index: Int,
    sectionIndices: List<Int>,
    onJumpQueue: (Int) -> Unit,
    onRemoveQueue: (Collection<Int>) -> Unit,
    onMoveQueue: (Int, Int) -> Unit
) {
    val song = state.queue.getOrNull(index) ?: return
    val first = sectionIndices.firstOrNull() ?: return
    val last = sectionIndices.lastOrNull() ?: return
    QueueRow(
        song = song,
        isCurrent = false,
        onClick = { onJumpQueue(index) },
        onRemove = { onRemoveQueue(listOf(index)) },
        onMoveUp = if (first != index) {
            { onMoveQueue(index, index - 1) }
        } else {
            null
        },
        onMoveDown = if (last != index) {
            { onMoveQueue(index, index + 1) }
        } else {
            null
        },
        onDragBy = { steps ->
            val from = state.queue.indexOfFirst { it.videoId == song.videoId }
            if (from >= 0) {
                val target = (from + steps).coerceIn(first, last)
                if (target != from) onMoveQueue(from, target)
            }
        }
    )
}

@Composable
private fun QueueRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onDragBy: ((Int) -> Unit)? = null,
    onDragFinished: (() -> Unit)? = null
) {
    var dragging by remember { mutableStateOf(false) }
    var rowHeight by remember { mutableIntStateOf(0) }
    var remainder by remember { mutableFloatStateOf(0f) }
    val dragCallback = rememberUpdatedState(onDragBy)
    val dragFinishedCallback = rememberUpdatedState(onDragFinished)
    val haptics = LocalHapticFeedback.current
    val dragModifier = if (onDragBy != null) {
        Modifier.pointerInput(song.videoId) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    dragging = true
                    remainder = 0f
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDragCancel = {
                    dragging = false
                    remainder = 0f
                    dragFinishedCallback.value?.invoke()
                },
                onDragEnd = {
                    dragging = false
                    remainder = 0f
                    dragFinishedCallback.value?.invoke()
                },
                onDrag = { change, amount ->
                    change.consume()
                    remainder += amount.y
                    if (rowHeight > 0) {
                        val steps = (remainder / rowHeight).toInt()
                        if (steps != 0) {
                            dragCallback.value?.invoke(steps)
                            remainder -= steps * rowHeight
                        }
                    }
                }
            )
        }
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowHeight = it.height }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = {})
            .then(dragModifier)
            .background(
                when {
                    dragging -> MaterialTheme.colorScheme.surfaceVariant
                    isCurrent -> AppColors.SurfaceStrong
                    else -> Color.Transparent
                }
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
        if (onMoveUp != null || onMoveDown != null || onRemove != null ||
            LocalSongActions.current != null
        ) {
            QueueRowMenu(
                song = song,
                onRemove = onRemove,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown
            )
        }
    }
}

/** Per-row actions; keeping them in a menu leaves room for long titles. */
@Composable
private fun QueueRowMenu(
    song: Song,
    onRemove: (() -> Unit)?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.player_more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            val actions = LocalSongActions.current
            if (actions != null) {
                SongMenuItems(
                    song = song,
                    actions = actions,
                    onDismiss = { showMenu = false }
                )
            }
            if (onMoveUp != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_move_up)) },
                    leadingIcon = {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = null)
                    },
                    onClick = {
                        showMenu = false
                        onMoveUp()
                    }
                )
            }
            if (onMoveDown != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_move_down)) },
                    leadingIcon = {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                    },
                    onClick = {
                        showMenu = false
                        onMoveDown()
                    }
                )
            }
            if (onRemove != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_remove_queue)) },
                    leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onRemove()
                    }
                )
            }
        }
    }
}

/**
 * Shows plain lyrics or the karaoke view. The words own the whole panel; the
 * original/translated/romanized switch lives in the player header so no chip
 * ever covers a line at 320 dp.
 */
@Composable
private fun LyricsPanel(
    lyricsState: LyricsState,
    positionProvider: () -> Long,
    durationMs: Long,
    karaokeEnabled: Boolean,
    liteMode: Boolean,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    lyricsDisplayMode: LyricsDisplayMode,
    onSelectLyricsMode: (LyricsDisplayMode) -> Unit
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
            // A mode saved for an earlier song must not claim a translation
            // this song does not have; fall back to the original until it does.
            val effectiveMode = lyricsState.effectiveDisplayMode(lyricsDisplayMode)
            val activeTimed = when (effectiveMode) {
                LyricsDisplayMode.ROMANIZED ->
                    lyricsState.romanizedLines.ifEmpty { lyricsState.lines }
                LyricsDisplayMode.TRANSLATED ->
                    lyricsState.translatedLines.ifEmpty { lyricsState.lines }
                LyricsDisplayMode.ORIGINAL -> lyricsState.lines
            }
            val activeText = when (effectiveMode) {
                LyricsDisplayMode.ROMANIZED ->
                    lyricsState.romanizedText.ifBlank { lyricsState.text }
                LyricsDisplayMode.TRANSLATED ->
                    lyricsState.translatedText.ifBlank { lyricsState.text }
                LyricsDisplayMode.ORIGINAL -> lyricsState.text
            }
            Box(modifier = Modifier.fillMaxSize()) {
                if (karaokeEnabled && activeTimed.isNotEmpty()) {
                    KaraokeLyrics(
                        lines = activeTimed,
                        positionProvider = positionProvider,
                        durationMs = durationMs,
                        liteMode = liteMode,
                        isPlaying = isPlaying,
                        onSeek = onSeek
                    )
                } else {
                    PlainLyrics(
                        text = activeText,
                        showTimingNote = karaokeEnabled
                    )
                }
            }
        }
    }
}

/** Height of the gradient that dissolves lyrics into the page at both edges. */
private val LyricsFade = 48.dp

/**
 * Fades the list into the page instead of slicing a lyric glyph at the panel
 * border. The offscreen layer keeps the mask from also erasing the page
 * gradient behind the lyrics.
 */
private fun Modifier.lyricsEdgeFade(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (size.height <= 0f) return@drawWithContent
        val stop = (LyricsFade.toPx() / size.height).coerceIn(0f, 0.5f)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                stop to Color.Black,
                1f - stop to Color.Black,
                1f to Color.Transparent
            ),
            blendMode = BlendMode.DstIn
        )
    }

/**
 * Opens the lyrics language menu from the player header. Keeping the control
 * out of the panel means no chip covers the words, while the icon fits next to
 * the overflow even at 320 dp and font scale 1.3.
 */
@Composable
internal fun LyricsModeButton(
    lyricsState: LyricsState,
    mode: LyricsDisplayMode,
    onSelect: (LyricsDisplayMode) -> Unit,
    onTranslate: () -> Unit,
    onRomanize: () -> Unit
) {
    val loaded = lyricsState as? LyricsState.Loaded
    val isBusy = loaded?.isTranslating == true
    // A mode saved for another song must not look active while the panel
    // falls back to the original text.
    val shownMode = loaded?.effectiveDisplayMode(mode) ?: mode
    val label = stringResource(R.string.lyrics_mode_button)
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(20.dp)
                        .semantics { contentDescription = label },
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Translate,
                    contentDescription = label,
                    tint = if (shownMode == LyricsDisplayMode.ORIGINAL) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            LyricsModeItem(
                label = stringResource(R.string.lyrics_mode_original),
                selected = shownMode == LyricsDisplayMode.ORIGINAL,
                onClick = {
                    expanded = false
                    onSelect(LyricsDisplayMode.ORIGINAL)
                }
            )
            LyricsModeItem(
                label = stringResource(R.string.lyrics_mode_translated),
                selected = shownMode == LyricsDisplayMode.TRANSLATED,
                enabled = loaded != null && !isBusy,
                onClick = {
                    expanded = false
                    if (loaded?.hasTranslation == true) {
                        onSelect(LyricsDisplayMode.TRANSLATED)
                    } else {
                        onTranslate()
                    }
                }
            )
            LyricsModeItem(
                label = stringResource(R.string.lyrics_mode_romanized),
                selected = shownMode == LyricsDisplayMode.ROMANIZED,
                enabled = loaded != null && !isBusy,
                onClick = {
                    expanded = false
                    if (loaded?.hasRomanization == true) {
                        onSelect(LyricsDisplayMode.ROMANIZED)
                    } else {
                        onRomanize()
                    }
                }
            )
        }
    }
}

@Composable
private fun LyricsModeItem(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        leadingIcon = {
            Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        onClick = onClick
    )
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
            .lyricsEdgeFade()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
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

    Box(modifier = Modifier.fillMaxSize()) {
        LaunchedEffect(activeIndex, liteMode) {
            if (activeIndex < 0) return@LaunchedEffect
            // Center exactly instead of guessing an item offset: the target
            // line is normally already composed just below the old one.
            val info = listState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val target = info.visibleItemsInfo.firstOrNull { it.index == activeIndex }
            if (target != null) {
                val delta = target.offset - (center - target.size / 2)
                if (liteMode) {
                    listState.scrollBy(delta.toFloat())
                } else {
                    listState.animateScrollBy(delta.toFloat())
                }
            } else {
                listState.scrollToItem(activeIndex)
                val item = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == activeIndex }
                if (item != null) {
                    val layout = listState.layoutInfo
                    val viewportCenter =
                        (layout.viewportStartOffset + layout.viewportEndOffset) / 2
                    listState.scrollBy(
                        (item.offset - (viewportCenter - item.size / 2)).toFloat()
                    )
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .lyricsEdgeFade(),
            contentPadding = PaddingValues(top = 48.dp, bottom = 48.dp),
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
