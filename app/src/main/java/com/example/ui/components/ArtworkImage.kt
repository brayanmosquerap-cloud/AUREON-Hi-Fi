package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.AlbumColorPalette
import com.example.ui.theme.AureonDisplayFontFamily
import kotlin.math.cos
import kotlin.math.sin

/**
 * Strictly 1:1 square artwork renderer using Coil (memory + disk cache) with graceful
 * audiophile geometric placeholder whenever local embedded art is absent or corrupt.
 */
@Composable
fun ArtworkImage(
    artworkUri: String?,
    title: String,
    palette: AlbumColorPalette,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    seed: Int = title.hashCode(),
    isThumbnail: Boolean = false,
) {
    var loadFailed by remember(artworkUri) { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(Color(palette.darkArgb)),
        contentAlignment = Alignment.Center,
    ) {
        if (!artworkUri.isNullOrBlank() && !loadFailed) {
            val context = LocalContext.current
            val request = remember(artworkUri, isThumbnail) {
                ImageRequest.Builder(context)
                    .data(artworkUri)
                    .crossfade(true)
                    .size(if (isThumbnail) 160 else 720)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AudiophileArtworkFallback(
                title = title,
                palette = palette,
                seed = seed,
                isThumbnail = isThumbnail,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun AudiophileArtworkFallback(
    title: String,
    palette: AlbumColorPalette,
    seed: Int,
    isThumbnail: Boolean,
    modifier: Modifier = Modifier,
) {
    val dominant = Color(palette.dominantArgb)
    val dark = Color(palette.darkArgb)
    val vibrant = Color(palette.vibrantArgb)
    val secondary = Color(palette.secondaryArgb)
    val textColor = Color(palette.onCardTextArgb)

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(dominant, dark),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                )
            )
            // Ambient radial acoustic bloom
            val cx = size.width * (0.35f + ((seed and 3) * 0.1f))
            val cy = size.height * (0.32f + (((seed shr 2) and 3) * 0.1f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(vibrant.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(cx, cy),
                radius = size.minDimension * 0.65f,
            )

            // Subtle audiophile vinyl grooves
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.44f
            val ringCount = if (isThumbnail) 3 else 7
            for (r in 1..ringCount) {
                val radius = maxR * (0.28f + 0.72f * (r.toFloat() / ringCount))
                drawCircle(
                    color = secondary.copy(alpha = if (r == ringCount) 0.35f else 0.18f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = if (isThumbnail) 1.2f else 1.8f),
                )
            }
            // Precision center spindle dot
            val angle = (seed % 360) * (Math.PI / 180.0)
            drawCircle(
                color = vibrant.copy(alpha = 0.85f),
                radius = size.minDimension * 0.09f,
                center = center,
            )
            drawCircle(
                color = dark,
                radius = size.minDimension * 0.03f,
                center = center,
            )
            if (!isThumbnail) {
                val p1 = Offset(
                    center.x + (cos(angle) * maxR * 0.65f).toFloat(),
                    center.y + (sin(angle) * maxR * 0.65f).toFloat(),
                )
                drawCircle(
                    color = textColor.copy(alpha = 0.25f),
                    radius = size.minDimension * 0.025f,
                    center = p1,
                )
            }
        }

        if (!isThumbnail) {
            val monogram = remember(title) {
                title.split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifBlank { "A" }
            }
            Text(
                text = monogram,
                color = textColor.copy(alpha = 0.22f),
                fontFamily = AureonDisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
            )
        }
    }
}
