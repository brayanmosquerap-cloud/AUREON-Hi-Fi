package com.example.metadata

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.example.model.AlbumColorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PaletteExtractor(private val context: Context) {

    /**
     * Loads a downsampled bitmap from artworkUri or embedded audio file picture, then runs
     * AndroidX Palette to derive refined, contrast-safe AMOLED audiophile colors.
     */
    suspend fun extractFromUri(artworkUri: String?, fallbackTrackUri: String? = null): AlbumColorPalette =
        withContext(Dispatchers.Default) {
            val bitmap = loadSmallBitmap(artworkUri) ?: loadEmbeddedBitmap(fallbackTrackUri)
            if (bitmap == null) {
                AlbumColorPalette.Default
            } else {
                try {
                    extractFromBitmap(bitmap)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
        }

    fun extractFromBitmap(bitmap: Bitmap): AlbumColorPalette {
        val palette = Palette.from(bitmap)
            .maximumColorCount(16)
            .generate()

        val rawDominant = palette.getDominantColor(
            palette.getDarkVibrantColor(
                palette.getDarkMutedColor(AlbumColorPalette.Default.dominantArgb)
            )
        )
        val rawVibrant = palette.getVibrantColor(
            palette.getLightVibrantColor(rawDominant)
        )
        val rawSecondary = palette.getMutedColor(
            palette.getDarkMutedColor(rawDominant)
        )

        // Clamp luminance and saturation so expanded cards stay refined, cinematic, and readable
        val cardBg = clampForCardSurface(rawDominant)
        val darkSurface = darkenColor(cardBg, 0.55f)
        val vibrantAccent = clampForAccent(rawVibrant)

        // Spines preserve recognizable album hue (including warm light spines like "Blonde")
        val spineBg = clampForSpine(rawDominant)
        val onCardPrimary = pickContrastText(cardBg)
        val onCardSecondary = ColorUtils.setAlphaComponent(onCardPrimary, 185)
        val onSpineText = pickContrastText(spineBg)

        return AlbumColorPalette(
            dominantArgb = cardBg,
            secondaryArgb = clampForCardSurface(rawSecondary),
            darkArgb = darkSurface,
            vibrantArgb = vibrantAccent,
            onCardTextArgb = onCardPrimary,
            onCardSecondaryTextArgb = onCardSecondary,
            spineBackgroundArgb = spineBg,
            onSpineTextArgb = onSpineText,
        )
    }

    private fun clampForCardSurface(argb: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceIn(0.12f, 0.62f)
        hsl[2] = hsl[2].coerceIn(0.14f, 0.30f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun clampForSpine(argb: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceIn(0.08f, 0.58f)
        hsl[2] = hsl[2].coerceIn(0.16f, 0.68f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun clampForAccent(argb: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceIn(0.35f, 0.72f)
        hsl[2] = hsl[2].coerceIn(0.45f, 0.65f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun darkenColor(argb: Int, factor: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[2] = (hsl[2] * factor).coerceIn(0.05f, 0.18f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun pickContrastText(backgroundArgb: Int): Int {
        val luminance = ColorUtils.calculateLuminance(backgroundArgb)
        return if (luminance > 0.42) {
            AndroidColor.rgb(20, 20, 24)
        } else {
            AndroidColor.rgb(245, 245, 247)
        }
    }

    private fun loadSmallBitmap(uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 160)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    private fun loadEmbeddedBitmap(trackUriString: String?): Bitmap? {
        if (trackUriString.isNullOrBlank()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(trackUriString))
            val picture = retriever.embeddedPicture ?: return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 4
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(picture, 0, picture.size, opts)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun computeSampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        while (width / sample > target * 2 || height / sample > target * 2) {
            sample *= 2
        }
        return sample
    }
}
