package me.yoganata.zyn.ui.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.components.SongRow
import me.yoganata.zyn.ui.components.SectionHeader
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.components.BrandHeader
import me.yoganata.zyn.ui.components.InlineEmptyState
import me.yoganata.zyn.ui.LocalBottomContentPadding
import me.yoganata.zyn.ui.theme.LocalMotion

@Composable
internal fun ExploreTab(
    viewModel: MainViewModel,
    hasUpdate: Boolean = false,
    songs: List<Song>,
    query: String,
    submittedQuery: String,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    currentSongId: String?,
    favoriteIds: Set<String>,
    offlineIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val motion = LocalMotion.current
    val bottomPadding = LocalBottomContentPadding.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sourceLabel = if (submittedQuery.isBlank()) {
        stringResource(R.string.explore_recommended)
    } else {
        stringResource(R.string.explore_results_title, submittedQuery)
    }
    val visibleSongs = remember(songs) { songs.distinctBy { it.videoId } }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        cacheWindow = LazyLayoutCacheWindow(ahead = 320.dp, behind = 120.dp)
    ) {
        item(key = "explore_header") {
            BrandHeader(onSettings = onOpenSettings, hasUpdate = hasUpdate)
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
        if (isLoading) {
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
        if (visibleSongs.isEmpty() && !isLoading) {
            item(key = "explore_empty") {
                InlineEmptyState(
                    if (submittedQuery.isBlank()) {
                        stringResource(R.string.empty_search_hint)
                    } else {
                        stringResource(R.string.empty_search_no_result)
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
        if (canLoadMore && visibleSongs.isNotEmpty()) {
            item(key = "explore_load_more") {
                LoadMoreFooter(
                    songCount = visibleSongs.size,
                    isLoadingMore = isLoadingMore,
                    onLoadMore = viewModel::loadMoreExplore
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Collection                                                          */
/* ------------------------------------------------------------------ */

/**
 * Explore list footer: loads the next page automatically when visible, with a
 * manual button as a fallback when the request fails.
 */
@Composable
private fun LoadMoreFooter(
    songCount: Int,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit
) {
    // Auto-load once per list size; on failure, the manual button prevents retry bursts.
    var autoLoaded by remember(songCount) { mutableStateOf(false) }
    LaunchedEffect(songCount, isLoadingMore) {
        if (!isLoadingMore && !autoLoaded) {
            autoLoaded = true
            onLoadMore()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoadingMore) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onLoadMore) {
                Text(stringResource(R.string.load_more))
            }
        }
    }
}
