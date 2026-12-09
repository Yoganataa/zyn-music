package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.GenreCatalog
import me.yoganata.zyn.ui.components.genreLabel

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
    modifier: Modifier = Modifier,
    pillStyle: Boolean = false,
    footer: (@Composable () -> Unit)? = null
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
        if (pillStyle) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.onboarding_genre_selected,
                        selected.size,
                        GenreCatalog.MAX_SELECTED
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                repeat(GenreCatalog.MAX_SELECTED) { index ->
                    Box(
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index < selected.size) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GenreCatalog.all.forEach { genre ->
                    GenrePill(
                        label = genreLabel(genre),
                        tint = genreTint(genre.id),
                        selected = genre.id in selected,
                        onClick = { toggle(genre.id) }
                    )
                }
            }
        } else {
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

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                // "Pop Indonesia" needs about 115 dp at font scale 1, so keep two
                // columns only while each one still has that width at the current
                // scale; the largest scale on a narrow phone gets one column.
                val minColumn = 115.dp * LocalDensity.current.fontScale
                val columns = if (maxWidth < minColumn * 2 + 8.dp) 1 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenreCatalog.all.chunked(columns).forEach { rowGenres ->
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
                            repeat(columns - rowGenres.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (footer != null) {
            footer()
            Spacer(Modifier.height(12.dp))
        }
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

/**
 * Tinted genre pill used by the first-run setup. Each genre keeps one muted
 * hue so the grid reads as a palette instead of thirteen identical cards; the
 * lavender border and check are the only selection cue.
 */
@Composable
private fun GenrePill(
    label: String,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = CircleShape
    Row(
        modifier = Modifier
            .clip(shape)
            .background(tint.copy(alpha = if (selected) 0.7f else 0.4f))
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() }
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.size(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

private fun genreTint(id: String): Color = when (id) {
    "pop" -> Color(0xFF7B4A45)
    "pop_indonesia" -> Color(0xFF8A4A2E)
    "dangdut" -> Color(0xFF6A5A24)
    "rock" -> Color(0xFF6F3A3A)
    "indie" -> Color(0xFF2F5A43)
    "hip_hop" -> Color(0xFF5C5526)
    "rnb" -> Color(0xFF5A3A62)
    "jazz" -> Color(0xFF2E4A63)
    "kpop" -> Color(0xFF8A3A5A)
    "jpop" -> Color(0xFF573B6B)
    "edm" -> Color(0xFF27595A)
    "acoustic" -> Color(0xFF3F5A2E)
    "lofi" -> Color(0xFF40395F)
    else -> Color(0xFF3A3A44)
}
