package com.example.utilities

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.model.AlbumColorPalette
import java.util.Locale

object Formatters {

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatTotalDurationReadable(ms: Long): String {
        if (ms <= 0L) return "0 min"
        val totalMinutes = ms / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours} h ${minutes} min"
            hours > 0L -> "${hours} h"
            else -> "$minutes min"
        }
    }

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return "No disponible"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun formatTrackCount(count: Int): String =
        if (count == 1) "1 canción" else "$count canciones"

    fun formatAlbumCount(count: Int): String =
        if (count == 1) "1 álbum" else "$count álbumes"

    fun inferFormatLabelFromMimeOrName(mimeType: String?, fileName: String?): String? {
        val ext = fileName?.substringAfterLast('.', "")?.uppercase(Locale.US).orEmpty()
        return when {
            mimeType?.contains("flac", ignoreCase = true) == true || ext == "FLAC" -> "FLAC"
            mimeType?.contains("wav", ignoreCase = true) == true || mimeType?.contains("x-wav", ignoreCase = true) == true || ext == "WAV" -> "WAV"
            mimeType?.contains("alac", ignoreCase = true) == true || ext == "ALAC" -> "ALAC"
            mimeType?.contains("opus", ignoreCase = true) == true || ext == "OPUS" -> "OPUS"
            mimeType?.contains("ogg", ignoreCase = true) == true || mimeType?.contains("vorbis", ignoreCase = true) == true || ext == "OGG" -> "OGG"
            mimeType?.contains("mp4", ignoreCase = true) == true || mimeType?.contains("aac", ignoreCase = true) == true || ext == "M4A" -> "M4A"
            ext == "AAC" -> "AAC"
            mimeType?.contains("mpeg", ignoreCase = true) == true || ext == "MP3" -> "MP3"
            ext.isNotBlank() && ext.length <= 5 -> ext
            else -> null
        }
    }

    fun isSupportedAudioExtension(fileName: String?): Boolean {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US) ?: return false
        return ext in setOf("flac", "wav", "mp3", "aac", "m4a", "ogg", "opus", "alac")
    }
}

fun lerpPalette(a: AlbumColorPalette, b: AlbumColorPalette, fraction: Float): AlbumColorPalette {
    val t = fraction.coerceIn(0f, 1f)
    fun lerpArgb(c1: Int, c2: Int): Int {
        val blended = lerp(Color(c1), Color(c2), t)
        return android.graphics.Color.argb(
            (blended.alpha * 255f).toInt(),
            (blended.red * 255f).toInt(),
            (blended.green * 255f).toInt(),
            (blended.blue * 255f).toInt(),
        )
    }
    return AlbumColorPalette(
        dominantArgb = lerpArgb(a.dominantArgb, b.dominantArgb),
        secondaryArgb = lerpArgb(a.secondaryArgb, b.secondaryArgb),
        darkArgb = lerpArgb(a.darkArgb, b.darkArgb),
        vibrantArgb = lerpArgb(a.vibrantArgb, b.vibrantArgb),
        onCardTextArgb = lerpArgb(a.onCardTextArgb, b.onCardTextArgb),
        onCardSecondaryTextArgb = lerpArgb(a.onCardSecondaryTextArgb, b.onCardSecondaryTextArgb),
        spineBackgroundArgb = lerpArgb(a.spineBackgroundArgb, b.spineBackgroundArgb),
        onSpineTextArgb = lerpArgb(a.onSpineTextArgb, b.onSpineTextArgb),
    )
}
