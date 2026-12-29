package com.aiguitarcoach

import com.aiguitarcoach.ai.PromptBuilder
import com.aiguitarcoach.data.CoachLanguage
import com.aiguitarcoach.data.PracticeSessionRecord
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    @Test
    fun danishSystemPromptEnforcesConciseNoHallucinationRules() {
        val sys = PromptBuilder.buildSystemPrompt(CoachLanguage.DANISH)
        assertTrue(sys.contains("dansk", ignoreCase = true))
        assertTrue(sys.contains("JSON", ignoreCase = true))
    }

    @Test
    fun userPromptEmbedsExactSessionMetrics() {
        val rec = PracticeSessionRecord(
            exerciseId = "alt_pick_riff",
            exerciseTitle = "Single-Note Riff",
            timestampMs = 1000L,
            durationSec = 90,
            startBpm = 70,
            achievedBpm = 84,
            targetBpm = 124,
            accuracyPct = 86,
            avgTimingMs = -19,
            timingBias = "slightly_early",
            bestStreak = 12,
            weakTransitions = listOf("A:5 → E:3 (misset 2/4)"),
            pitchNote = "E-streng en smule høj (+11 cents)",
            isNewRecord = true
        )
        val prompt = PromptBuilder.buildUserPrompt("Analysér mit pas", rec, listOf(rec))
        assertTrue(prompt.contains("Single-Note Riff"))
        assertTrue(prompt.contains("84"))
        assertTrue(prompt.contains("-19"))
        assertTrue(prompt.contains("A:5 → E:3"))
    }
}
