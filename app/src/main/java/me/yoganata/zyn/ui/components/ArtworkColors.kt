package me.yoganata.zyn.ui.components

import android.content.Context
import android.os.Build
import android.util.Log
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yoganata.zyn.ui.theme.AppColors
import me.yoganata.zyn.ui.theme.LocalMotion
import me.yoganata.zyn.ui.theme.Motion

/**
 * Bounded cover color extraction: 32×32 bitmap, simple quantization, and a
 * 32-entry LRU cache. No Palette API and no blur, so it stays light on 2–3 GB
 * devices.
 */
object ArtworkColorExtractor {

    private val cache = object : LinkedHashMap<String, List<Color>>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, List<Color>>?
        ): Boolean = size > CACHE_MAX
    }

    private val fallback = listOf(
        Color(0xFF5E1431),
        Color(0xFF2B0D1B),
        AppColors.Background
    )

    fun fallbackColors(): List<Color> = fallback

    suspend fun load(context: Context, url: String): List<Color> {
        if (url.isBlank()) return fallback
        synchronized(cache) { cache[url] }?.let { return it }
        return withContext(Dispatchers.Default) {
            val colors = runCatching { extract(context, url) }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    Log.w("Zyn", "Cover color extraction failed", error)
                }
                .getOrDefault(fallback)
            synchronized(cache) { cache[url] = colors }
            colors
        }
    }

    private suspend fun extract(context: Context, url: String): List<Color> {
        val loader = SingletonImageLoader.get(context)
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(32, 32)
            .build()
        val result = loader.execute(request)
        if (result !is SuccessResult) {
            Log.w("Zyn", "Cover color load failed: ${(result as? ErrorResult)?.throwable}")
            return fallback
        }
        val image = result.image
        val source = when (image) {
            is BitmapImage -> image.bitmap
            else -> {
                val copy = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
                image.draw(Canvas(copy))
                copy
            }
        }
        // Coil decodes to a hardware bitmap on API 26+; getPixel() throws on it.
        // A 32x32 software copy is cheap and keeps the extraction working.
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        ) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: run {
                Log.w("Zyn", "Cover color bitmap copy failed")
                return fallback
            }
        } else {
            source
        }
        if (bitmap.width <= 0 || bitmap.height <= 0) return fallback

        val buckets = HashMap<Int, IntArray>(64)
        val width = bitmap.width
        val height = bitmap.height
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = AndroidColor.alpha(pixel)
                if (alpha < 128) continue
                val r = AndroidColor.red(pixel)
                val g = AndroidColor.green(pixel)
                val b = AndroidColor.blue(pixel)
                val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                val bucket = buckets.getOrPut(key) { IntArray(4) }
                bucket[0] += 1
                bucket[1] += r
                bucket[2] += g
                bucket[3] += b
            }
        }
        if (buckets.isEmpty()) return fallback

        var bestScore = -1f
        var best = fallback[0]
        for ((key, bucket) in buckets) {
            val count = bucket[0]
            if (count == 0) continue
            val r = bucket[1] / count
            val g = bucket[2] / count
            val b = bucket[3] / count
            val hsv = FloatArray(3)
            AndroidColor.RGBToHSV(r, g, b, hsv)
            val score = count * (0.55f + hsv[1])
            if (score > bestScore) {
                bestScore = score
                best = Color(AndroidColor.rgb(r, g, b))
            }
            // Skip color buckets that are too dark or too washed out.
            if (hsv[2] < 0.12f) continue
            val keySaturation = ((key shr 8) and 0xF) / 15f
            if (keySaturation < 0.12f && hsv[1] < 0.12f) continue
        }

        val enhanced = enhance(best)
        return listOf(
            darken(enhanced, 0.36f),
            darken(enhanced, 0.20f),
            AppColors.Background
        )
    }

    private fun enhance(color: Color): Color {
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV(
            (color.red * 255f).toInt(),
            (color.green * 255f).toInt(),
            (color.blue * 255f).toInt(),
            hsv
        )
        hsv[1] = hsv[1].coerceAtLeast(0.42f)
        hsv[2] = hsv[2].coerceIn(0.30f, 0.70f)
        return Color(AndroidColor.HSVToColor(hsv))
    }

    private fun darken(color: Color, value: Float): Color {
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV(
            (color.red * 255f).toInt(),
            (color.green * 255f).toInt(),
            (color.blue * 255f).toInt(),
            hsv
        )
        hsv[1] = hsv[1].coerceAtLeast(0.38f)
        hsv[2] = value
        return Color(AndroidColor.HSVToColor(hsv))
    }

    private const val CACHE_MAX = 32
}

/**
 * Returns three gradient colors for [url], animating to the extracted palette.
 * The previous colors stay on screen while the next cover is decoded, so a song
 * change never flashes the fallback.
 */
@Composable
fun rememberAnimatedArtworkGradient(url: String, motion: Motion): List<Color> {
    val context = LocalContext.current
    var target by remember { mutableStateOf(ArtworkColorExtractor.fallbackColors()) }
    LaunchedEffect(url) {
        target = ArtworkColorExtractor.load(context, url)
    }
    val spec = motion.spec<Color>(motion.long)
    val first by animateColorAsState(target[0], spec, label = "artwork-1")
    val second by animateColorAsState(target[1], spec, label = "artwork-2")
    val third by animateColorAsState(target[2], spec, label = "artwork-3")
    return remember(first, second, third) { listOf(first, second, third) }
}

/**
 * A page-header wash taken from [url]: the cover's palette at the top, fading
 * into the page background. Returns null for a blank URL so empty pages keep
 * the plain background. Uses the same 32 px extractor as the player, so a
 * detail header adds only a tiny bitmap and never needs a blur.
 */
@Composable
fun rememberArtworkWash(url: String): Brush? {
    if (url.isBlank()) return null
    val colors = rememberAnimatedArtworkGradient(url, LocalMotion.current)
    return remember(colors) {
        Brush.verticalGradient(
            0f to colors[0].copy(alpha = 0.80f),
            0.45f to colors[1].copy(alpha = 0.45f),
            1f to Color.Transparent
        )
    }
}

/**
 * Keeps the previous cover URL until [url] has been decoded, so the player can
 * crossfade only when the new artwork is ready. Returns [url] immediately when
 * it is blank or already displayed.
 */
@Composable
fun rememberReadyCover(url: String, sizePx: Int): String {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(url) }
    LaunchedEffect(url, sizePx) {
        if (url == ready) return@LaunchedEffect
        if (url.isNotBlank()) {
            runCatching {
                SingletonImageLoader.get(context).execute(
                    ImageRequest.Builder(context)
                        .data(url)
                        // Matches coverCropRequest's 2:1 box, so the preloaded
                        // bitmap is the one the player draws.
                        .size(sizePx * 2, sizePx)
                        .build()
                )
            }.onFailure { Log.w("Zyn", "Cover preload failed", it) }
        }
        ready = url
    }
    return ready
}
