package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.HomeChipMapper
import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.PersonalRowIds
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.LocalSongActions
import me.yoganata.zyn.ui.components.SongMenuItems
import me.yoganata.zyn.ui.components.SongSubtitleText
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongThumbnail
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.ui.theme.AppColors
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.SECTION_FAVORITES
import me.yoganata.zyn.ui.SECTION_OFFLINE
import me.yoganata.zyn.ui.SECTION_PLAYLISTS
import me.yoganata.zyn.ui.SECTION_HISTORY
import me.yoganata.zyn.ui.components.BrandHeader
import me.yoganata.zyn.ui.components.InlineEmptyState
import me.yoganata.zyn.ui.components.genreLabelOrNull
import java.util.Calendar

internal val FavoriteGradient = listOf(Color(0xFF4A1D3F), Color(0xFF8B2F5C))
internal val MixGradient = listOf(Color(0xFF33264A), Color(0xFF5A4380))
internal val OfflineGradient = listOf(Color(0xFF14332D), Color(0xFF23584B))
internal val PopGradient = listOf(Color(0xFF3B2417), Color(0xFF6E4226))
internal val PlaylistGradient = listOf(Color(0xFF242B45), Color(0xFF3C4A75))
internal val HistoryGradient = listOf(Color(0xFF2E2238), Color(0xFF4C3A5E))
internal val LocalGradient = listOf(Color(0xFF1F2A26), Color(0xFF365448))
@Composable
internal fun HomeTab(
    viewModel: MainViewModel,
    contentLanguage: String,
    homeSongs: List<Song>,
    homeChips: List<HomeChip>,
    selectedChip: HomeChip?,
    chipSongs: List<Song>,
    isLoadingChip: Boolean,
    chartTitle: String?,
    history: List<Song>,
    isLoading: Boolean,
    personalRows: List<PersonalRow>,
    isLoadingPersonal: Boolean,
    personalizationEnabled: Boolean,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onOpenSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenCollection: (Int) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val bottomPadding = LocalBottomContentPadding.current
    val picksLabel = stringResource(R.string.home_picks_title)
    val recentLabel = stringResource(R.string.home_recent_title)
    val mixTitle = selectedChip?.let {
        if (it.id == HomeChipMapper.CHARTS_CHIP_ID) {
            chartTitle ?: it.label
        } else {
            stringResource(R.string.home_mix_title, it.label)
        }
    }

    val recent = remember(history) { history.distinctBy { it.videoId }.take(8) }
    val picks = remember(homeSongs) { homeSongs.distinctBy { it.videoId }.take(10) }
    val mixSongs = remember(chipSongs) { chipSongs.distinctBy { it.videoId }.take(10) }
    val fallbackMoods = listOf(
        HomeChip(
            id = "chill",
            label = stringResource(R.string.mood_chill),
            query = HomeChipMapper.chillQuery(contentLanguage)
        ),
        HomeChip(
            id = "energetic",
            label = stringResource(R.string.mood_energetic),
            query = HomeChipMapper.energeticQuery(contentLanguage)
        ),
        HomeChip(
            id = "heartbreak",
            label = stringResource(R.string.mood_heartbreak),
            query = HomeChipMapper.heartbreakQuery(contentLanguage)
        ),
        HomeChip(
            id = "focus",
            label = stringResource(R.string.mood_focus),
            query = HomeChipMapper.focusQuery(contentLanguage)
        )
    )
    val moods = if (homeChips.isEmpty()) fallbackMoods else homeChips

    val greeting = stringResource(
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> R.string.home_greeting_morning
            in 11..14 -> R.string.home_greeting_afternoon
            in 15..18 -> R.string.home_greeting_evening
            else -> R.string.home_greeting_night
        }
    )

    fun openMix(chip: HomeChip) {
        viewModel.loadQuickMix(chip)
        scope.launch {
            if (motion.enabled && !motion.lite) {
                listState.animateScrollToItem(0)
            } else {
                listState.scrollToItem(0)
            }
        }
    }

    val chillChip = HomeChip(
        id = "chill",
        label = stringResource(R.string.mood_chill),
        query = HomeChipMapper.chillQuery(contentLanguage)
    )
    val chartsChip = HomeChip(
        id = HomeChipMapper.CHARTS_CHIP_ID,
        label = stringResource(R.string.home_quick_pop)
    )
    val quickItems = listOf(
        QuickAccessItem(
            title = stringResource(R.string.home_quick_favorites),
            icon = Icons.Default.Favorite,
            colors = FavoriteGradient
        ) { onOpenCollection(SECTION_FAVORITES) },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_mix),
            icon = Icons.Default.AutoAwesome,
            colors = MixGradient
        ) {
            openMix(chillChip)
        },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_offline),
            icon = Icons.Default.DownloadDone,
            colors = OfflineGradient
        ) { onOpenCollection(SECTION_OFFLINE) },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_pop),
            icon = Icons.Default.LocalFireDepartment,
            colors = PopGradient
        ) {
            openMix(chartsChip)
        },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_playlist),
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            colors = PlaylistGradient
        ) { onOpenCollection(SECTION_PLAYLISTS) },
        QuickAccessItem(
            title = stringResource(R.string.home_quick_history),
            icon = Icons.Default.History,
            colors = HistoryGradient
        ) { onOpenCollection(SECTION_HISTORY) }
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "home_header") {
            BrandHeader(
                onSearch = onOpenExplore,
                onSettings = onOpenSettings,
                updateVersion = updateVersion,
                updateState = updateState,
                onOpenUpdate = onOpenUpdate
            )
        }
        if (isLoading && homeSongs.isEmpty()) {
            item(key = "home_loading") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent
                )
            }
        }
        item(key = "home_greeting") {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        item(key = "home_moods") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = moods, key = { it.id }) { chip ->
                    FilterPill(
                        label = chip.label,
                        selected = selectedChip?.id == chip.id,
                        onClick = { viewModel.selectHomeChip(chip) }
                    )
                }
            }
        }

        item(key = "home_quick") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickItems.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { item ->
                            QuickAccessCard(
                                item = item,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item(key = "home_mix") {
            AnimatedVisibility(
                visible = selectedChip != null && mixTitle != null,
                enter = fadeIn(motion.spec(motion.medium)) +
                    expandVertically(
                        animationSpec = motion.spec(motion.medium),
                        expandFrom = Alignment.Top
                    ),
                exit = fadeOut(motion.spec(motion.short)) +
                    shrinkVertically(
                        animationSpec = motion.spec(motion.short),
                        shrinkTowards = Alignment.Top
                    )
            ) {
                Column {
                    if (selectedChip != null && mixTitle != null) {
                        SectionHeader(
                            title = mixTitle,
                            actionLabel = if (mixSongs.isNotEmpty()) {
                                stringResource(R.string.home_mix_play)
                            } else {
                                null
                            },
                            onAction = if (mixSongs.isNotEmpty()) {
                                { viewModel.playAll(mixSongs, mixTitle) }
                            } else {
                                null
                            },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                        if (isLoadingChip) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = stringResource(R.string.home_mix_loading),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (mixSongs.isEmpty()) {
                            InlineEmptyState(stringResource(R.string.home_empty_picks))
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(items = mixSongs, key = { "mix_${it.videoId}" }) { song ->
                                    RecentSongCard(
                                        song = song,
                                        onClick = {
                                            viewModel.playSongFromList(song, mixSongs, mixTitle)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (personalizationEnabled && personalRows.isEmpty() && isLoadingPersonal) {
            item(key = "home_personal_loading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = stringResource(R.string.personal_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        personalRows.forEach { row ->
            // Genre and artist rows share their id, so the row key must also
            // carry the genre/artist name or LazyColumn rejects the duplicate.
            val rowKey = "${row.id}_${row.genre.orEmpty()}_${row.artist.orEmpty()}"
            item(key = "personal_header_$rowKey") {
                val rowTitle = personalRowTitle(row)
                SectionHeader(
                    title = rowTitle,
                    actionLabel = if (row.songs.isNotEmpty()) {
                        stringResource(R.string.personal_play)
                    } else {
                        null
                    },
                    onAction = if (row.songs.isNotEmpty()) {
                        { viewModel.playAll(row.songs, rowTitle) }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
            item(key = "personal_row_$rowKey") {
                val rowTitle = personalRowTitle(row)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = row.songs, key = { "personal_${rowKey}_${it.videoId}" }) { song ->
                        PersonalSongCard(
                            song = song,
                            onClick = {
                                viewModel.playSongFromList(song, row.songs, rowTitle)
                            },
                            onDislike = { viewModel.hideSong(song) },
                            onHideArtist = { viewModel.hideArtist(song.artist) }
                        )
                    }
                }
            }
        }

        item(key = "home_recent_header") {
            SectionHeader(
                title = stringResource(R.string.home_recent_title),
                actionLabel = stringResource(R.string.home_see_all),
                onAction = { onOpenCollection(SECTION_HISTORY) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        item(key = "home_recent_row") {
            if (recent.isEmpty()) {
                InlineEmptyState(stringResource(R.string.home_empty_recent))
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = recent, key = { "recent_${it.videoId}" }) { song ->
                        RecentSongCard(
                            song = song,
                            onClick = {
                                viewModel.playSongFromList(
                                    song,
                                    recent,
                                    recentLabel
                                )
                            }
                        )
                    }
                }
            }
        }

        item(key = "home_picks_header") {
            SectionHeader(
                title = picksLabel,
                actionLabel = stringResource(R.string.home_see_all),
                onAction = onOpenExplore,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        if (picks.isEmpty()) {
            item(key = "home_picks_empty") {
                InlineEmptyState(
                    if (isLoading) {
                        stringResource(R.string.empty_loading)
                    } else {
                        stringResource(R.string.home_empty_picks)
                    }
                )
            }
        } else {
            items(items = picks, key = { "pick_${it.videoId}" }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentSongId,
                    isFavorite = song.videoId in favoriteIds,
                    isOffline = song.videoId in offlineIds,
                    onPlayClick = {
                        viewModel.playSongFromList(song, picks, picksLabel)
                    },
                    onFavoriteClick = { viewModel.toggleFavorite(song) },
                    onOfflineClick = { viewModel.toggleOfflineDownload(song) },
                    onAddPlaylistClick = { onAddToPlaylist(song) },
                    onPlayNextClick = { viewModel.playNextInQueue(song) },
                    onAddToQueueClick = { viewModel.addToQueue(song) },
                    onDislikeClick = { viewModel.hideSong(song) },
                    onHideArtistClick = { viewModel.hideArtist(song.artist) },
                    downloadProgress = downloadProgress[song.videoId]
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Explore                                                             */
/* ------------------------------------------------------------------ */

// Only the artwork corners are rounded. Clipping the whole card with a 16 dp
// shape cuts the bottom-left of the artist line, because the subtitle sits at
// the card's bottom edge.
private val CardTopClip = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

@Composable
private fun RecentSongCard(song: Song, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(CardTopClip)
            .clickable(onClick = onClick)
    ) {
        SongThumbnail(url = song.thumbnailUrl, size = 136.dp, cornerRadius = 16.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        SongSubtitleText(text = song.artist)
    }
}

@Composable
private fun personalRowTitle(row: PersonalRow): String = when (row.id) {
    PersonalRowIds.QUICK_PICKS -> stringResource(R.string.personal_quick_picks)
    PersonalRowIds.FOR_YOU -> stringResource(R.string.personal_for_you)
    PersonalRowIds.TOP -> stringResource(R.string.personal_top)
    PersonalRowIds.FORGOTTEN -> stringResource(R.string.personal_forgotten)
    PersonalRowIds.ARTIST -> stringResource(
        R.string.personal_artist,
        row.artist ?: stringResource(R.string.player_playing_from_unknown)
    )
    PersonalRowIds.GENRE -> stringResource(
        R.string.personal_genre_mix,
        genreLabelOrNull(row.genre) ?: stringResource(R.string.player_playing_from_unknown)
    )
    else -> stringResource(R.string.personal_for_you)
}

@Composable
private fun PersonalSongCard(
    song: Song,
    onClick: () -> Unit,
    onDislike: () -> Unit,
    onHideArtist: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val actions = LocalSongActions.current
    Box(modifier = Modifier.width(136.dp)) {
        Column(
            modifier = Modifier
                .clip(CardTopClip)
                .clickable(onClick = onClick)
        ) {
            SongThumbnail(url = song.thumbnailUrl, size = 136.dp, cornerRadius = 16.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            SongSubtitleText(text = song.artist)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable { showMenu = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.content_more),
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            if (actions != null) {
                SongMenuItems(
                    song = song,
                    actions = actions,
                    onDismiss = { showMenu = false }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.personal_dislike_song)) },
                leadingIcon = { Icon(Icons.Default.ThumbDown, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onDislike()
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

private data class QuickAccessItem(
    val title: String,
    val icon: ImageVector,
    val colors: List<Color>,
    val onClick: () -> Unit
)

@Composable
private fun QuickAccessCard(
    item: QuickAccessItem,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = item.onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .fillMaxHeight()
                .background(Brush.linearGradient(item.colors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, end = 4.dp)
        )
    }
}

@Composable
internal fun CollectionCard(
    title: String,
    countText: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(108.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.OnBackground.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
    }
}
