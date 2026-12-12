package me.yoganata.zyn.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import me.yoganata.zyn.R
import me.yoganata.zyn.ui.components.CoverImage
import me.yoganata.zyn.ui.components.PlaylistMosaic
import me.yoganata.zyn.ui.theme.LocalCoverQuality
import me.yoganata.zyn.ui.theme.LocalLiteMode
import me.yoganata.zyn.util.Formatters
import kotlin.math.roundToInt

/**
 * The seven library sections as one stacked card deck: the first card carries
 * the cover strip and the first names, the six behind it keep their header
 * visible and open their section in one tap. Peeks are tinted per section so
 * the stack reads as seven distinct places, not a repeated row.
 */
@Composable
internal fun SectionDeck(
    sections: List<HubSection>,
    onOpenSection: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val front = sections.firstOrNull() ?: return
    Column(modifier = modifier.fillMaxWidth()) {
        DeckFrontCard(
            section = front,
            onClick = { onOpenSection(front.section) }
        )
        sections.drop(1).forEachIndexed { index, section ->
            DeckPeekCard(
                section = section,
                onClick = { onOpenSection(section.section) },
                modifier = Modifier
                    .zIndex((sections.size - index).toFloat())
                    .deckOverlap()
            )
        }
    }
}

@Composable
private fun DeckFrontCard(
    section: HubSection,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val top = section.frontTop()
    val bottom = section.frontBottom()
    val liteMode = LocalLiteMode.current
    val elevation = if (liteMode) {
        Modifier
    } else {
        Modifier.shadow(10.dp, shape = shape, clip = false)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(10f)
            .then(elevation)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(1.dp, section.colors.last().copy(alpha = 0.38f), shape)
            .clickable(onClick = onClick)
    ) {
        DeckCoverStrip(covers = section.covers, fadeColor = top)
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = section.countText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = section.previewText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.collection_open),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DeckPeekCard(
    section: HubSection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DeckPeekHeight)
            .clip(shape)
            .background(section.peekSurface())
            .border(1.dp, section.colors.last().copy(alpha = 0.28f), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = DeckOverlap)
                .clickable(onClick = onClick)
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistMosaic(
                thumbnails = section.covers,
                size = 32.dp,
                decodeSizePx = DeckMosaicDecodePx,
                cornerRadius = 9.dp,
                fallbackColors = section.colors
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = section.countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DeckCoverStrip(covers: List<String>, fadeColor: Color) {
    val shown = remember(covers) {
        covers.filter { it.isNotBlank() }.distinct().take(4)
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(DeckStripHeight)
    ) {
        if (shown.isNotEmpty()) {
            val density = LocalDensity.current
            val cap = LocalCoverQuality.current.maxDecodePx
            val cellPx = with(density) { (maxWidth / shown.size).toPx().roundToInt() }
                .coerceIn(64, cap)
            Row(modifier = Modifier.fillMaxSize()) {
                shown.forEach { url ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(fadeColor)
                    ) {
                        CoverImage(
                            url = remember(url, cellPx) {
                                Formatters.thumbnailUrlFor(url, cellPx)
                            },
                            targetSizePx = cellPx,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.5f to Color.Transparent,
                        1f to fadeColor
                    )
                )
        )
    }
}

private fun Modifier.deckOverlap(overlap: Dp = DeckOverlap): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val overlapPx = overlap.roundToPx()
    layout(placeable.width, (placeable.height - overlapPx).coerceAtLeast(0)) {
        placeable.placeRelative(0, -overlapPx)
    }
}

private fun HubSection.frontTop(): Color =
    lerp(colors.last(), DeckBase, 0.42f)

private fun HubSection.frontBottom(): Color =
    lerp(colors.first(), DeckBase, 0.28f)

private fun HubSection.peekSurface(): Color =
    lerp(colors.first(), DeckBase, 0.32f)

private fun HubSection.previewText(): String =
    previewNames.take(3).joinToString(" · ").ifEmpty { emptyText }

internal data class HubSection(
    val title: String,
    val countText: String,
    val covers: List<String>,
    val colors: List<Color>,
    val section: Int,
    val previewNames: List<String>,
    val emptyText: String
)

private val DeckBase = Color(0xFF0F0F12)
private val DeckPeekHeight = 58.dp
private val DeckOverlap = 8.dp
private val DeckStripHeight = 72.dp
private const val DeckMosaicDecodePx = 120
