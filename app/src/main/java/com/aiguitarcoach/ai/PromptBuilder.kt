package com.aiguitarcoach.ai

import com.aiguitarcoach.data.CoachLanguage
import com.aiguitarcoach.data.PracticeSessionRecord
import org.json.JSONArray
import org.json.JSONObject

object PromptBuilder {

    fun buildSystemPrompt(language: CoachLanguage): String {
        return when (language) {
            CoachLanguage.DANISH ->
                "Du er en rolig, skarp og praktisk guitarcoach, der kører 100% lokalt offline. " +
                    "Brug KUN tal og observationer, der faktisk står i de leverede JSON-målinger — opfind aldrig nye målinger. " +
                    "Svar på dansk i højst 3–4 korte, konkrete punkter med næste øveskridt (tempo, fingerplacering, muting eller timing). Ingen lang snak."
            CoachLanguage.ENGLISH ->
                "You are a calm, sharp, practical guitar coach running 100% locally offline. " +
                    "Use ONLY metrics present in the supplied JSON payload — never invent numbers. " +
                    "Answer in English with at most 3–4 concise, actionable bullet points covering tempo, fingering, muting, or timing."
        }
    }

    fun buildUserPrompt(
        userMessage: String,
        latestSession: PracticeSessionRecord?,
        recentSessions: List<PracticeSessionRecord>
    ): String {
        val sb = StringBuilder()
        sb.appendLine(userMessage.trim())
        if (latestSession != null || recentSessions.isNotEmpty()) {
            val payload = JSONObject()
            if (latestSession != null) {
                payload.put("latest_session", JSONObject(latestSession.toCoachJson()))
            }
            if (recentSessions.isNotEmpty()) {
                val hist = JSONArray()
                recentSessions.take(4).forEach { s ->
                    hist.put(
                        JSONObject().apply {
                            put("exercise", s.exerciseTitle)
                            put("bpm", s.achievedBpm)
                            put("target_bpm", s.targetBpm)
                            put("accuracy_pct", s.accuracyPct)
                            put("avg_timing_ms", s.avgTimingMs)
                        }
                    )
                }
                payload.put("recent_history", hist)
            }
            sb.appendLine()
            sb.appendLine("Måledata (JSON):")
            sb.appendLine(payload.toString())
        }
        return sb.toString().trim()
    }
}
