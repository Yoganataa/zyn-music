package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R

internal const val MAX_ARTISTS = 5

/**
 * Artist picker used by the first-run setup and by Settings. Suggestions
 * follow the selected genres when there are any; otherwise they come from the
 * loaded feed, history, and favorites. The user can also type a name.
 */
@Composable
fun ArtistPickerSheet(
    initialArtists: List<String>,
    suggestions: List<String>,
    hasGenres: Boolean,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val selected = remember {
        mutableStateListOf<String>().apply {
            addAll(initialArtists.take(MAX_ARTISTS))
        }
    }

    BackHandler(onBack = onDismiss)

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.content_close)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.onboarding_selected, selected.size, MAX_ARTISTS),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = stringResource(
                    if (hasGenres) {
                        R.string.onboarding_subtitle_genres
                    } else {
                        R.string.onboarding_subtitle
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 18.dp)
            )

            ArtistSelector(
                selected = selected,
                suggestions = suggestions,
                isLoading = isLoading,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.dialog_cancel))
                }
                Button(
                    onClick = { onSave(selected.toList()) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.onboarding_save))
                }
            }
        }
    }
}

/**
 * Search field and suggestion list. The parent owns [selected] so the setup
 * wizard can show its own progress and bottom actions.
 */
@Composable
internal fun ArtistSelector(
    selected: SnapshotStateList<String>,
    suggestions: List<String>,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }

    val trimmedQuery = query.trim()
    val filtered = remember(suggestions, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            suggestions
        } else {
            suggestions.filter { it.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val canAddTyped = trimmedQuery.isNotEmpty() &&
        selected.size < MAX_ARTISTS &&
        selected.none { it.equals(trimmedQuery, ignoreCase = true) } &&
        suggestions.none { it.equals(trimmedQuery, ignoreCase = true) }
    val selectedExtras = selected.filter { name ->
        filtered.none { it.equals(name, ignoreCase = true) } &&
            (trimmedQuery.isEmpty() || name.contains(trimmedQuery, ignoreCase = true))
    }

    fun toggleArtist(name: String) {
        val existing = selected.firstOrNull { it.equals(name, ignoreCase = true) }
        if (existing != null) {
            selected.remove(existing)
        } else if (selected.size < MAX_ARTISTS) {
            selected.add(name)
        }
    }

    Column(modifier = modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.onboarding_search_hint)) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isLoading) {
                item(key = "loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.setup_artists_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (canAddTyped) {
                item(key = "add_typed") {
                    ArtistChoiceRow(
                        name = trimmedQuery,
                        selected = false,
                        leadingAdd = true,
                        onClick = {
                            if (selected.size < MAX_ARTISTS) {
                                selected.add(trimmedQuery)
                                query = ""
                            }
                        }
                    )
                }
            }
            items(items = selectedExtras, key = { "selected_${it.lowercase()}" }) { artist ->
                ArtistChoiceRow(
                    name = artist,
                    selected = true,
                    onClick = { toggleArtist(artist) }
                )
            }
            items(items = filtered, key = { it.lowercase() }) { artist ->
                ArtistChoiceRow(
                    name = artist,
                    selected = selected.any { it.equals(artist, ignoreCase = true) },
                    onClick = { toggleArtist(artist) }
                )
            }
            if (filtered.isEmpty() && !canAddTyped && !isLoading) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.onboarding_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistChoiceRow(
    name: String,
    selected: Boolean,
    leadingAdd: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.surface
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) Icons.Default.Check else Icons.Default.Add,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (leadingAdd) {
                stringResource(R.string.onboarding_add_artist, name)
            } else {
                name
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
