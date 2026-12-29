package com.aiguitarcoach.domain

import com.aiguitarcoach.data.Exercise
import com.aiguitarcoach.data.NoteEvent
import org.json.JSONObject
import java.util.UUID

object TabParser {

    fun parseExerciseJson(obj: JSONObject, isCustom: Boolean): Exercise {
        val notesArr = obj.getJSONArray("notes")
        val notes = mutableListOf<NoteEvent>()
        for (i in 0 until notesArr.length()) {
            val n = notesArr.getJSONObject(i)
            notes += NoteEvent(
                beat = n.optDouble("beat", i * 0.5),
                duration = n.optDouble("duration", 0.5),
                stringNumber = n.optInt("string", 6).coerceIn(1, 6),
                fret = n.optInt("fret", 0).coerceIn(0, 24),
                finger = n.optInt("finger", 0).coerceIn(0, 4),
                label = n.optString("label").takeIf { it.isNotBlank() },
                chord = n.optString("chord").takeIf { it.isNotBlank() },
                palmMute = n.optBoolean("palmMute", false),
                accent = n.optBoolean("accent", false)
            )
        }
        return Exercise(
            id = obj.optString("id").ifBlank { "custom_${UUID.randomUUID().toString().take(8)}" },
            title = obj.optString("title").ifBlank { "Egen øvelse" },
            category = obj.optString("category").ifBlank { "Egne" },
            difficulty = obj.optInt("difficulty", 1).coerceIn(1, 3),
            tuning = obj.optString("tuning").ifBlank { "Standard" },
            startBpm = obj.optInt("startBpm", 70).coerceIn(40, 220),
            targetBpm = obj.optInt("targetBpm", 110).coerceIn(40, 240),
            timeSignature = obj.optString("timeSignature").ifBlank { "4/4" },
            notes = notes.sortedBy { it.beat },
            isCustom = isCustom
        )
    }

    fun parseAsciiOrJson(raw: String, title: String = "Egen tab"): Result<Exercise> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Indsæt en ASCII-tab eller JSON først."))
        }
        if (trimmed.startsWith("{")) {
            return runCatching {
                val obj = JSONObject(trimmed)
                if (!obj.has("title") && title.isNotBlank()) obj.put("title", title)
                if (!obj.has("category")) obj.put("category", "Egne")
                parseExerciseJson(obj, isCustom = true)
            }
        }

        val lines = trimmed.lines()
            .map { it.trim() }
            .filter { it.contains("|") && it.count { ch -> ch == '-' || ch.isDigit() } >= 2 }

        if (lines.size !in 1..6) {
            return Result.failure(
                IllegalArgumentException("Forventede 1–6 strenglinjer med '|' (f.eks. E|--0--3--5--|).")
            )
        }

        val stringRows = mutableListOf<Pair<Int, String>>()
        val labelMap = mapOf(
            'e' to 1,
            'b' to 2,
            'g' to 3,
            'd' to 4,
            'a' to 5
        )

        lines.forEachIndexed { index, line ->
            val prefix = line.substringBefore("|").trim()
            val body = line.substringAfter("|").substringBeforeLast("|").ifEmpty { line.substringAfter("|") }
            val stringNumber = when {
                prefix == "E" -> 6
                prefix == "e" -> 1
                prefix.length == 1 && labelMap.containsKey(prefix[0].lowercaseChar()) ->
                    labelMap.getValue(prefix[0].lowercaseChar())
                lines.size == 6 -> index + 1
                else -> (6 - (lines.size - 1 - index)).coerceIn(1, 6)
            }
            stringRows += stringNumber to body
        }

        val events = mutableListOf<NoteEvent>()
        val stepToBeat = 0.25

        for ((stringNumber, content) in stringRows) {
            var i = 0
            var col = 0
            while (i < content.length) {
                val ch = content[i]
                if (ch.isDigit()) {
                    val start = i
                    while (i < content.length && content[i].isDigit()) {
                        i++
                    }
                    val fret = content.substring(start, i).toIntOrNull()
                    if (fret != null && fret in 0..24) {
                        events += NoteEvent(
                            beat = col * stepToBeat,
                            duration = 0.5,
                            stringNumber = stringNumber,
                            fret = fret,
                            finger = guessFinger(fret)
                        )
                    }
                    col += (i - start)
                } else {
                    i++
                    col++
                }
            }
        }

        if (events.isEmpty()) {
            return Result.failure(IllegalArgumentException("Ingen båndnumre fundet i tabben."))
        }

        val minBeat = events.minOf { it.beat }
        val normalized = events
            .map { it.copy(beat = ((it.beat - minBeat) * 4.0).toInt() / 4.0) }
            .sortedWith(compareBy<NoteEvent> { it.beat }.thenByDescending { it.stringNumber })

        return Result.success(
            Exercise(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                title = title.trim().ifBlank { "Egen tab" },
                category = "Egne",
                difficulty = 1,
                tuning = "Standard",
                startBpm = 70,
                targetBpm = 110,
                timeSignature = "4/4",
                notes = normalized,
                isCustom = true
            )
        )
    }

    private fun guessFinger(fret: Int): Int = when {
        fret == 0 -> 0
        fret in 1..4 -> fret
        else -> 1
    }
}
