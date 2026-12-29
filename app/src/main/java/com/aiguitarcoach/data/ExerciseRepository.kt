package com.aiguitarcoach.data

import android.content.Context
import com.aiguitarcoach.domain.TabParser
import org.json.JSONArray
import org.json.JSONObject

class ExerciseRepository(
    private val context: Context,
    private val database: LocalDatabase
) {
    private var cachedBuiltIn: List<Exercise>? = null

    fun getAllExercises(): List<Exercise> {
        val builtIn = loadBuiltInExercises()
        val custom = database.getCustomExerciseJsons().mapNotNull { json ->
            runCatching { TabParser.parseExerciseJson(JSONObject(json), isCustom = true) }.getOrNull()
        }
        return builtIn + custom
    }

    fun getExerciseById(id: String): Exercise? =
        getAllExercises().firstOrNull { it.id == id }

    fun saveCustomExercise(exercise: Exercise) {
        database.insertCustomExercise(exercise.copy(isCustom = true))
    }

    fun getRecommendedExercise(): Exercise {
        val all = getAllExercises()
        val weak = database.getWeakSpots(1).firstOrNull()
        if (weak != null) {
            all.firstOrNull { it.id == weak.exerciseId }?.let { return it }
        }
        val recent = database.getRecentSessions(1).firstOrNull()
        if (recent != null) {
            all.firstOrNull { it.id == recent.exerciseId }?.let { return it }
        }
        return all.firstOrNull { it.id == "power_chord_foundation" } ?: all.first()
    }

    private fun loadBuiltInExercises(): List<Exercise> {
        cachedBuiltIn?.let { return it }
        val jsonText = context.assets.open("exercises/starter_pack.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val arr = JSONArray(jsonText)
        val parsed = mutableListOf<Exercise>()
        for (i in 0 until arr.length()) {
            parsed += TabParser.parseExerciseJson(arr.getJSONObject(i), isCustom = false)
        }
        cachedBuiltIn = parsed
        return parsed
    }
}
