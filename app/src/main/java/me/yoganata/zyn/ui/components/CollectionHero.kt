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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.util.Formatters
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Four square covers across, so a collection page with enough artwork opens on
 * a 4:1 strip. The strip runs edge to edge and fades into the page, which lets
 * the title and stats sit on plain background instead of a scrim at 320 dp.
 */
internal const val COLLECTION_STRIP_ASPECT = 4f

/** A single strip cell never needs more than the screen width in lite mode. */
private const val STRIP_MAX_DECODE_PX = 720

/** Height of the one-line floating bar that [CollectionHeroChrome] hands over to. */
private val HeroBarHeight = 56.dp

/** One cover is a square tile, not a 4:1 crop of the only artwork on the page. */
private val CompactCoverSize = 96.dp

/**
 * Measures the hero and turns its scroll position into the floating bar's
 * background and title opacity. Both lambdas are read in the draw phase, so
 * scrolling the list does not recompose the page.
 *
 * The bar keeps its normal transparency over artwork and turns solid by the
 * time the artwork has scrolled under it. The page title inside the bar stays
 * hidden while the hero title is visible, then fades in as the hero title
 * passes behind the bar, so the page never shows the same title twice.
 */
@Stable
class CollectionHeroChrome internal constructor(
    private val barHeightPx: Float
) {
    private var heroTopPx = 0f
    private var titleTopPx = -1f
    private var titleHeightPx = 0f
    private var artworkBottomPx = -1f
    private var hasArtwork by mutableStateOf(false)

    /** Bar background: clear over artwork, solid once it has scrolled under. */
    fun backgroundAlpha(state: LazyListState): () -> Float = {
        when {
            !hasArtwork -> 1f
            artworkBottomPx < 0f -> 0f
            else -> {
                val fadeEnd = (artworkBottomPx - barHeightPx).coerceAtLeast(1f)
                (scrollPx(state) / fadeEnd).coerceIn(0f, 1f)
            }
        }
    }

    /** Bar title: hidden while the hero title is visible, then fades in. */
    fun titleAlpha(state: LazyListState): () -> Float = {
        if (state.firstVisibleItemIndex > 0) {
            // The page was restored scrolled past its hero, so there are no
            // measurements to read; the hero title is already gone.
            1f
        } else if (titleTopPx < 0f || titleHeightPx <= 0f) {
            0f
        } else {
            val barFadeEnd = if (hasArtwork && artworkBottomPx >= 0f) {
                (artworkBottomPx - barHeightPx).coerceAtLeast(1f)
            } else {
                0f
            }
            val start = maxOf(titleTopPx - barHeightPx, barFadeEnd * 0.8f)
            ((scrollPx(state) - start) / titleHeightPx).coerceIn(0f, 1f)
        }
    }

    internal fun onHeroPositioned(topPx: Float) {
        heroTopPx = topPx
    }

    internal fun onTitlePositioned(topPx: Float, heightPx: Float) {
        val top = topPx - heroTopPx
        if (abs(top - titleTopPx) >= 0.5f) titleTopPx = top
        if (abs(heightPx - titleHeightPx) >= 0.5f) titleHeightPx = heightPx
    }

    internal fun onArtworkPositioned(bottomPx: Float) {
        val bottom = bottomPx - heroTopPx
        if (abs(bottom - artworkBottomPx) >= 0.5f) artworkBottomPx = bottom
    }

    internal fun setHasArtwork(value: Boolean) {
        if (hasArtwork != value) hasArtwork = value
    }

    private fun scrollPx(state: LazyListState): Float {
        if (state.firstVisibleItemIndex > 0) return Float.MAX_VALUE
        return state.firstVisibleItemScrollOffset.toFloat()
    }
}

@Composable
fun rememberCollectionHeroChrome(): CollectionHeroChrome {
    val barHeightPx = with(LocalDensity.current) { HeroBarHeight.toPx() }
    return remember(barHeightPx) { CollectionHeroChrome(barHeightPx) }
}

/**
 * Header of a collection page: artwork, the page title and stats, and optional
 * rows directly below them (actions, search). The artwork is content-aware:
 * two to four covers keep the 4:1 strip, one cover becomes a square tile over
 * its own wash instead of a crop, and a page without artwork starts on the
 * title.
 *
 * The hero belongs to the scrolling list, so the page keeps a single 56 dp bar
 * floating above it instead of a fixed header block.
 */
@Composable
fun CollectionHero(
    title: String,
    subtitle: String,
    covers: List<String>,
    modifier: Modifier = Modifier,
    chrome: CollectionHeroChrome? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val distinct = remember(covers) {
        covers.filter { it.isNotBlank() }.distinct().take(4)
    }
    SideEffect {
        chrome?.setHasArtwork(distinct.isNotEmpty())
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { chrome?.onHeroPositioned(it.positionInRoot().y) }
    ) {
        when {
            distinct.isEmpty() -> HeroTitleBlock(
                title = title,
                subtitle = subtitle,
                chrome = chrome,
                modifier = Modifier.padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = HeroBarHeight + 8.dp
                )
            )
            distinct.size == 1 -> CompactHero(
                title = title,
                subtitle = subtitle,
                cover = distinct.first(),
                chrome = chrome
            )
            else -> {
                CollectionCoverStrip(covers = distinct, chrome = chrome)
                HeroTitleBlock(
                    title = title,
                    subtitle = subtitle,
                    chrome = chrome,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp)
                )
            }
        }
        content?.invoke(this)
    }
}

@Composable
private fun HeroTitleBlock(
    title: String,
    subtitle: String,
    chrome: CollectionHeroChrome?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                chrome?.onTitlePositioned(
                    topPx = it.positionInRoot().y,
                    heightPx = it.size.height.toFloat()
                )
            }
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
}

/**
 * One cover: a square tile next to the title over the same colour wash the
 * album and remote playlist headers use. A 4:1 band would crop away most of
 * the only artwork the page has.
 */
@Composable
private fun CompactHero(
    title: String,
    subtitle: String,
    cover: String,
    chrome: CollectionHeroChrome?
) {
    val wash = rememberArtworkWash(cover)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (wash != null) Modifier.background(wash) else Modifier)
    ) {
        // The bar is clear over the wash, so the top needs its own scrim; the
        // wash colours can be bright enough to swallow the back arrow.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HeroBarHeight + 16.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        1f to Color.Transparent
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = HeroBarHeight + 8.dp,
                    bottom = 4.dp
                )
                .onGloballyPositioned {
                    chrome?.onArtworkPositioned(
                        it.positionInRoot().y + it.size.height
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongThumbnail(
                url = cover,
                size = CompactCoverSize,
                cornerRadius = 14.dp
            )
            Spacer(Modifier.size(14.dp))
            HeroTitleBlock(
                title = title,
                subtitle = subtitle,
                chrome = chrome,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Two to four distinct covers side by side, scrolled with the page. */
@Composable
private fun CollectionCoverStrip(
    covers: List<String>,
    chrome: CollectionHeroChrome?
) {
    val density = LocalDensity.current
    val screenWidthPx = with(density) {
        LocalConfiguration.current.screenWidthDp.dp.roundToPx()
    }
    val stripHeightPx = (screenWidthPx / COLLECTION_STRIP_ASPECT).roundToInt()
    val slotPx = (screenWidthPx / covers.size.coerceAtLeast(1)).coerceAtLeast(1)
    val decodePx = minOf(STRIP_MAX_DECODE_PX, maxOf(slotPx, stripHeightPx))
    // YouTube treats `=w-h` as a bounding box that keeps the aspect ratio, so
    // asking for the wide slot (720x180) returns a 180x180 square and the 4:1
    // crop upscales it. Ask for a square at the slot width; Crop takes the band.
    val sized = remember(covers, slotPx) {
        covers.map { Formatters.thumbnailUrlFor(it, slotPx) }
    }
    val pageBackground = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(COLLECTION_STRIP_ASPECT)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onGloballyPositioned {
                chrome?.onArtworkPositioned(
                    it.positionInRoot().y + it.size.height
                )
            }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            sized.forEach { url ->
                CoverImage(
                    url = url,
                    targetSizePx = decodePx,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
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
