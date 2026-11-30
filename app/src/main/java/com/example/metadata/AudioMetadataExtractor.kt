package com.example.metadata

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.model.AudioMetadata
import com.example.utilities.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AudioMetadataExtractor(private val context: Context) {

    /**
     * Reads genuine audio stream technical properties from the local URI using MediaExtractor
     * and MediaMetadataRetriever. Missing properties remain null (never invented).
     */
    suspend fun extractMetadata(
        contentUri: Uri,
        fallbackMime: String? = null,
        fallbackFileName: String? = null,
        fallbackSizeBytes: Long? = null,
    ): AudioMetadata = withContext(Dispatchers.IO) {
        var mimeType: String? = fallbackMime
        var sampleRate: Int? = null
        var channelCount: Int? = null
        var bitDepth: Int? = null
        var bitrate: Int? = null

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, contentUri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME)
                if (trackMime?.startsWith("audio/") == true) {
                    mimeType = trackMime
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        val br = format.getInteger(MediaFormat.KEY_BIT_RATE)
                        if (br > 0) bitrate = br
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                        format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                    ) {
                        bitDepth = pcmEncodingToBitDepth(format.getInteger(MediaFormat.KEY_PCM_ENCODING))
                    }
                    if (bitDepth == null && format.containsKey("bits-per-sample")) {
                        val bps = runCatching { format.getInteger("bits-per-sample") }.getOrNull()
                        if (bps != null && bps in 8..64) bitDepth = bps
                    }
                    break
                }
            }
        } catch (_: Exception) {
            // Gracefully tolerate corrupt or unsupported container metadata
        } finally {
            runCatching { extractor.release() }
        }

        if (bitrate == null || sampleRate == null) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, contentUri)
                if (bitrate == null) {
                    bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (sampleRate == null) {
                        sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                    }
                    if (bitDepth == null) {
                        bitDepth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
                    }
                }
            } catch (_: Exception) {
                // Ignore retriever failure on unsupported files
            } finally {
                runCatching { retriever.release() }
            }
        }

        val formatLabel = Formatters.inferFormatLabelFromMimeOrName(mimeType, fallbackFileName)
        AudioMetadata(
            formatLabel = formatLabel,
            codec = mimeType,
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            bitrateBps = bitrate,
            channelCount = channelCount,
            fileSizeBytes = fallbackSizeBytes,
            mimeType = mimeType,
        )
    }

    private fun pcmEncodingToBitDepth(encoding: Int): Int? = when (encoding) {
        AudioFormat.ENCODING_PCM_8BIT -> 8
        AudioFormat.ENCODING_PCM_16BIT -> 16
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
        else -> null
    }
}
