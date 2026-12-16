package dev.tyrknay.moss.core.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest

private data class CoverPalette(val base: Color, val middle: Color, val accent: Color)

private val coverPalettes = listOf(
    CoverPalette(Color(0xFF1B3326), Color(0xFF3E6B4E), Color(0xFFA8D5B5)),
    CoverPalette(Color(0xFF132F36), Color(0xFF2B5960), Color(0xFF9CC9C2)),
    CoverPalette(Color(0xFF2A2234), Color(0xFF55415E), Color(0xFFD0B6D6)),
    CoverPalette(Color(0xFF32281A), Color(0xFF665231), Color(0xFFD9C9A3)),
    CoverPalette(Color(0xFF2B1F22), Color(0xFF5C3B40), Color(0xFFD9A9AE)),
)

@Composable
private fun paletteFor(seed: String?): CoverPalette =
    remember(seed) {
        val hash = (seed?.hashCode() ?: 0).let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
        coverPalettes[hash % coverPalettes.size]
    }

/** Cover art with a branded placeholder; always resized by the server/Coil. */
@Composable
fun CoverArt(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val context = LocalContext.current
    if (url.isNullOrBlank()) {
        CoverPlaceholder(seed = null, modifier = modifier.clip(shape))
        return
    }
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .build(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier.then(Modifier.clip(shape)),
        loading = { CoverPlaceholder(seed = url, modifier = Modifier.fillMaxSize()) },
        error = { CoverPlaceholder(seed = url, modifier = Modifier.fillMaxSize()) },
        success = {
            androidx.compose.foundation.Image(
                painter = painter,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        },
    )
}

/**
 * Deterministic artwork placeholder: the seed picks one of the Moss palettes,
 * then concentric rings and the Moss mark are drawn on top.
 */
@Composable
private fun CoverPlaceholder(seed: String?, modifier: Modifier = Modifier) {
    val palette = paletteFor(seed)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(palette.base, palette.middle)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            repeat(4) { index ->
                val radius = maxRadius * (0.42f + index * 0.16f)
                drawCircle(
                    color = palette.accent.copy(alpha = 0.10f + index * 0.04f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = size.minDimension * 0.006f),
                )
            }
            drawCircle(
                color = palette.accent.copy(alpha = 0.18f),
                radius = maxRadius * 0.2f,
                center = center,
            )
        }
        MossMark(
            modifier = Modifier.scale(2.2f),
            color = palette.accent.copy(alpha = 0.9f),
        )
    }
}
