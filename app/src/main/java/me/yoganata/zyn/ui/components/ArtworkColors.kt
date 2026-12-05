package me.yoganata.zyn.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yoganata.zyn.ui.theme.AppColors

/**
 * Bounded cover color extraction: 32×32 bitmap, simple quantization, and a
 * 32-entry LRU cache. No Palette API, no blur, and no animated cover so it stays
 * light on 2–3 GB devices.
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
            val colors = runCatching { extract(context, url) }.getOrDefault(fallback)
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
        val image = (result as? SuccessResult)?.image ?: return fallback
        val bitmap = when (image) {
            is BitmapImage -> image.bitmap
            else -> {
                val copy = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
                image.draw(Canvas(copy))
                copy
            }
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
 * Returns three gradient colors for [url]. The initial value is the design's
 * maroon gradient so the transition does not flicker while extraction runs.
 */
@Composable
fun rememberArtworkGradient(url: String): List<Color> {
    val context = LocalContext.current
    val colors by produceState(
        initialValue = ArtworkColorExtractor.fallbackColors(),
        key1 = url
    ) {
        value = ArtworkColorExtractor.load(context, url)
    }
    return colors
}
