package me.yoganata.zyn.ui.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.UpdateUiState
import me.yoganata.zyn.ui.components.BrandHeader
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.InlineEmptyState
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.theme.LocalMotion

/**
 * Explore: YouTube's mood/genre grid, the regional chart, and search. The
 * default view is YouTube data; the local taste rows live on Home.
 */
@Composable
internal fun ExploreTab(
    viewModel: MainViewModel,
    updateVersion: String? = null,
    updateState: UpdateUiState = UpdateUiState.Hidden,
    onOpenUpdate: () -> Unit = {},
    songs: List<Song>,
    query: String,
    submittedQuery: String,
    isLoading: Boolean,
    chartTitle: String?,
    chartSongs: List<Song>,
    isLoadingChart: Boolean,
    genres: List<HomeChip>,
    selectedGenre: HomeChip?,
    genreSongs: List<Song>,
    isLoadingGenreSongs: Boolean,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onSelectGenre: (HomeChip) -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val motion = LocalMotion.current
    val bottomPadding = LocalBottomContentPadding.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isDefault = submittedQuery.isBlank()
    val sourceLabel = when {
        !isDefault -> stringResource(R.string.explore_results_title, submittedQuery)
        selectedGenre != null -> selectedGenre.label
        else -> chartTitle ?: stringResource(R.string.home_quick_pop)
    }
    val visibleSongs = remember(songs, chartSongs, genreSongs, selectedGenre, isDefault) {
        val source = when {
            !isDefault -> songs
            selectedGenre != null -> genreSongs
            else -> chartSongs
        }
        source.distinctBy { it.videoId }
    }
    val listLoading = when {
        !isDefault -> isLoading
        selectedGenre != null -> isLoadingGenreSongs
        else -> isLoadingChart
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "explore_header") {
            BrandHeader(
                onSettings = onOpenSettings,
                updateVersion = updateVersion,
                updateState = updateState,
                onOpenUpdate = onOpenUpdate
            )
        }
        item(key = "explore_title") {
            Text(
                text = stringResource(R.string.tab_explore),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        item(key = "explore_search") {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            onQueryChange("")
                            onSearch("")
                        }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.content_clear_search)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboardController?.hide()
                    onSearch(query)
                }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
        if (isDefault && genres.isNotEmpty()) {
            item(key = "explore_genres") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = genres, key = { it.id }) { chip ->
                        FilterPill(
                            label = chip.label,
                            selected = selectedGenre?.id == chip.id,
                            onClick = { onSelectGenre(chip) }
                        )
                    }
                }
            }
        }
        item(key = "explore_results_header") {
            AnimatedContent(
                targetState = sourceLabel,
                transitionSpec = {
                    fadeIn(motion.spec(motion.short)) togetherWith fadeOut(motion.spec(motion.short))
                },
                label = "explore-title"
            ) { label ->
                SectionHeader(
                    title = label,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }
        if (listLoading) {
            item(key = "explore_loading") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent
                )
            }
        }
        if (visibleSongs.isEmpty() && !listLoading) {
            item(key = "explore_empty") {
                InlineEmptyState(
                    if (!isDefault) {
                        stringResource(R.string.empty_search_no_result)
                    } else {
                        stringResource(R.string.home_empty_picks)
                    }
                )
            }
        } else {
            items(items = visibleSongs, key = { it.videoId }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentSongId,
                    isFavorite = song.videoId in favoriteIds,
                    isOffline = song.videoId in offlineIds,
                    onPlayClick = {
                        viewModel.playSongFromList(song, visibleSongs, sourceLabel)
                    },
                    onFavoriteClick = { viewModel.toggleFavorite(song) },
                    onOfflineClick = { viewModel.toggleOfflineDownload(song) },
                    onAddPlaylistClick = { onAddToPlaylist(song) },
                    onPlayNextClick = { viewModel.playNextInQueue(song) },
                    onAddToQueueClick = { viewModel.addToQueue(song) },
                    downloadProgress = downloadProgress[song.videoId],
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.spec(motion.short),
                        fadeOutSpec = motion.spec(motion.short)
                    )
                )
            }
        }
    }
}
