package me.yoganata.zyn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * Collage cover for a local playlist, matching YouTube Music: up to four
 * distinct song covers fill the square two by two, and a lone third cover
 * takes the bottom half on its own. Playlists without covers keep the music
 * note fallback.
 *
 * @param fallbackColors Optional two-stop gradient behind the fallback icon,
 * so sections without artwork (the device library) still carry their hub
 * card's color.
 */
@Composable
fun PlaylistMosaic(
    thumbnails: List<String>,
    size: Dp,
    decodeSizePx: Int,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    fallbackColors: List<androidx.compose.ui.graphics.Color>? = null
) {
    val covers = remember(thumbnails) {
        thumbnails.filter { it.isNotBlank() }.distinct().take(4)
    }
    val fallbackBackground = if (fallbackColors != null && fallbackColors.size >= 2) {
        androidx.compose.ui.graphics.Brush.linearGradient(fallbackColors)
    } else {
        null
    }
    // One shared fallback brush: recreating it per composition kept the
    // empty tile visibly different from the hub card's gradient.
    val fallbackBrush = remember(fallbackColors) { fallbackBackground }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (fallbackBrush != null) {
                    Modifier.background(fallbackBrush)
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (covers.isEmpty()) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.5f)
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                covers.chunked(2).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        row.forEach { url ->
                            AsyncImage(
                                model = coverImageRequest(url, decodeSizePx),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}
