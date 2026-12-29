package com.aiguitarcoach.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class LocalDatabase(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                exercise_id TEXT NOT NULL,
                exercise_title TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                duration_sec INTEGER NOT NULL,
                start_bpm INTEGER NOT NULL,
                achieved_bpm INTEGER NOT NULL,
                target_bpm INTEGER NOT NULL,
                accuracy_pct INTEGER NOT NULL,
                avg_timing_ms INTEGER NOT NULL,
                timing_bias TEXT NOT NULL,
                best_streak INTEGER NOT NULL,
                weak_transitions_json TEXT NOT NULL,
                pitch_note TEXT NOT NULL,
                is_new_record INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS exercise_records (
                exercise_id TEXT PRIMARY KEY,
                max_clean_bpm INTEGER NOT NULL,
                last_accuracy_pct INTEGER NOT NULL,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS custom_exercises (
                id TEXT PRIMARY KEY,
                payload_json TEXT NOT NULL,
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                debug_info TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_ex_ts ON sessions(exercise_id, timestamp_ms DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 1) {
            onCreate(db)
        }
    }

    fun insertSession(record: PracticeSessionRecord): PracticeSessionRecord {
        val db = writableDatabase
        val currentBest = getMaxCleanBpm(record.exerciseId)
        val qualifiesAsClean = record.accuracyPct >= 80
        val newRecord = qualifiesAsClean && record.achievedBpm > currentBest

        val values = ContentValues().apply {
            put("exercise_id", record.exerciseId)
            put("exercise_title", record.exerciseTitle)
            put("timestamp_ms", record.timestampMs)
            put("duration_sec", record.durationSec)
            put("start_bpm", record.startBpm)
            put("achieved_bpm", record.achievedBpm)
            put("target_bpm", record.targetBpm)
            put("accuracy_pct", record.accuracyPct)
            put("avg_timing_ms", record.avgTimingMs)
            put("timing_bias", record.timingBias)
            put("best_streak", record.bestStreak)
            put("weak_transitions_json", JSONArray(record.weakTransitions).toString())
            put("pitch_note", record.pitchNote)
            put("is_new_record", if (newRecord) 1 else 0)
        }
        val rowId = db.insert("sessions", null, values)

        val recValues = ContentValues().apply {
            put("exercise_id", record.exerciseId)
            put("max_clean_bpm", if (newRecord) record.achievedBpm else currentBest)
            put("last_accuracy_pct", record.accuracyPct)
            put("updated_at_ms", record.timestampMs)
        }
        db.insertWithOnConflict(
            "exercise_records",
            null,
            recValues,
            SQLiteDatabase.CONFLICT_REPLACE
        )

        return record.copy(id = rowId, isNewRecord = newRecord)
    }

    fun getMaxCleanBpm(exerciseId: String): Int {
        readableDatabase.rawQuery(
            "SELECT max_clean_bpm FROM exercise_records WHERE exercise_id = ?",
            arrayOf(exerciseId)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun getAllRecords(): Map<String, Pair<Int, Int>> {
        val out = mutableMapOf<String, Pair<Int, Int>>()
        readableDatabase.rawQuery(
            "SELECT exercise_id, max_clean_bpm, last_accuracy_pct FROM exercise_records",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out[cursor.getString(0)] = cursor.getInt(1) to cursor.getInt(2)
            }
        }
        return out
    }

    fun getRecentSessions(limit: Int = 25): List<PracticeSessionRecord> {
        val out = mutableListOf<PracticeSessionRecord>()
        readableDatabase.rawQuery(
            """
            SELECT id, exercise_id, exercise_title, timestamp_ms, duration_sec, start_bpm,
                   achieved_bpm, target_bpm, accuracy_pct, avg_timing_ms, timing_bias,
                   best_streak, weak_transitions_json, pitch_note, is_new_record
            FROM sessions
            ORDER BY timestamp_ms DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val jsonArr = runCatching { JSONArray(cursor.getString(12)) }.getOrNull()
                val weakList = mutableListOf<String>()
                if (jsonArr != null) {
                    for (i in 0 until jsonArr.length()) {
                        weakList += jsonArr.optString(i)
                    }
                }
                out += PracticeSessionRecord(
                    id = cursor.getLong(0),
                    exerciseId = cursor.getString(1),
                    exerciseTitle = cursor.getString(2),
                    timestampMs = cursor.getLong(3),
                    durationSec = cursor.getInt(4),
                    startBpm = cursor.getInt(5),
                    achievedBpm = cursor.getInt(6),
                    targetBpm = cursor.getInt(7),
                    accuracyPct = cursor.getInt(8),
                    avgTimingMs = cursor.getInt(9),
                    timingBias = cursor.getString(10),
                    bestStreak = cursor.getInt(11),
                    weakTransitions = weakList,
                    pitchNote = cursor.getString(13),
                    isNewRecord = cursor.getInt(14) == 1
                )
            }
        }
        return out
    }

    fun getBpmHistory(exerciseId: String, limit: Int = 30): List<BpmHistoryPoint> {
        val out = mutableListOf<BpmHistoryPoint>()
        readableDatabase.rawQuery(
            """
            SELECT timestamp_ms, achieved_bpm, accuracy_pct
            FROM sessions
            WHERE exercise_id = ?
            ORDER BY timestamp_ms ASC
            LIMIT ?
            """.trimIndent(),
            arrayOf(exerciseId, limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out += BpmHistoryPoint(
                    timestampMs = cursor.getLong(0),
                    bpm = cursor.getInt(1),
                    accuracyPct = cursor.getInt(2)
                )
            }
        }
        return out
    }

    fun getDashboardStats(): DashboardStats {
        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
        var weeklySeconds = 0
        var totalSessions = 0
        val dayKeys = sortedSetOf(compareByDescending<Long> { it })

        readableDatabase.rawQuery(
            "SELECT timestamp_ms, duration_sec FROM sessions ORDER BY timestamp_ms DESC",
            null
        ).use { cursor ->
            val cal = Calendar.getInstance()
            while (cursor.moveToNext()) {
                val ts = cursor.getLong(0)
                val dur = cursor.getInt(1)
                totalSessions++
                if (ts >= weekAgo) {
                    weeklySeconds += dur
                }
                cal.timeInMillis = ts
                val key = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
                dayKeys += key
            }
        }

        val streak = computeStreakDays(dayKeys)
        return DashboardStats(
            weeklyMinutes = (weeklySeconds / 60).coerceAtLeast(if (weeklySeconds > 0) 1 else 0),
            streakDays = streak,
            totalSessions = totalSessions
        )
    }

    private fun computeStreakDays(dayKeysDesc: Set<Long>): Int {
        if (dayKeysDesc.isEmpty()) return 0
        val cal = Calendar.getInstance()
        val todayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)

        if (todayKey !in dayKeysDesc && yesterdayKey !in dayKeysDesc) return 0

        var streak = 0
        val checkCal = Calendar.getInstance()
        if (todayKey !in dayKeysDesc) {
            checkCal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (true) {
            val k = checkCal.get(Calendar.YEAR) * 1000L + checkCal.get(Calendar.DAY_OF_YEAR)
            if (k in dayKeysDesc) {
                streak++
                checkCal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    fun getWeakSpots(limit: Int = 5): List<WeakSpotSummary> {
        val sessions = getRecentSessions(40)
        val grouped = mutableMapOf<Triple<String, String, String>, Int>()
        for (s in sessions) {
            for (t in s.weakTransitions) {
                val cleaned = t.substringBefore(" (").trim()
                if (cleaned.isNotEmpty()) {
                    val key = Triple(s.exerciseId, s.exerciseTitle, cleaned)
                    grouped[key] = (grouped[key] ?: 0) + 1
                }
            }
        }
        return grouped.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { (key, count) ->
                WeakSpotSummary(
                    exerciseId = key.first,
                    exerciseTitle = key.second,
                    transition = key.third,
                    count = count
                )
            }
    }

    fun insertCustomExercise(exercise: Exercise) {
        val values = ContentValues().apply {
            put("id", exercise.id)
            put("payload_json", exercise.toJson().toString())
            put("created_at_ms", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            "custom_exercises",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getCustomExerciseJsons(): List<String> {
        val list = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT payload_json FROM custom_exercises ORDER BY created_at_ms DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += cursor.getString(0)
            }
        }
        return list
    }

    fun insertChatMessage(message: ChatMessage): Long {
        val values = ContentValues().apply {
            put("role", message.role.name)
            put("content", message.content)
            put("timestamp_ms", message.timestampMs)
            put("debug_info", message.debugInfo)
        }
        return writableDatabase.insert("chat_messages", null, values)
    }

    fun getChatMessages(limit: Int = 80): List<ChatMessage> {
        val out = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT id, role, content, timestamp_ms, debug_info FROM chat_messages ORDER BY id ASC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val role = runCatching { ChatRole.valueOf(cursor.getString(1)) }.getOrDefault(ChatRole.ASSISTANT)
                out += ChatMessage(
                    id = cursor.getLong(0),
                    role = role,
                    content = cursor.getString(2),
                    timestampMs = cursor.getLong(3),
                    debugInfo = cursor.getString(4)
                )
            }
        }
        return out
    }

    fun clearChatHistory() {
        writableDatabase.delete("chat_messages", null, null)
    }

    fun clearPracticeHistory() {
        writableDatabase.delete("sessions", null, null)
        writableDatabase.delete("exercise_records", null, null)
    }

    fun exportHistoryJson(): String {
        val sessions = getRecentSessions(500)
        val arr = JSONArray()
        sessions.forEach { s ->
            arr.put(JSONObject().apply {
                put("exerciseId", s.exerciseId)
                put("exerciseTitle", s.exerciseTitle)
                put("timestampMs", s.timestampMs)
                put("durationSec", s.durationSec)
                put("startBpm", s.startBpm)
                put("achievedBpm", s.achievedBpm)
                put("targetBpm", s.targetBpm)
                put("accuracyPct", s.accuracyPct)
                put("avgTimingMs", s.avgTimingMs)
                put("timingBias", s.timingBias)
                put("bestStreak", s.bestStreak)
                put("weakTransitions", JSONArray(s.weakTransitions))
                put("pitchNote", s.pitchNote)
                put("isNewRecord", s.isNewRecord)
            })
        }
        return arr.toString(2)
    }

    companion object {
        private const val DB_NAME = "ai_guitar_coach.db"
        private const val DB_VERSION = 1
    }
}
