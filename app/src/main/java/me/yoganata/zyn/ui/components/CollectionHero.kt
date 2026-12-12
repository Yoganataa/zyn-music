package me.yoganata.zyn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import me.yoganata.zyn.util.Formatters
import kotlin.math.roundToInt

/**
 * Four square covers across, so every collection page opens on a 4:1 strip.
 * The strip runs edge to edge and fades into the page, which lets the title
 * and stats sit on plain background instead of a scrim at 320 dp.
 */
internal const val COLLECTION_STRIP_ASPECT = 4f

/** A single strip cell never needs more than the screen width in lite mode. */
private const val STRIP_MAX_DECODE_PX = 720

/**
 * Header of a collection page: the cover strip, the page title and stats, and
 * optional rows directly below them (actions, import buttons, search).
 *
 * The strip belongs to the scrolling list, so the page keeps a single 56 dp
 * bar floating above it instead of a fixed 200 dp header block.
 */
@Composable
fun CollectionHero(
    title: String,
    subtitle: String,
    covers: List<String>,
    modifier: Modifier = Modifier,
    fallbackColors: List<Color>? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        CollectionCoverStrip(covers = covers, fallbackColors = fallbackColors)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        content?.invoke(this)
    }
}

/**
 * Up to four distinct covers side by side. A page without artwork keeps the
 * strip as a tinted band with the note tile, so empty pages still read as
 * collection pages instead of a plain list.
 */
@Composable
private fun CollectionCoverStrip(
    covers: List<String>,
    fallbackColors: List<Color>?
) {
    val distinct = remember(covers) {
        covers.filter { it.isNotBlank() }.distinct().take(4)
    }
    val density = LocalDensity.current
    val screenWidthPx = with(density) {
        LocalConfiguration.current.screenWidthDp.dp.roundToPx()
    }
    val stripHeightPx = (screenWidthPx / COLLECTION_STRIP_ASPECT).roundToInt()
    val slotPx = (screenWidthPx / distinct.size.coerceAtLeast(1)).coerceAtLeast(1)
    val sized = remember(distinct, slotPx, stripHeightPx) {
        distinct.map { Formatters.thumbnailUrlFor(it, slotPx, stripHeightPx) }
    }
    val fallback = remember(fallbackColors) {
        if (fallbackColors != null && fallbackColors.size >= 2) {
            Brush.linearGradient(fallbackColors)
        } else {
            null
        }
    }
    val pageBackground = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(COLLECTION_STRIP_ASPECT)
            .background(
                fallback ?: Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
    ) {
        if (sized.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxSize()) {
                sized.forEach { url ->
                    AsyncImage(
                        model = coverImageRequest(
                            url,
                            targetSizePx = minOf(
                                STRIP_MAX_DECODE_PX,
                                maxOf(slotPx, stripHeightPx)
                            )
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
        // The floating bar draws on top of the artwork, so the top needs its
        // own scrim; it scales with the strip instead of a fixed height.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.65f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.50f),
                        1f to Color.Transparent
                    )
                )
        )
        // The strip ends inside the page color, never on a hard image edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.55f to Color.Transparent,
                        1f to pageBackground
                    )
                )
        )
        if (sized.isEmpty()) {
            // Above the scrims: a lone note on the tinted band stays readable
            // even when the strip is only 80 dp tall.
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
            )
        }
    }
}

/**
 * Bar opacity for a page whose first list item is a [CollectionHero]. The bar
 * is clear over the artwork and turns solid by the time the strip has scrolled
 * away, so the list never passes under a transparent bar.
 */
@Composable
fun rememberCoverStripBarAlpha(listState: LazyListState): () -> Float {
    val density = LocalDensity.current
    val stripHeightPx = with(density) {
        (LocalConfiguration.current.screenWidthDp.dp / COLLECTION_STRIP_ASPECT).toPx()
    }.coerceAtLeast(1f)
    return remember(listState, stripHeightPx) {
        {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / stripHeightPx).coerceIn(0f, 1f)
            }
        }
    }
}

/** Centered empty note below a hero; 220 dp keeps it on the first screen. */
@Composable
fun CollectionEmptyNote(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        SectionEmptyState(message)
    }
}
