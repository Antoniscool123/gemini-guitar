package com.aiguitarcoach.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aiguitarcoach.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "coach_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COACH_LANGUAGE = stringPreferencesKey("coach_language")
        val SHOW_DEBUG = booleanPreferencesKey("show_debug_stats")
        val NOISE_GATE_DB = floatPreferencesKey("noise_gate_db")
        val INPUT_SENSITIVITY = floatPreferencesKey("input_sensitivity")
        val LATENCY_MS = intPreferencesKey("latency_calibration_ms")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val MODEL_PATH = stringPreferencesKey("model_path")
        val MODEL_NAME = stringPreferencesKey("model_name")
        val MODEL_SIZE = longPreferencesKey("model_size_bytes")
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val CTX_LEN = intPreferencesKey("context_length")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val MAX_TOKENS = intPreferencesKey("max_output_tokens")
        val REF_PITCH = floatPreferencesKey("reference_pitch_hz")
        val AUTO_BPM_START = intPreferencesKey("auto_bpm_start_pct")
        val AUTO_BPM_STEP = intPreferencesKey("auto_bpm_step")
        val AUTO_BPM_THRESHOLD = intPreferencesKey("auto_bpm_threshold_pct")
        val AUTO_BPM_RUNS = intPreferencesKey("auto_bpm_required_runs")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            coachLanguage = CoachLanguage.fromCode(prefs[Keys.COACH_LANGUAGE]),
            showDebugStats = prefs[Keys.SHOW_DEBUG] ?: false,
            noiseGateDb = prefs[Keys.NOISE_GATE_DB] ?: -48f,
            inputSensitivity = prefs[Keys.INPUT_SENSITIVITY] ?: 1.0f,
            latencyCalibrationMs = prefs[Keys.LATENCY_MS] ?: 0,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            modelPath = prefs[Keys.MODEL_PATH]?.takeIf { it.isNotBlank() },
            modelName = prefs[Keys.MODEL_NAME]?.takeIf { it.isNotBlank() },
            modelSizeBytes = prefs[Keys.MODEL_SIZE] ?: 0L,
            cpuThreads = prefs[Keys.CPU_THREADS] ?: 0,
            contextLength = prefs[Keys.CTX_LEN] ?: 2048,
            temperature = prefs[Keys.TEMPERATURE] ?: 0.6f,
            maxOutputTokens = prefs[Keys.MAX_TOKENS] ?: 256,
            referencePitchHz = prefs[Keys.REF_PITCH] ?: 440f,
            autoBpmStartPct = prefs[Keys.AUTO_BPM_START] ?: 60,
            autoBpmStep = prefs[Keys.AUTO_BPM_STEP] ?: 5,
            autoBpmThresholdPct = prefs[Keys.AUTO_BPM_THRESHOLD] ?: 85,
            autoBpmRequiredRuns = prefs[Keys.AUTO_BPM_RUNS] ?: 2
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCoachLanguage(language: CoachLanguage) {
        context.settingsDataStore.edit { it[Keys.COACH_LANGUAGE] = language.code }
    }

    suspend fun setShowDebugStats(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_DEBUG] = enabled }
    }

    suspend fun setNoiseGateDb(db: Float) {
        context.settingsDataStore.edit { it[Keys.NOISE_GATE_DB] = db.coerceIn(-75f, -15f) }
    }

    suspend fun setInputSensitivity(sensitivity: Float) {
        context.settingsDataStore.edit { it[Keys.INPUT_SENSITIVITY] = sensitivity.coerceIn(0.5f, 3.0f) }
    }

    suspend fun setLatencyCalibrationMs(ms: Int) {
        context.settingsDataStore.edit { it[Keys.LATENCY_MS] = ms.coerceIn(-100, 100) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setActiveModel(path: String?, name: String?, sizeBytes: Long) {
        context.settingsDataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.MODEL_PATH)
                prefs.remove(Keys.MODEL_NAME)
                prefs[Keys.MODEL_SIZE] = 0L
            } else {
                prefs[Keys.MODEL_PATH] = path
                prefs[Keys.MODEL_NAME] = name ?: path.substringAfterLast('/')
                prefs[Keys.MODEL_SIZE] = sizeBytes
            }
        }
    }

    suspend fun setCpuThreads(threads: Int) {
        context.settingsDataStore.edit { it[Keys.CPU_THREADS] = threads.coerceIn(0, 8) }
    }

    suspend fun setContextLength(ctx: Int) {
        context.settingsDataStore.edit { it[Keys.CTX_LEN] = ctx }
    }

    suspend fun setTemperature(temp: Float) {
        context.settingsDataStore.edit { it[Keys.TEMPERATURE] = temp.coerceIn(0.1f, 1.2f) }
    }

    suspend fun setMaxOutputTokens(tokens: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_TOKENS] = tokens.coerceIn(64, 1024) }
    }

    suspend fun setReferencePitchHz(hz: Float) {
        context.settingsDataStore.edit { it[Keys.REF_PITCH] = hz.coerceIn(430f, 450f) }
    }

    suspend fun setAutoBpmStep(step: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_BPM_STEP] = step }
    }
}
