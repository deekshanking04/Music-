package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import com.example.data.local.PreferencesManager
import com.example.domain.model.EqPreset
import com.example.domain.model.EqState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.hypot

@Singleton
class AudioEffectsManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var visualizer: Visualizer? = null

    private val _eqState = MutableStateFlow(EqState())
    val eqState: StateFlow<EqState> = _eqState.asStateFlow()

    private val _fftBands = MutableStateFlow(List(32) { 0f })
    val fftBands: StateFlow<List<Float>> = _fftBands.asStateFlow()

    init {
        scope.launch {
            val prefs = preferencesManager.preferencesFlow.first()
            _eqState.value = _eqState.value.copy(
                isEnabled = prefs.eqEnabled,
                activePreset = prefs.eqPreset,
                bandLevelsMb = prefs.eqBandLevelsMb,
                bassBoostStrength = prefs.bassBoostStrength,
                virtualizerStrength = prefs.virtualizerStrength
            )
        }
    }

    fun attachToAudioSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = sessionId

        var hardwareOk = true
        try {
            equalizer = Equalizer(0, sessionId).apply {
                val range = bandLevelRange
                val numBands = numberOfBands.toInt().coerceAtLeast(1)
                val freqs = (0 until numBands).map { idx ->
                    getCenterFreq(idx.toShort()) / 1000 // milliHz -> Hz
                }
                val current = _eqState.value
                val normalizedBands = List(numBands) { idx ->
                    current.bandLevelsMb.getOrElse(idx) { 0 }
                        .coerceIn(range[0].toInt(), range[1].toInt())
                }
                enabled = current.isEnabled
                normalizedBands.forEachIndexed { idx, level ->
                    runCatching { setBandLevel(idx.toShort(), level.toShort()) }
                }
                _eqState.value = current.copy(
                    bandCount = numBands,
                    bandFrequenciesHz = freqs,
                    bandLevelsMb = normalizedBands,
                    minLevelMb = range[0].toInt(),
                    maxLevelMb = range[1].toInt(),
                    isHardwareSupported = true
                )
            }
        } catch (_: Throwable) {
            hardwareOk = false
            equalizer = null
        }

        try {
            bassBoost = BassBoost(0, sessionId).apply {
                enabled = _eqState.value.isEnabled
                if (strengthSupported) {
                    setStrength(_eqState.value.bassBoostStrength.toShort())
                }
            }
        } catch (_: Throwable) {
            bassBoost = null
        }

        try {
            virtualizer = Virtualizer(0, sessionId).apply {
                enabled = _eqState.value.isEnabled
                if (strengthSupported) {
                    setStrength(_eqState.value.virtualizerStrength.toShort())
                }
            }
        } catch (_: Throwable) {
            virtualizer = null
        }

        if (!hardwareOk) {
            _eqState.value = _eqState.value.copy(isHardwareSupported = false)
        }
        setupVisualizerIfPermitted()
    }

    fun setupVisualizerIfPermitted() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted || currentSessionId <= 0) return

        runCatching { visualizer?.release() }
        visualizer = null
        runCatching {
            visualizer = Visualizer(currentSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(256)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?, waveform: ByteArray?, samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            v: Visualizer?, fft: ByteArray?, samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 64) return
                            val bins = 32
                            val magnitudes = FloatArray(bins)
                            for (i in 0 until bins) {
                                val realIdx = (i * 2 + 2).coerceAtMost(fft.size - 2)
                                val r = fft[realIdx].toDouble()
                                val im = fft[realIdx + 1].toDouble()
                                val mag = hypot(r, im).toFloat() / 64f
                                magnitudes[i] = mag.coerceIn(0f, 1f)
                            }
                            _fftBands.value = magnitudes.toList()
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
        }
    }

    fun setVisualizerActive(active: Boolean) {
        runCatching { visualizer?.enabled = active }
    }

    fun setEnabled(enabled: Boolean) {
        _eqState.value = _eqState.value.copy(isEnabled = enabled)
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        scope.launch { preferencesManager.setEqEnabled(enabled) }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val state = _eqState.value
        val clamped = levelMb.coerceIn(state.minLevelMb, state.maxLevelMb)
        val updatedBands = state.bandLevelsMb.toMutableList().apply {
            while (size <= bandIndex) add(0)
            this[bandIndex] = clamped
        }
        _eqState.value = state.copy(
            bandLevelsMb = updatedBands,
            activePreset = EqPreset.CUSTOM.label
        )
        runCatching { equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort()) }
        scope.launch { preferencesManager.setEqPresetAndBands(EqPreset.CUSTOM.label, updatedBands) }
    }

    fun applyPreset(presetName: String, bandLevelsMb: List<Int>) {
        val state = _eqState.value
        val adjusted = List(state.bandCount) { idx ->
            bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(state.minLevelMb, state.maxLevelMb)
        }
        _eqState.value = state.copy(
            activePreset = presetName,
            bandLevelsMb = adjusted
        )
        adjusted.forEachIndexed { idx, level ->
            runCatching { equalizer?.setBandLevel(idx.toShort(), level.toShort()) }
        }
        scope.launch { preferencesManager.setEqPresetAndBands(presetName, adjusted) }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _eqState.value = _eqState.value.copy(bassBoostStrength = clamped)
        runCatching {
            if (bassBoost?.strengthSupported == true) {
                bassBoost?.setStrength(clamped.toShort())
            }
        }
        scope.launch { preferencesManager.setBassBoost(clamped) }
    }

    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _eqState.value = _eqState.value.copy(virtualizerStrength = clamped)
        runCatching {
            if (virtualizer?.strengthSupported == true) {
                virtualizer?.setStrength(clamped.toShort())
            }
        }
        scope.launch { preferencesManager.setVirtualizer(clamped) }
    }

    fun releaseEffects() {
        runCatching { visualizer?.release() }
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        visualizer = null
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }
}
