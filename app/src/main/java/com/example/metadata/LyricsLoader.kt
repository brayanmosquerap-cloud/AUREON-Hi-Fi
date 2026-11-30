package com.example.metadata

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.model.LyricLine
import com.example.model.LyricsData
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LyricsLoader(private val context: Context) {

    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

    /**
     * Loads strictly local lyrics (.lrc or .txt sidecar files beside the track).
     * Never invents lyrics or calls external APIs.
     */
    suspend fun loadLyricsForTrack(track: Track): LyricsData? = withContext(Dispatchers.IO) {
        if (track.isDemo) return@withContext null

        val lrcContent = findSidecarFileContent(track)
        if (lrcContent.isNullOrBlank()) return@withContext null

        parseLyrics(track.id, lrcContent, "Archivo local .lrc")
    }

    fun parseLyrics(trackId: String, rawText: String, sourceLabel: String): LyricsData? {
        val synced = mutableListOf<LyricLine>()
        val unsynced = mutableListOf<LyricLine>()

        rawText.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = lrcLineRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = matches.last().groupValues[4].trim()
                if (lyricText.isNotEmpty()) {
                    matches.forEach { m ->
                        val mins = m.groupValues[1].toLongOrNull() ?: 0L
                        val secs = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val millis = when (fracStr.length) {
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val timestampMs = mins * 60_000L + secs * 1_000L + millis
                        synced += LyricLine(timestampMs = timestampMs, text = lyricText)
                    }
                }
            } else if (!trimmed.startsWith("[")) {
                unsynced += LyricLine(timestampMs = null, text = trimmed)
            }
        }

        return when {
            synced.isNotEmpty() -> LyricsData(
                trackId = trackId,
                lines = synced.sortedBy { it.timestampMs },
                isSynced = true,
                sourceLabel = sourceLabel,
            )
            unsynced.isNotEmpty() -> LyricsData(
                trackId = trackId,
                lines = unsynced,
                isSynced = false,
                sourceLabel = sourceLabel,
            )
            else -> null
        }
    }

    private fun findSidecarFileContent(track: Track): String? {
        val baseName = track.fileName.substringBeforeLast('.')
        if (baseName.isBlank()) return null

        // Resolve absolute path if accessible on local storage
        val directPath = resolveFilePath(Uri.parse(track.contentUri))
        if (directPath != null) {
            val parent = File(directPath).parentFile
            if (parent != null && parent.exists() && parent.canRead()) {
                val candidates = listOf(
                    File(parent, "$baseName.lrc"),
                    File(parent, "$baseName.LRC"),
                    File(parent, "$baseName.txt"),
                )
                for (candidate in candidates) {
                    if (candidate.exists() && candidate.canRead()) {
                        return runCatching { candidate.readText(Charsets.UTF_8) }.getOrNull()
                    }
                }
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun resolveFilePath(uri: Uri): String? {
        if (uri.scheme == "file") return uri.path
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Audio.Media.DATA),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
