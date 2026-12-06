package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import me.yoganata.zyn.ui.theme.LocalAnimations
import me.yoganata.zyn.util.Formatters

/**
 * Wave seek bar. Touch and accessibility are handled by Material3 [Slider], while
 * the track and thumb are drawn manually to match the design.
 */
@Composable
internal fun WaveSeekBar(
    songId: String,
    isPlaying: Boolean,
    durationMs: Long,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var positionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember(songId) { mutableStateOf(false) }
    var seekPreview by remember(songId) { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val animations = LocalAnimations.current

    LaunchedEffect(songId, isPlaying, safeDuration, lifecycleOwner) {
        positionMs = positionProvider()
        if (!isPlaying) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                positionMs = positionProvider()
                delay(1_000L)
            }
        }
    }

    val displayedPosition = if (isSeeking) seekPreview.toLong() else positionMs.coerceIn(0L, safeDuration)
    val accent = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val thumbColor = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fraction = (displayedPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            val centerY = size.height / 2f
            val endX = size.width
            val progressX = endX * fraction
            drawLine(
                color = trackColor,
                start = Offset(progressX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (fraction > 0f) {
                val wave = buildWavePath(size.width, size.height)
                clipRect(right = progressX) {
                    drawPath(
                        path = wave,
                        color = accent,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(progressX - 2.dp.toPx(), centerY - 9.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(4.dp.toPx(), 18.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            )
        }
        Slider(
            value = displayedPosition.toFloat(),
            onValueChange = {
                isSeeking = true
                seekPreview = it
            },
            onValueChangeFinished = {
                isSeeking = false
                positionMs = seekPreview.toLong()
                onSeek(seekPreview.toLong())
            },
            valueRange = 0f..safeDuration.toFloat(),
            modifier = Modifier.fillMaxSize(),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = Formatters.formatSeconds(displayedPosition / 1000L),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.formatSeconds(safeDuration / 1000L),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun buildWavePath(width: Float, height: Float): Path {
    val path = Path()
    val centerY = height / 2f
    val step = 12.dp.value * 2.2f
    val amplitude = 4.5f
    path.moveTo(0f, centerY)
    var x = 0f
    var up = true
    while (x < width) {
        val controlX = x + step / 2f
        val endX = (x + step).coerceAtMost(width)
        path.quadraticTo(
            controlX,
            centerY + if (up) -amplitude else amplitude,
            endX,
            centerY
        )
        x = endX
        up = !up
    }
    return path
}
