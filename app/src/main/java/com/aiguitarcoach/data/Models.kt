package com.aiguitarcoach.data

import com.aiguitarcoach.ui.theme.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

enum class CoachLanguage(val code: String, val label: String) {
    DANISH("da", "Dansk"),
    ENGLISH("en", "Engelsk");

    companion object {
        fun fromCode(code: String?): CoachLanguage =
            entries.firstOrNull { it.code == code } ?: DANISH
    }
}

enum class TuningPreset(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val stringMidi: IntArray, // index 0 = string 6 (lowest), index 5 = string 1 (highest)
    val stringLabels: List<String>
) {
    STANDARD(
        id = "Standard",
        displayName = "Standard",
        shortLabel = "Std",
        stringMidi = intArrayOf(40, 45, 50, 55, 59, 64),
        stringLabels = listOf("E", "A", "D", "G", "B", "e")
    ),
    DROP_D(
        id = "Drop D",
        displayName = "Drop D",
        shortLabel = "Drop D",
        stringMidi = intArrayOf(38, 45, 50, 55, 59, 64),
        stringLabels = listOf("D", "A", "D", "G", "B", "e")
    ),
    EB_STANDARD(
        id = "Eb Standard",
        displayName = "Eb Standard",
        shortLabel = "Eb",
        stringMidi = intArrayOf(39, 44, 49, 54, 58, 63),
        stringLabels = listOf("Eb", "Ab", "Db", "Gb", "Bb", "eb")
    );

    companion object {
        fun fromId(id: String?): TuningPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STANDARD
    }
}

enum class NoteJudgement {
    UPCOMING,
    ACTIVE,
    HIT,
    WARN,
    MISS
}

data class NoteEvent(
    val beat: Double,
    val duration: Double,
    val stringNumber: Int, // 1 = high e, 6 = low E
    val fret: Int,
    val finger: Int = 0,
    val label: String? = null,
    val chord: String? = null,
    val palmMute: Boolean = false,
    val accent: Boolean = false
)

data class Exercise(
    val id: String,
    val title: String,
    val category: String,
    val difficulty: Int,
    val tuning: String,
    val startBpm: Int,
    val targetBpm: Int,
    val timeSignature: String,
    val notes: List<NoteEvent>,
    val isCustom: Boolean = false
) {
    val beatsPerMeasure: Int
        get() = timeSignature.substringBefore("/").toIntOrNull() ?: 4

    val totalBeats: Double
        get() {
            val end = notes.maxOfOrNull { it.beat + it.duration } ?: beatsPerMeasure.toDouble()
            val measures = kotlin.math.ceil(end / beatsPerMeasure.toDouble()).toInt().coerceAtLeast(1)
            return (measures * beatsPerMeasure).toDouble()
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("category", category)
        put("difficulty", difficulty)
        put("tuning", tuning)
        put("startBpm", startBpm)
        put("targetBpm", targetBpm)
        put("timeSignature", timeSignature)
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(JSONObject().apply {
                put("beat", n.beat)
                put("duration", n.duration)
                put("string", n.stringNumber)
                put("fret", n.fret)
                put("finger", n.finger)
                n.label?.let { put("label", it) }
                n.chord?.let { put("chord", it) }
                if (n.palmMute) put("palmMute", true)
                if (n.accent) put("accent", true)
            })
        }
        put("notes", arr)
    }
}

data class PracticeSessionRecord(
    val id: Long = 0L,
    val exerciseId: String,
    val exerciseTitle: String,
    val timestampMs: Long,
    val durationSec: Int,
    val startBpm: Int,
    val achievedBpm: Int,
    val targetBpm: Int,
    val accuracyPct: Int,
    val avgTimingMs: Int,
    val timingBias: String, // "slightly_early", "on_time", "slightly_late"
    val bestStreak: Int,
    val weakTransitions: List<String>,
    val pitchNote: String,
    val isNewRecord: Boolean
) {
    fun toCoachJson(): String = JSONObject().apply {
        put("exercise", exerciseTitle)
        put("target_bpm", targetBpm)
        put("achieved_bpm", achievedBpm)
        put("accuracy_pct", accuracyPct)
        put("avg_timing_ms", avgTimingMs)
        put("timing_bias", timingBias)
        put("weak_transitions", JSONArray(weakTransitions))
        if (pitchNote.isNotBlank()) {
            put("pitch_note", pitchNote)
        }
    }.toString(2)
}

data class WeakSpotSummary(
    val exerciseId: String,
    val exerciseTitle: String,
    val transition: String,
    val count: Int
)

enum class ChatRole {
    USER,
    ASSISTANT
}

data class ChatMessage(
    val id: Long = 0L,
    val role: ChatRole,
    val content: String,
    val timestampMs: Long,
    val debugInfo: String? = null,
    val isStreaming: Boolean = false
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val coachLanguage: CoachLanguage = CoachLanguage.DANISH,
    val showDebugStats: Boolean = false,
    val noiseGateDb: Float = -48f,
    val inputSensitivity: Float = 1.0f,
    val latencyCalibrationMs: Int = 0,
    val hapticsEnabled: Boolean = true,
    val modelPath: String? = null,
    val modelName: String? = null,
    val modelSizeBytes: Long = 0L,
    val cpuThreads: Int = 0, // 0 = auto
    val contextLength: Int = 2048,
    val temperature: Float = 0.6f,
    val maxOutputTokens: Int = 256,
    val referencePitchHz: Float = 440f,
    val autoBpmStartPct: Int = 60,
    val autoBpmStep: Int = 5,
    val autoBpmThresholdPct: Int = 85,
    val autoBpmRequiredRuns: Int = 2
)

data class DeviceHardwareInfo(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val freeStorageBytes: Long
) {
    val recommendedTierLabel: String
        get() = if (totalRamBytes >= 7L * 1024L * 1024L * 1024L) {
            "Balanceret (3B Q4_K_M, ~1,8–2,2 GB)"
        } else {
            "Let (1B–1.5B Q4_K_M, ~0,7–1,1 GB)"
        }
}

enum class ModelRuntimeState {
    BASIS_MODE,
    LOADING,
    READY,
    ERROR
}

data class LlmRuntimeStats(
    val loaded: Boolean = false,
    val ctx: Int = 2048,
    val threads: Int = 4,
    val modelGb: Double = 0.0,
    val tokensPerSec: Double = 0.0
)

data class BpmHistoryPoint(
    val timestampMs: Long,
    val bpm: Int,
    val accuracyPct: Int
)

data class DashboardStats(
    val weeklyMinutes: Int,
    val streakDays: Int,
    val totalSessions: Int
)
