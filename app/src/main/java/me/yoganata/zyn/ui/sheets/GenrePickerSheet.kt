package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Genre
import me.yoganata.zyn.data.model.GenreCatalog

/**
 * Genre picker used by the first-run setup and by Settings. Only the labels and
 * search queries are local; the songs still come from YouTube.
 */
@Composable
fun GenrePickerSheet(
    initialGenres: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val selected = remember {
        mutableStateListOf<String>().apply {
            addAll(GenreCatalog.sanitize(initialGenres))
        }
    }
    val scrollState = rememberScrollState()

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
            }

            GenreSelector(
                selected = selected,
                scrollState = scrollState,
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
 * Genre grid with the setup copy. The parent owns [selected] and the bottom
 * actions so the setup wizard can keep its own step state.
 */
@Composable
internal fun GenreSelector(
    selected: SnapshotStateList<String>,
    scrollState: ScrollState,
    modifier: Modifier = Modifier
) {
    fun toggle(id: String) {
        if (id in selected) {
            selected.remove(id)
        } else if (selected.size < GenreCatalog.MAX_SELECTED) {
            selected.add(id)
        }
    }

    Column(
        modifier = modifier.verticalScroll(scrollState)
    ) {
        Text(
            text = stringResource(R.string.onboarding_genre_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = stringResource(R.string.onboarding_genre_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = stringResource(
                R.string.onboarding_genre_selected,
                selected.size,
                GenreCatalog.MAX_SELECTED
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GenreCatalog.all.chunked(2).forEach { rowGenres ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowGenres.forEach { genre ->
                        GenreCard(
                            label = genreLabel(genre),
                            selected = genre.id in selected,
                            onClick = { toggle(genre.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowGenres.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun GenreCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                },
                shape = shape
            )
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() }
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Spacer(Modifier.size(6.dp))
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun genreLabel(genre: Genre): String = stringResource(
    when (genre) {
        Genre.POP -> R.string.genre_pop
        Genre.POP_INDONESIA -> R.string.genre_pop_indonesia
        Genre.DANGDUT -> R.string.genre_dangdut
        Genre.ROCK -> R.string.genre_rock
        Genre.INDIE -> R.string.genre_indie
        Genre.HIP_HOP -> R.string.genre_hip_hop
        Genre.RNB -> R.string.genre_rnb
        Genre.JAZZ -> R.string.genre_jazz
        Genre.KPOP -> R.string.genre_kpop
        Genre.JPOP -> R.string.genre_jpop
        Genre.EDM -> R.string.genre_edm
        Genre.ACOUSTIC -> R.string.genre_acoustic
        Genre.LOFI -> R.string.genre_lofi
    }
)
