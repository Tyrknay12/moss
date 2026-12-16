package dev.tyrknay.moss.core.ui.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import coil.Coil
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** Background pair derived from the current cover, dark enough for white text. */
data class CoverColors(val primary: Color, val secondary: Color)

/**
 * Extracts a muted, dark tint from cover art, cached per artwork URL.
 * The hue comes from the average of non-extreme pixels; saturation and
 * brightness are clamped so lyrics and controls keep their contrast.
 */
object ArtworkColors {

    private val cache = LruCache<String, CoverColors>(48)

    suspend fun colorsFor(context: Context, url: String?): CoverColors? {
        if (url.isNullOrBlank()) return null
        cache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(64, 64)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request)
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                extract(bitmap)?.also { cache.put(url, it) }
            }.getOrNull()
        }
    }

    private fun extract(bitmap: Bitmap): CoverColors? {
        val width = bitmap.width
        val height = bitmap.height
        if (width == 0 || height == 0) return null
        val stepX = max(1, width / 24)
        val stepY = max(1, height / 24)
        var red = 0.0
        var green = 0.0
        var blue = 0.0
        var count = 0
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = pixel ushr 24 and 0xFF
                val r = pixel shr 16 and 0xFF
                val g = pixel shr 8 and 0xFF
                val b = pixel and 0xFF
                val luminance = (r + g + b) / 3.0
                if (alpha > 200 && luminance in 12.0..244.0) {
                    red += r
                    green += g
                    blue += b
                    count++
                }
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return null
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(
            (red / count).toInt().coerceIn(0, 255),
            (green / count).toInt().coerceIn(0, 255),
            (blue / count).toInt().coerceIn(0, 255),
            hsv,
        )
        hsv[1] = max(hsv[1], 0.42f)
        hsv[2] = hsv[2].coerceIn(0.20f, 0.34f)
        val primary = Color(android.graphics.Color.HSVToColor(hsv))
        val secondaryHsv = hsv.copyOf().also {
            it[0] = (it[0] + 32f) % 360f
            it[2] = (it[2] * 0.7f).coerceAtLeast(0.12f)
        }
        val secondary = Color(android.graphics.Color.HSVToColor(secondaryHsv))
        return CoverColors(primary, secondary)
    }
}
