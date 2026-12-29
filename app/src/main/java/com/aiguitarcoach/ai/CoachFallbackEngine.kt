package com.aiguitarcoach.ai

import com.aiguitarcoach.data.CoachLanguage
import com.aiguitarcoach.data.PracticeSessionRecord
import kotlin.math.abs

object CoachFallbackEngine {

    fun generateReply(
        userMessage: String,
        latestSession: PracticeSessionRecord?,
        language: CoachLanguage
    ): String {
        val lower = userMessage.lowercase()
        val isEn = language == CoachLanguage.ENGLISH

        if (latestSession != null && (
                lower.contains("analys") || lower.contains("session") ||
                    lower.contains("øvepas") || lower.contains("feedback") ||
                    lower.contains("pas") || lower.contains("json")
                )
        ) {
            return buildSessionFeedback(latestSession, isEn)
        }

        if (lower.contains("warm") || lower.contains("opvarm")) {
            return if (isEn) {
                """
                **10-minute warm-up:**
                - **0–3 min:** Chromatic Spider (`5-6-7-8`) at 60 BPM, light left-hand pressure.
                - **3–6 min:** Alternate picking on open E and A strings with 8th notes at 75 BPM.
                - **6–10 min:** Slow power chord shifts (`E5 → G5 → A5`) at 70 BPM focusing on muting unused strings.
                """.trimIndent()
            } else {
                """
                **10-minutters opvarmning:**
                - **0–3 min:** *Kromatisk Spider* (`5-6-7-8`) på 60 BPM med helt let tryk i venstre hånd.
                - **3–6 min:** Alternativt anslag (ned/op) på løs E- og A-streng i 8.-dele på 75 BPM.
                - **6–10 min:** Rolige skift mellem `E5 → G5 → A5` på 70 BPM med fokus på at dæmpe ubenyttede strenge.
                """.trimIndent()
            }
        }

        if (lower.contains("power chord") || lower.contains("buzz") || lower.contains("e5")) {
            return if (isEn) {
                """
                **Cleaner power chords (no buzz):**
                - Place your index finger right behind the fret wire, not in the middle.
                - Rest the tip slightly against the string above (lower pitch) to mute accidental rings.
                - Lower gain slightly and strum strictly the 2–3 strings of the chord.
                """.trimIndent()
            } else {
                """
                **Renere power chords uden buzz:**
                - Placér pegefingeren **lige bag båndstaven** (ikke midt mellem båndene).
                - Lad spidsen af pegefingeren røre nabostrengen blidt, så kun de 2–3 strenge i akkorden ringer.
                - Spil samme skift 10 BPM langsommere i 2 minutter, og tjek at hvert anslag lyder ensartet.
                """.trimIndent()
            }
        }

        return if (latestSession != null) {
            buildSessionFeedback(latestSession, isEn)
        } else if (isEn) {
            """
            **Basis mode active (no `.gguf` model loaded yet):**
            - Complete a short run in **Øv** to get concrete timing and transition tips.
            - To unlock open coaching chat, import a `.gguf` model in **Settings → Local AI Model**.
            """.trimIndent()
        } else {
            """
            **Basis-mode aktiv (ingen lokal `.gguf`-model indlæst endnu):**
            - Kør et kort øvepas under **Øv**, så giver jeg dig konkret feedback ud fra dine timing- og træftal.
            - Vil du have fri, dybere samtale offline, kan du importere en `.gguf`-model under **Indstillinger → Lokal AI-model**.
            """.trimIndent()
        }
    }

    private fun buildSessionFeedback(s: PracticeSessionRecord, isEn: Boolean): String {
        val tips = mutableListOf<String>()
        if (isEn) {
            tips += "**${s.exerciseTitle}:** ${s.accuracyPct}% accuracy at **${s.achievedBpm} BPM** (target ${s.targetBpm} BPM)."
            when {
                s.accuracyPct < 70 -> tips += "- Drop tempo by **10 BPM** until you hit two clean runs above 85%."
                s.accuracyPct < 85 -> tips += "- Hold **${s.achievedBpm} BPM** for one more pass to lock consistency before speeding up."
                else -> tips += "- Solid control at **${s.achievedBpm} BPM** — ready for a **+5 BPM** step."
            }
            if (abs(s.avgTimingMs) >= 12) {
                val dir = if (s.avgTimingMs < 0) "early" else "late"
                tips += "- Timing bias is **${s.avgTimingMs} ms ($dir)** — tap your foot on beats 1 and 3 with the metronome."
            }
            s.weakTransitions.firstOrNull()?.let {
                tips += "- Loop the weakest transition first: **$it**."
            }
            if (s.pitchNote.isNotBlank()) {
                tips += "- Tuning check: ${s.pitchNote}."
            }
        } else {
            tips += "**${s.exerciseTitle}:** ${s.accuracyPct}% ramt ved **${s.achievedBpm} BPM** (mål ${s.targetBpm} BPM)."
            when {
                s.accuracyPct < 70 ->
                    tips += "- Sænk tempoet med **10 BPM**, til du rammer to rene gennemløb over **85%**."
                s.accuracyPct < 85 ->
                    tips += "- Bliv på **${s.achievedBpm} BPM** et par runder mere, så fingrene lander sikkert før næste øgning."
                else ->
                    tips += "- Stærk kontrol på **${s.achievedBpm} BPM** — du er klar til næste trin (**+5 BPM**)."
            }
            if (abs(s.avgTimingMs) >= 12) {
                val dir = if (s.avgTimingMs < 0) "lidt for tidligt" else "lidt for sent"
                tips += "- Din timing ligger i snit **${s.avgTimingMs} ms** ($dir). Træn 2 takter med klik på alle fire slag."
            }
            s.weakTransitions.firstOrNull()?.let {
                tips += "- Loop dit svageste skift alene i 1 minut: **$it**."
            }
            if (s.pitchNote.isNotBlank()) {
                tips += "- Stemmefokus: **${s.pitchNote}**."
            }
        }
        return tips.joinToString("\n")
    }
}
