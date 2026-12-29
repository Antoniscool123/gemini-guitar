package com.aiguitarcoach.ui.tuner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.TuningPreset
import com.aiguitarcoach.di.AppContainer
import com.aiguitarcoach.domain.PitchMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class TunerTab { TUNER, METRONOME }

data class TunerUiState(
    val activeTab: TunerTab = TunerTab.TUNER,
    val tuning: TuningPreset = TuningPreset.STANDARD,
    val selectedStringIndex: Int? = null, // null = auto
    val detectedNote: String = "—",
    val detectedFreqHz: Float = 0f,
    val centsOffset: Float = 0f,
    val hasSignal: Boolean = false,
    val inTune: Boolean = false,
    val micLevel: Float = 0f,
    // Metronome
    val bpm: Int = 96,
    val beatsPerBar: Int = 4,
    val subdivision: Int = 1,
    val soundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val isMetronomeRunning: Boolean = false,
    val activeBeatDot: Int = -1
)

class TunerViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(TunerUiState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    private var collectJob: Job? = null
    private val tapTimestamps = mutableListOf<Long>()
    private var lastRefPitch = 440f

    fun selectTab(tab: TunerTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectTuning(preset: TuningPreset) {
        _uiState.update { it.copy(tuning = preset, selectedStringIndex = null) }
    }

    fun selectString(index: Int?) {
        _uiState.update { it.copy(selectedStringIndex = index) }
    }

    fun startTunerAudio(settings: AppSettings) {
        lastRefPitch = settings.referencePitchHz
        container.audioCaptureEngine.noiseGateDb = settings.noiseGateDb
        container.audioCaptureEngine.inputSensitivity = settings.inputSensitivity
        container.audioCaptureEngine.start()

        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            container.audioCaptureEngine.frames.collect { frame ->
                if (!frame.isAboveGate || frame.frequencyHz <= 0f) {
                    _uiState.update {
                        it.copy(
                            hasSignal = false,
                            micLevel = frame.levelNormalized,
                            inTune = false
                        )
                    }
                    return@collect
                }
                val tuning = _uiState.value.tuning
                val manualIdx = _uiState.value.selectedStringIndex
                val targetIdx = manualIdx ?: PitchMath.closestStringIndex(frame.frequencyHz, tuning, lastRefPitch)
                val targetMidi = tuning.stringMidi[targetIdx]
                val cents = PitchMath.centsBetween(frame.frequencyHz, targetMidi, lastRefPitch)
                val noteName = tuning.stringLabels[targetIdx]

                _uiState.update {
                    it.copy(
                        detectedNote = noteName,
                        detectedFreqHz = frame.frequencyHz,
                        centsOffset = cents.coerceIn(-50f, 50f),
                        hasSignal = true,
                        inTune = abs(cents) <= 5f,
                        micLevel = frame.levelNormalized
                    )
                }
            }
        }
    }

    fun stopAllAudio() {
        collectJob?.cancel()
        collectJob = null
        container.audioCaptureEngine.stop()
        container.metronomeEngine.stop()
        _uiState.update { it.copy(hasSignal = false, isMetronomeRunning = false, activeBeatDot = -1) }
    }

    fun adjustBpm(delta: Int) {
        setBpm(_uiState.value.bpm + delta)
    }

    fun setBpm(bpm: Int) {
        val clamped = bpm.coerceIn(40, 240)
        container.metronomeEngine.bpm = clamped
        _uiState.update { it.copy(bpm = clamped) }
    }

    fun setBeatsPerBar(beats: Int) {
        container.metronomeEngine.beatsPerBar = beats
        _uiState.update { it.copy(beatsPerBar = beats, activeBeatDot = -1) }
    }

    fun setSubdivision(sub: Int) {
        container.metronomeEngine.subdivisionsPerBeat = sub
        _uiState.update { it.copy(subdivision = sub) }
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        container.metronomeEngine.soundEnabled = next
        _uiState.update { it.copy(soundEnabled = next) }
    }

    fun toggleHaptics() {
        _uiState.update { it.copy(hapticEnabled = !it.hapticEnabled) }
    }

    fun onTapTempo() {
        val now = System.currentTimeMillis()
        tapTimestamps.removeAll { now - it > 2600L }
        tapTimestamps += now
        if (tapTimestamps.size >= 2) {
            val diffs = tapTimestamps.zipWithNext { a, b -> b - a }
            val avgMs = diffs.average()
            if (avgMs > 180.0) {
                setBpm((60_000.0 / avgMs).toInt())
            }
        }
    }

    fun toggleMetronome(onHapticTick: () -> Unit) {
        if (_uiState.value.isMetronomeRunning) {
            container.metronomeEngine.stop()
            _uiState.update { it.copy(isMetronomeRunning = false, activeBeatDot = -1) }
        } else {
            val s = _uiState.value
            container.metronomeEngine.bpm = s.bpm
            container.metronomeEngine.beatsPerBar = s.beatsPerBar
            container.metronomeEngine.subdivisionsPerBeat = s.subdivision
            container.metronomeEngine.soundEnabled = s.soundEnabled
            container.metronomeEngine.onTick = { beatIdx, subIdx, _ ->
                if (subIdx == 0) {
                    _uiState.update { it.copy(activeBeatDot = beatIdx) }
                    if (_uiState.value.hapticEnabled) {
                        onHapticTick()
                    }
                }
            }
            container.metronomeEngine.start()
            _uiState.update { it.copy(isMetronomeRunning = true) }
        }
    }

    override fun onCleared() {
        stopAllAudio()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    TunerViewModel(container) as T
            }
    }
}
