package com.aiguitarcoach.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.Exercise
import com.aiguitarcoach.data.NoteEvent
import com.aiguitarcoach.data.NoteJudgement
import com.aiguitarcoach.data.PracticeSessionRecord
import com.aiguitarcoach.data.TuningPreset
import com.aiguitarcoach.di.AppContainer
import com.aiguitarcoach.domain.PitchMath
import com.aiguitarcoach.domain.PracticeSessionEngine
import com.aiguitarcoach.domain.SpeedRampController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

data class PracticeUiState(
    val allExercises: List<Exercise> = emptyList(),
    val records: Map<String, Pair<Int, Int>> = emptyMap(),
    val selectedCategory: String = "Alle",
    val activeExercise: Exercise? = null,
    val isActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val currentBeat: Double = 0.0,
    val currentBpm: Int = 72,
    val targetBpm: Int = 110,
    val loopEnabled: Boolean = false,
    val loopStartBeat: Double? = null,
    val loopEndBeat: Double? = null,
    val judgements: List<NoteJudgement> = emptyList(),
    val activeNote: NoteEvent? = null,
    val nextNote: NoteEvent? = null,
    val accuracyPct: Int = 0,
    val micLevel: Float = 0f,
    val statusHint: String = "Tryk Play for at starte",
    val countdownBeat: Int = 0,
    val autoBpmBanner: String? = null,
    val completedRecord: PracticeSessionRecord? = null
)

class PracticeViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeUiState())
    val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()

    private var sessionEngine: PracticeSessionEngine? = null
    private var rampController = SpeedRampController()
    private var playbackJob: Job? = null
    private var micCollectorJob: Job? = null
    private var lastFrameNoteIndex = -1
    private var currentSettings = AppSettings()

    init {
        refreshLibrary()
        viewModelScope.launch {
            container.pendingExerciseIdForPractice.collect { pendingId ->
                if (pendingId != null) {
                    val consumed = container.consumePendingPractice()
                    if (consumed != null) {
                        val ex = container.exerciseRepository.getExerciseById(consumed.first)
                        if (ex != null) {
                            openExercise(ex, currentSettings, startLoopWeakest = consumed.second)
                        }
                    }
                }
            }
        }
    }

    fun updateSettingsSnapshot(settings: AppSettings) {
        currentSettings = settings
        container.audioCaptureEngine.noiseGateDb = settings.noiseGateDb
        container.audioCaptureEngine.inputSensitivity = settings.inputSensitivity
        rampController = SpeedRampController(
            stepBpm = settings.autoBpmStep,
            accuracyThresholdPct = settings.autoBpmThresholdPct,
            requiredCleanRuns = settings.autoBpmRequiredRuns
        )
    }

    fun refreshLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = container.exerciseRepository.getAllExercises()
            val recs = container.database.getAllRecords()
            _uiState.update { it.copy(allExercises = list, records = recs) }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun openExercise(
        exercise: Exercise,
        settings: AppSettings,
        startLoopWeakest: Boolean = false
    ) {
        stopPlaybackOnly()
        updateSettingsSnapshot(settings)
        val startBpm = rampController.computeStartBpm(exercise.targetBpm, settings.autoBpmStartPct)
            .coerceAtLeast(exercise.startBpm.coerceAtMost(exercise.targetBpm))
        val tuning = TuningPreset.fromId(exercise.tuning)
        sessionEngine = PracticeSessionEngine(exercise, tuning, startBpm)
        rampController.reset()

        val loopStart = if (startLoopWeakest) 0.0 else null
        val loopEnd = if (startLoopWeakest) exercise.beatsPerMeasure.toDouble() else null

        _uiState.update {
            it.copy(
                activeExercise = exercise,
                isActiveSession = true,
                isPlaying = false,
                currentBeat = loopStart ?: 0.0,
                currentBpm = startBpm,
                targetBpm = exercise.targetBpm,
                loopEnabled = startLoopWeakest,
                loopStartBeat = loopStart,
                loopEndBeat = loopEnd,
                judgements = List(exercise.notes.size) { NoteJudgement.UPCOMING },
                activeNote = exercise.notes.firstOrNull(),
                nextNote = exercise.notes.getOrNull(1),
                accuracyPct = 0,
                statusHint = "Tryk Play · ${exercise.tuning}",
                autoBpmBanner = null,
                completedRecord = null
            )
        }
    }

    fun exitExercise(saveIfPlayed: Boolean = true) {
        val state = _uiState.value
        val ex = state.activeExercise
        if (saveIfPlayed && ex != null && state.accuracyPct > 0) {
            finishSessionAndShowSummary()
        } else {
            stopPlaybackOnly()
            releaseAudio()
            _uiState.update { it.copy(isActiveSession = false, isPlaying = false, completedRecord = null) }
            refreshLibrary()
        }
    }

    fun dismissSummary() {
        _uiState.update { it.copy(completedRecord = null, isActiveSession = false, isPlaying = false) }
        refreshLibrary()
    }

    fun restartExercise() {
        val ex = _uiState.value.activeExercise ?: return
        openExercise(ex, currentSettings, startLoopWeakest = false)
    }

    fun adjustBpm(delta: Int) {
        val next = (_uiState.value.currentBpm + delta).coerceIn(40, 240)
        container.metronomeEngine.bpm = next
        _uiState.update { it.copy(currentBpm = next) }
    }

    fun toggleLoopMeasure() {
        val ex = _uiState.value.activeExercise ?: return
        val enabled = !_uiState.value.loopEnabled
        if (enabled) {
            val measure = (_uiState.value.currentBeat / ex.beatsPerMeasure).toInt()
            val start = (measure * ex.beatsPerMeasure).toDouble()
            val end = start + ex.beatsPerMeasure.toDouble()
            _uiState.update {
                it.copy(
                    loopEnabled = true,
                    loopStartBeat = start,
                    loopEndBeat = end,
                    statusHint = "Loop aktiv: takt ${measure + 1}"
                )
            }
        } else {
            _uiState.update {
                it.copy(loopEnabled = false, loopStartBeat = null, loopEndBeat = null, statusHint = "Loop slået fra")
            }
        }
    }

    fun togglePlayPause(hasMicPermission: Boolean) {
        if (_uiState.value.isPlaying) {
            stopPlaybackOnly()
            releaseAudio()
            _uiState.update { it.copy(isPlaying = false, statusHint = "Sat på pause") }
        } else {
            startPlayback(hasMicPermission)
        }
    }

    fun finishSessionAndShowSummary() {
        stopPlaybackOnly()
        releaseAudio()
        val engine = sessionEngine ?: return
        val record = engine.buildSessionRecord(_uiState.value.currentBpm)
        viewModelScope.launch(Dispatchers.IO) {
            val saved = container.database.insertSession(record)
            _uiState.update { it.copy(isPlaying = false, completedRecord = saved) }
            refreshLibrary()
        }
    }

    fun releaseAudio() {
        stopPlaybackOnly()
        micCollectorJob?.cancel()
        micCollectorJob = null
        container.audioCaptureEngine.stop()
        container.metronomeEngine.stop()
    }

    private fun startPlayback(hasMicPermission: Boolean) {
        val ex = _uiState.value.activeExercise ?: return
        val engine = sessionEngine ?: return
        val tuning = TuningPreset.fromId(ex.tuning)

        if (hasMicPermission) {
            container.audioCaptureEngine.noiseGateDb = currentSettings.noiseGateDb
            container.audioCaptureEngine.inputSensitivity = currentSettings.inputSensitivity
            container.audioCaptureEngine.start()
            startMicEvaluation(ex, tuning, engine)
        }

        container.metronomeEngine.bpm = _uiState.value.currentBpm
        container.metronomeEngine.beatsPerBar = ex.beatsPerMeasure
        container.metronomeEngine.subdivisionsPerBeat = 1
        container.metronomeEngine.soundEnabled = true
        container.metronomeEngine.start()

        engine.startClock()
        _uiState.update { it.copy(isPlaying = true, countdownBeat = 0, statusHint = "Lytter…") }

        playbackJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            var beat = _uiState.value.currentBeat
            val totalBeats = ex.totalBeats

            while (isActive) {
                delay(16L)
                val now = System.nanoTime()
                val dtSec = ((now - lastNs) / 1_000_000_000.0).coerceIn(0.0, 0.1)
                lastNs = now

                val bpm = _uiState.value.currentBpm
                beat += dtSec * (bpm / 60.0)

                val loopStart = _uiState.value.loopStartBeat
                val loopEnd = _uiState.value.loopEndBeat

                if (_uiState.value.loopEnabled && loopStart != null && loopEnd != null && beat >= loopEnd) {
                    val runAcc = engine.currentRunAccuracyPct()
                    handleRunFinished(ex, engine, runAcc)
                    beat = loopStart
                    engine.resetForNewRun(_uiState.value.currentBpm)
                    lastFrameNoteIndex = -1
                } else if (beat >= totalBeats) {
                    val runAcc = engine.currentRunAccuracyPct()
                    handleRunFinished(ex, engine, runAcc)
                    beat = 0.0
                    engine.resetForNewRun(_uiState.value.currentBpm)
                    lastFrameNoteIndex = -1
                }

                engine.markMissedUpTo(beat)

                val activeIdx = ex.notes.indexOfFirst { beat in (it.beat - 0.35)..(it.beat + it.duration) }
                    .let { if (it >= 0) it else ex.notes.indexOfFirst { n -> n.beat >= beat }.coerceAtLeast(0) }
                val activeNote = ex.notes.getOrNull(activeIdx)
                val nextNote = ex.notes.getOrNull(activeIdx + 1)

                _uiState.update {
                    it.copy(
                        currentBeat = beat,
                        judgements = engine.allJudgements(),
                        activeNote = activeNote,
                        nextNote = nextNote,
                        accuracyPct = engine.currentAccuracyPct()
                    )
                }
            }
        }
    }

    private fun startMicEvaluation(
        ex: Exercise,
        tuning: TuningPreset,
        engine: PracticeSessionEngine
    ) {
        micCollectorJob?.cancel()
        micCollectorJob = viewModelScope.launch {
            container.audioCaptureEngine.frames.collect { frame ->
                _uiState.update { it.copy(micLevel = frame.levelNormalized) }
                if (!frame.isAboveGate || frame.frequencyHz <= 0f) return@collect

                val beat = _uiState.value.currentBeat
                val candidateIdx = ex.notes.indexOfFirst {
                    abs(it.beat - beat) <= 0.42
                }
                if (candidateIdx == -1 || candidateIdx == lastFrameNoteIndex) return@collect

                val pitchInfo = PitchMath.frequencyToPitchInfo(frame.frequencyHz, currentSettings.referencePitchHz)
                    ?: return@collect
                val beatDiffMs = (((beat - ex.notes[candidateIdx].beat) * 60_000.0) / _uiState.value.currentBpm).toInt()
                val res = engine.evaluateNote(
                    index = candidateIdx,
                    detectedMidi = pitchInfo.midiNote,
                    detectedCents = pitchInfo.centsOffset,
                    detectedChord = if (frame.chordConfidence >= 0.48f) frame.chordName else null,
                    timingOffsetMs = beatDiffMs,
                    latencyCalibrationMs = currentSettings.latencyCalibrationMs
                )
                lastFrameNoteIndex = candidateIdx
                val hint = when (res) {
                    NoteJudgement.HIT -> "Ramt rent · ${pitchInfo.noteNameWithOctave}"
                    NoteJudgement.WARN -> "Næsten · ${pitchInfo.noteNameWithOctave} (${PitchMath.formatSignedCents(pitchInfo.centsOffset)} c)"
                    else -> "Prøv igen · hørte ${pitchInfo.noteNameWithOctave}"
                }
                _uiState.update {
                    it.copy(
                        judgements = engine.allJudgements(),
                        accuracyPct = engine.currentAccuracyPct(),
                        statusHint = hint
                    )
                }
            }
        }
    }

    private fun handleRunFinished(ex: Exercise, engine: PracticeSessionEngine, runAccuracyPct: Int) {
        val current = _uiState.value.currentBpm
        val decision = rampController.onRunCompleted(current, ex.targetBpm, runAccuracyPct)
        val banner = when {
            decision.increased -> "Auto-BPM op! ${current} → ${decision.nextBpm} BPM"
            decision.suggestSlowDown -> "Tip: Prøv −5 BPM for renere timing"
            decision.consecutiveGoodRuns == 1 -> "1/2 rene runder · én mere for +${currentSettings.autoBpmStep} BPM"
            else -> null
        }
        if (decision.increased) {
            container.metronomeEngine.bpm = decision.nextBpm
        }
        _uiState.update {
            it.copy(
                currentBpm = decision.nextBpm,
                autoBpmBanner = banner
            )
        }
    }

    private fun stopPlaybackOnly() {
        playbackJob?.cancel()
        playbackJob = null
        container.metronomeEngine.stop()
    }

    override fun onCleared() {
        releaseAudio()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PracticeViewModel(container) as T
            }
    }
}
