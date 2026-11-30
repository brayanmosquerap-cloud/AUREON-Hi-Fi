package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.model.AudioMetadata
import com.example.utilities.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bridge exposing genuine ExoPlayer audioSessionId and decoded stream Format
 * to the Equalizer controller and UI technical readout.
 */
object PlaybackEngineBridge {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _decodedFormat = MutableStateFlow<AudioMetadata?>(null)
    val decodedFormat: StateFlow<AudioMetadata?> = _decodedFormat.asStateFlow()

    internal fun updateAudioSessionId(sessionId: Int) {
        if (sessionId > 0) _audioSessionId.value = sessionId
    }

    internal fun updateDecodedFormat(metadata: AudioMetadata?) {
        _decodedFormat.value = metadata
    }
}

class AureonPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true) // Auto-pauses when headphones/Bluetooth disconnect
            .setWakeMode(C.WAKE_MODE_LOCAL)    // Keeps audio running smoothly with screen off
            .build()

        PlaybackEngineBridge.updateAudioSessionId(exoPlayer.audioSessionId)

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlaybackEngineBridge.updateAudioSessionId(audioSessionId)
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioFormat = extractSelectedAudioFormat(tracks)
                PlaybackEngineBridge.updateDecodedFormat(audioFormat)
            }
        })

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityIntent)
            .build()
        player = exoPlayer
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    @OptIn(UnstableApi::class)
    private fun extractSelectedAudioFormat(tracks: Tracks): AudioMetadata? {
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO && group.isSelected) {
                for (i in 0 until group.length) {
                    if (group.isTrackSelected(i)) {
                        val format: Format = group.getTrackFormat(i)
                        val sampleRate = format.sampleRate.takeIf { it != Format.NO_VALUE && it > 0 }
                        val channels = format.channelCount.takeIf { it != Format.NO_VALUE && it > 0 }
                        val bitrate = format.bitrate.takeIf { it != Format.NO_VALUE && it > 0 }
                        val bitDepth = when (format.pcmEncoding) {
                            C.ENCODING_PCM_8BIT -> 8
                            C.ENCODING_PCM_16BIT -> 16
                            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
                            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
                            else -> null
                        }
                        val mime = format.sampleMimeType ?: format.containerMimeType
                        return AudioMetadata(
                            formatLabel = Formatters.inferFormatLabelFromMimeOrName(mime, null),
                            codec = format.codecs ?: mime,
                            sampleRateHz = sampleRate,
                            bitDepth = bitDepth,
                            bitrateBps = bitrate,
                            channelCount = channels,
                            mimeType = mime,
                        )
                    }
                }
            }
        }
        return null
    }
}
