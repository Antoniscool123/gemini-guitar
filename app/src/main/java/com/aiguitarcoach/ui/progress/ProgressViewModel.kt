package com.aiguitarcoach.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiguitarcoach.data.BpmHistoryPoint
import com.aiguitarcoach.data.DashboardStats
import com.aiguitarcoach.data.Exercise
import com.aiguitarcoach.data.PracticeSessionRecord
import com.aiguitarcoach.data.WeakSpotSummary
import com.aiguitarcoach.di.AppContainer
import com.aiguitarcoach.domain.TabParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProgressUiState(
    val stats: DashboardStats = DashboardStats(0, 0, 0),
    val exercises: List<Exercise> = emptyList(),
    val selectedExerciseId: String? = null,
    val bpmHistory: List<BpmHistoryPoint> = emptyList(),
    val weakSpots: List<WeakSpotSummary> = emptyList(),
    val recentSessions: List<PracticeSessionRecord> = emptyList(),
    val importError: String? = null,
    val importSuccess: String? = null
)

class ProgressViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val exercises = container.exerciseRepository.getAllExercises()
            val stats = container.database.getDashboardStats()
            val weak = container.database.getWeakSpots(5)
            val recent = container.database.getRecentSessions(10)
            val chosenId = _uiState.value.selectedExerciseId
                ?: recent.firstOrNull()?.exerciseId
                ?: exercises.firstOrNull()?.id
            val history = chosenId?.let { container.database.getBpmHistory(it) } ?: emptyList()

            _uiState.update {
                it.copy(
                    stats = stats,
                    exercises = exercises,
                    selectedExerciseId = chosenId,
                    bpmHistory = history,
                    weakSpots = weak,
                    recentSessions = recent
                )
            }
        }
    }

    fun selectExercise(exerciseId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val history = container.database.getBpmHistory(exerciseId)
            _uiState.update { it.copy(selectedExerciseId = exerciseId, bpmHistory = history) }
        }
    }

    fun importTab(title: String, raw: String, onSuccess: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = TabParser.parseAsciiOrJson(raw, title)
            res.onSuccess { ex ->
                container.exerciseRepository.saveCustomExercise(ex)
                _uiState.update {
                    it.copy(importError = null, importSuccess = "Importerede '${ex.title}'")
                }
                refresh()
                launch(Dispatchers.Main) { onSuccess() }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(importError = err.message ?: "Kunne ikke tolke tabben.", importSuccess = null)
                }
            }
        }
    }

    fun clearImportStatus() {
        _uiState.update { it.copy(importError = null, importSuccess = null) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProgressViewModel(container) as T
            }
    }
}
