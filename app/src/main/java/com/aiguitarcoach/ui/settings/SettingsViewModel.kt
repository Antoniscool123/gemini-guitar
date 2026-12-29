package com.aiguitarcoach.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiguitarcoach.ai.DownloadState
import com.aiguitarcoach.ai.ModelDownloadService
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.data.CoachLanguage
import com.aiguitarcoach.data.DeviceHardwareInfo
import com.aiguitarcoach.data.LlmRuntimeStats
import com.aiguitarcoach.data.ModelRuntimeState
import com.aiguitarcoach.di.AppContainer
import com.aiguitarcoach.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val hardwareInfo: DeviceHardwareInfo = DeviceHardwareInfo(0L, 0L, 0L),
    val modelState: ModelRuntimeState = ModelRuntimeState.BASIS_MODE,
    val runtimeStats: LlmRuntimeStats = LlmRuntimeStats(),
    val modelError: String? = null,
    val importProgressPct: Int? = null,
    val downloadState: DownloadState = DownloadState(),
    val statusMessage: String? = null
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(hardwareInfo = container.modelManager.getHardwareInfo())
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
        viewModelScope.launch {
            container.llmEngine.runtimeState.collect { st ->
                _uiState.update { it.copy(modelState = st) }
            }
        }
        viewModelScope.launch {
            container.llmEngine.lastError.collect { err ->
                _uiState.update { it.copy(modelError = err) }
            }
        }
        viewModelScope.launch {
            container.llmEngine.stats.collect { stats ->
                _uiState.update { it.copy(runtimeStats = stats) }
            }
        }
        viewModelScope.launch {
            ModelDownloadService.downloadState.collect { ds ->
                _uiState.update { it.copy(downloadState = ds) }
                if (ds.completedPath != null) {
                    val file = File(ds.completedPath)
                    if (file.exists()) {
                        container.settingsRepository.setActiveModel(
                            path = file.absolutePath,
                            name = ds.fileName,
                            sizeBytes = file.length()
                        )
                        _uiState.update { it.copy(statusMessage = "Download færdig: ${ds.fileName}") }
                        ModelDownloadService.clearCompletedOrError()
                    }
                }
            }
        }
    }

    fun importModelUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(importProgressPct = 0, statusMessage = null, modelError = null) }
            val result = container.modelManager.importModelFromUri(uri) { copied, total ->
                val pct = if (total > 0L) ((copied * 100L) / total).toInt().coerceIn(0, 100) else 0
                _uiState.update { it.copy(importProgressPct = pct) }
            }
            _uiState.update { it.copy(importProgressPct = null) }
            result.onSuccess { imported ->
                container.settingsRepository.setActiveModel(
                    path = imported.file.absolutePath,
                    name = imported.displayName,
                    sizeBytes = imported.sizeBytes
                )
                _uiState.update { it.copy(statusMessage = "Importerede ${imported.displayName}") }
            }.onFailure { err ->
                _uiState.update { it.copy(modelError = err.message ?: "Import fejlede.") }
            }
        }
    }

    fun startModelDownload(context: Context, url: String) {
        val intent = Intent(context, ModelDownloadService::class.java)
            .setAction(ModelDownloadService.ACTION_START)
            .putExtra(ModelDownloadService.EXTRA_URL, url.trim())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun pauseDownload(context: Context) {
        context.startService(Intent(context, ModelDownloadService::class.java).setAction(ModelDownloadService.ACTION_PAUSE))
    }

    fun cancelDownload(context: Context) {
        context.startService(Intent(context, ModelDownloadService::class.java).setAction(ModelDownloadService.ACTION_CANCEL))
    }

    fun loadActiveModel() {
        val s = _uiState.value.settings
        val path = s.modelPath ?: return
        viewModelScope.launch {
            container.llmEngine.loadModel(path, s)
                .onSuccess { _uiState.update { it.copy(statusMessage = "Model klar offline") } }
        }
    }

    fun unloadModel() {
        viewModelScope.launch {
            container.llmEngine.unloadModel()
            _uiState.update { it.copy(statusMessage = "Model aflastet") }
        }
    }

    fun deleteActiveModel() {
        val path = _uiState.value.settings.modelPath
        viewModelScope.launch {
            container.llmEngine.unloadModel()
            container.modelManager.deleteModelFile(path)
            container.settingsRepository.setActiveModel(null, null, 0L)
            _uiState.update { it.copy(statusMessage = "Modelfil slettet") }
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        container.settingsRepository.setThemeMode(mode)
    }

    fun setLanguage(lang: CoachLanguage) = viewModelScope.launch {
        container.settingsRepository.setCoachLanguage(lang)
    }

    fun setShowDebug(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setShowDebugStats(enabled)
    }

    fun setNoiseGate(db: Float) = viewModelScope.launch {
        container.settingsRepository.setNoiseGateDb(db)
    }

    fun setSensitivity(value: Float) = viewModelScope.launch {
        container.settingsRepository.setInputSensitivity(value)
    }

    fun setLatencyMs(ms: Int) = viewModelScope.launch {
        container.settingsRepository.setLatencyCalibrationMs(ms)
    }

    fun setHaptics(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setHapticsEnabled(enabled)
    }

    fun setRefPitch(hz: Float) = viewModelScope.launch {
        container.settingsRepository.setReferencePitchHz(hz)
    }

    fun setCpuThreads(threads: Int) = viewModelScope.launch {
        container.settingsRepository.setCpuThreads(threads)
    }

    fun setContextLength(ctx: Int) = viewModelScope.launch {
        container.settingsRepository.setContextLength(ctx)
    }

    fun setTemperature(temp: Float) = viewModelScope.launch {
        container.settingsRepository.setTemperature(temp)
    }

    fun setMaxTokens(tokens: Int) = viewModelScope.launch {
        container.settingsRepository.setMaxOutputTokens(tokens)
    }

    fun exportHistoryJson(): String = container.database.exportHistoryJson()

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            container.database.clearPracticeHistory()
            container.database.clearChatHistory()
            _uiState.update { it.copy(statusMessage = "Historik og chat ryddet") }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(container) as T
            }
    }
}
