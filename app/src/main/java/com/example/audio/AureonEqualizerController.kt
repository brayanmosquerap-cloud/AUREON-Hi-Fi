package com.example.audio

import android.media.audiofx.Equalizer
import com.example.model.EqualizerBand
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wraps the real Android AudioEffect Equalizer bound strictly to ExoPlayer's live audioSessionId.
 * Dynamically adapts band count and center frequencies to what the hardware DSP genuinely provides.
 * Never simulates 10 bands if the audio engine provides a different number, and includes zero volume controls.
 */
class AureonEqualizerController {

    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = 0

    private val _state = MutableStateFlow(
        EqualizerState(
            isSupported = false,
            isEnabled = false,
            statusMessage = "Inicia la reproducción de una pista local para enlazar el ecualizador del sistema a la sesión de audio.",
        )
    )
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attachToSession(
        audioSessionId: Int,
        initialEnabled: Boolean,
        initialPreset: EqualizerPreset,
        savedCustomLevels: List<Short>,
    ) {
        if (audioSessionId <= 0) return
        if (attachedSessionId == audioSessionId && equalizer != null) return

        release()

        try {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            attachedSessionId = audioSessionId

            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0]
            val maxMb = range[1]

            if (initialPreset == EqualizerPreset.CUSTOM && savedCustomLevels.size == numBands) {
                savedCustomLevels.forEachIndexed { idx, level ->
                    eq.setBandLevel(idx.toShort(), level.coerceIn(minMb, maxMb))
                }
            } else {
                applyPresetToHardware(eq, initialPreset, minMb, maxMb)
            }
            eq.enabled = initialEnabled

            _state.value = EqualizerState(
                isSupported = true,
                isEnabled = eq.enabled,
                audioSessionId = audioSessionId,
                bands = readBands(eq, minMb, maxMb),
                activePreset = initialPreset,
                statusMessage = null,
            )
        } catch (e: Exception) {
            release()
            _state.value = EqualizerState(
                isSupported = false,
                isEnabled = false,
                audioSessionId = audioSessionId,
                statusMessage = "El ecualizador hardware no está disponible en este dispositivo (${e.localizedMessage ?: "sin soporte"}).",
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            _state.value = _state.value.copy(isEnabled = eq.enabled)
        }
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short): List<Short> {
        val eq = equalizer ?: return emptyList()
        val range = eq.bandLevelRange
        val clamped = levelMb.coerceIn(range[0], range[1])
        runCatching {
            eq.setBandLevel(bandIndex, clamped)
        }
        val updatedBands = readBands(eq, range[0], range[1])
        _state.value = _state.value.copy(
            bands = updatedBands,
            activePreset = EqualizerPreset.CUSTOM,
        )
        return updatedBands.map { it.currentLevelMb }
    }

    fun applyPreset(preset: EqualizerPreset) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        applyPresetToHardware(eq, preset, range[0], range[1])
        _state.value = _state.value.copy(
            bands = readBands(eq, range[0], range[1]),
            activePreset = preset,
        )
    }

    fun resetFlat() {
        applyPreset(EqualizerPreset.FLAT)
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSessionId = 0
    }

    private fun readBands(eq: Equalizer, minMb: Short, maxMb: Short): List<EqualizerBand> {
        val count = eq.numberOfBands.toInt()
        return (0 until count).map { i ->
            val idx = i.toShort()
            EqualizerBand(
                index = idx,
                centerFreqMilliHz = eq.getCenterFreq(idx),
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                currentLevelMb = eq.getBandLevel(idx),
            )
        }
    }

    /**
     * Maps audiophile preset curves dynamically onto the device's real center frequencies.
     */
    private fun applyPresetToHardware(
        eq: Equalizer,
        preset: EqualizerPreset,
        minMb: Short,
        maxMb: Short,
    ) {
        val count = eq.numberOfBands.toInt()
        for (i in 0 until count) {
            val band = i.toShort()
            val hz = eq.getCenterFreq(band) / 1000
            val dbGain = presetGainForFrequencyDb(preset, hz)
            val mb = (dbGain * 100f).toInt().toShort().coerceIn(minMb, maxMb)
            runCatching { eq.setBandLevel(band, mb) }
        }
    }

    private fun presetGainForFrequencyDb(preset: EqualizerPreset, hz: Int): Float = when (preset) {
        EqualizerPreset.FLAT, EqualizerPreset.CUSTOM -> 0f
        EqualizerPreset.ROCK -> when {
            hz <= 100 -> 4.0f
            hz <= 300 -> 2.0f
            hz <= 1000 -> -1.5f
            hz <= 4000 -> 2.5f
            else -> 4.0f
        }
        EqualizerPreset.POP -> when {
            hz <= 100 -> -1.0f
            hz <= 300 -> 2.0f
            hz <= 1500 -> 3.5f
            hz <= 4500 -> 2.0f
            else -> -0.5f
        }
        EqualizerPreset.JAZZ -> when {
            hz <= 100 -> 2.5f
            hz <= 300 -> 1.5f
            hz <= 1500 -> -1.0f
            hz <= 5000 -> 2.0f
            else -> 3.0f
        }
        EqualizerPreset.ELECTRONIC -> when {
            hz <= 100 -> 5.0f
            hz <= 300 -> 3.0f
            hz <= 1500 -> 0.0f
            hz <= 5000 -> 2.5f
            else -> 4.5f
        }
        EqualizerPreset.CLASSICAL -> when {
            hz <= 100 -> 3.0f
            hz <= 300 -> 1.5f
            hz <= 1500 -> -0.5f
            hz <= 5000 -> 2.0f
            else -> 3.5f
        }
        EqualizerPreset.BASS -> when {
            hz <= 100 -> 6.0f
            hz <= 250 -> 4.0f
            hz <= 1000 -> 0.0f
            else -> -1.0f
        }
        EqualizerPreset.VOCAL -> when {
            hz <= 120 -> -2.5f
            hz <= 400 -> 0.5f
            hz <= 2500 -> 4.0f
            hz <= 5000 -> 2.0f
            else -> -1.0f
        }
    }
}
