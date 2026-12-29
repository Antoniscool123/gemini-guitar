package com.aiguitarcoach.di

import android.content.Context
import com.aiguitarcoach.ai.LocalLlmEngine
import com.aiguitarcoach.ai.ModelManager
import com.aiguitarcoach.audio.AudioCaptureEngine
import com.aiguitarcoach.audio.MetronomeEngine
import com.aiguitarcoach.data.ExerciseRepository
import com.aiguitarcoach.data.LocalDatabase
import com.aiguitarcoach.data.PracticeSessionRecord
import com.aiguitarcoach.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database = LocalDatabase(appContext)
    val exerciseRepository = ExerciseRepository(appContext, database)
    val settingsRepository = SettingsRepository(appContext)
    val modelManager = ModelManager(appContext)
    val llmEngine = LocalLlmEngine(modelManager)
    val audioCaptureEngine = AudioCaptureEngine()
    val metronomeEngine = MetronomeEngine()

    private val _pendingSessionForCoach = MutableStateFlow<PracticeSessionRecord?>(null)
    val pendingSessionForCoach: StateFlow<PracticeSessionRecord?> = _pendingSessionForCoach.asStateFlow()

    private val _pendingExerciseIdForPractice = MutableStateFlow<String?>(null)
    val pendingExerciseIdForPractice: StateFlow<String?> = _pendingExerciseIdForPractice.asStateFlow()

    private val _pendingLoopWeakestFlag = MutableStateFlow(false)
    val pendingLoopWeakestFlag: StateFlow<Boolean> = _pendingLoopWeakestFlag.asStateFlow()

    fun sendSessionToCoach(record: PracticeSessionRecord) {
        _pendingSessionForCoach.value = record
    }

    fun consumePendingSession(): PracticeSessionRecord? {
        val current = _pendingSessionForCoach.value
        _pendingSessionForCoach.value = null
        return current
    }

    fun openPracticeWithExercise(exerciseId: String, loopWeakest: Boolean = false) {
        _pendingExerciseIdForPractice.value = exerciseId
        _pendingLoopWeakestFlag.value = loopWeakest
    }

    fun consumePendingPractice(): Pair<String, Boolean>? {
        val id = _pendingExerciseIdForPractice.value ?: return null
        val loop = _pendingLoopWeakestFlag.value
        _pendingExerciseIdForPractice.value = null
        _pendingLoopWeakestFlag.value = false
        return id to loop
    }
}
