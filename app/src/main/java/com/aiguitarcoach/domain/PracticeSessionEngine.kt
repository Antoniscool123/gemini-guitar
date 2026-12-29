package com.aiguitarcoach.domain

import com.aiguitarcoach.data.Exercise
import com.aiguitarcoach.data.NoteEvent
import com.aiguitarcoach.data.NoteJudgement
import com.aiguitarcoach.data.PracticeSessionRecord
import com.aiguitarcoach.data.TuningPreset
import kotlin.math.abs
import kotlin.math.roundToInt

data class TransitionFailure(
    val label: String,
    var missed: Int = 0,
    var total: Int = 0
)

class PracticeSessionEngine(
    private val exercise: Exercise,
    private val tuning: TuningPreset,
    private val startBpm: Int
) {
    private val noteJudgements = Array(exercise.notes.size) { NoteJudgement.UPCOMING }
    private val noteTimingOffsetsMs = mutableListOf<Int>()
    private val pitchCentsAccumulator = mutableMapOf<Int, MutableList<Float>>()
    private val transitionStats = mutableMapOf<String, TransitionFailure>()

    private var currentStreak = 0
    private var bestStreak = 0
    private var totalHits = 0
    private var totalAttempts = 0
    private var startedAtMs = System.currentTimeMillis()
    private var achievedBpm = startBpm
    private var evaluatedMask = BooleanArray(exercise.notes.size)

    fun resetForNewRun(bpm: Int) {
        for (i in noteJudgements.indices) {
            noteJudgements[i] = NoteJudgement.UPCOMING
            evaluatedMask[i] = false
        }
        achievedBpm = maxOf(achievedBpm, bpm)
    }

    fun startClock() {
        startedAtMs = System.currentTimeMillis()
    }

    fun allJudgements(): List<NoteJudgement> = noteJudgements.toList()

    fun evaluateNote(
        index: Int,
        detectedMidi: Int?,
        detectedCents: Float,
        detectedChord: String?,
        timingOffsetMs: Int,
        latencyCalibrationMs: Int
    ): NoteJudgement {
        if (index !in exercise.notes.indices || evaluatedMask[index]) {
            return noteJudgements.getOrElse(index) { NoteJudgement.UPCOMING }
        }
        val note = exercise.notes[index]
        val expectedMidi = PitchMath.expectedMidiForNote(tuning, note.stringNumber, note.fret)
        val adjustedOffset = timingOffsetMs - latencyCalibrationMs
        val absTiming = abs(adjustedOffset)

        val chordMatch = note.chord != null && detectedChord != null &&
            detectedChord.equals(note.chord, ignoreCase = true)

        val pitchMatch = detectedMidi != null && (
            detectedMidi == expectedMidi ||
                detectedMidi == expectedMidi + 12 ||
                detectedMidi == expectedMidi - 12 ||
                (abs(detectedMidi - expectedMidi) == 7 && note.chord?.endsWith("5") == true)
            )

        val judgement = when {
            (chordMatch || pitchMatch) && absTiming <= 85 && abs(detectedCents) <= 22f -> NoteJudgement.HIT
            (chordMatch || pitchMatch) && absTiming <= 180 -> NoteJudgement.WARN
            detectedMidi != null && abs(detectedMidi - expectedMidi) <= 1 -> NoteJudgement.WARN
            else -> NoteJudgement.MISS
        }

        noteJudgements[index] = judgement
        evaluatedMask[index] = true
        totalAttempts++

        if (judgement != NoteJudgement.MISS) {
            totalHits++
            noteTimingOffsetsMs += adjustedOffset
            if (pitchMatch) {
                pitchCentsAccumulator.getOrPut(note.stringNumber) { mutableListOf() } += detectedCents
            }
            if (judgement == NoteJudgement.HIT) {
                currentStreak++
                if (currentStreak > bestStreak) bestStreak = currentStreak
            } else {
                currentStreak = 0
            }
        } else {
            currentStreak = 0
        }

        if (index > 0) {
            val prev = exercise.notes[index - 1]
            val key = "${formatNode(prev)} → ${formatNode(note)}"
            val stat = transitionStats.getOrPut(key) { TransitionFailure(key) }
            stat.total++
            if (judgement == NoteJudgement.MISS) {
                stat.missed++
            }
        }

        return judgement
    }

    fun markMissedUpTo(beatPosition: Double) {
        for (i in exercise.notes.indices) {
            if (!evaluatedMask[i] && beatPosition > exercise.notes[i].beat + 0.65) {
                noteJudgements[i] = NoteJudgement.MISS
                evaluatedMask[i] = true
                totalAttempts++
                currentStreak = 0
                if (i > 0) {
                    val key = "${formatNode(exercise.notes[i - 1])} → ${formatNode(exercise.notes[i])}"
                    val stat = transitionStats.getOrPut(key) { TransitionFailure(key) }
                    stat.total++
                    stat.missed++
                }
            }
        }
    }

    fun currentAccuracyPct(): Int {
        if (totalAttempts == 0) return 0
        return ((totalHits.toFloat() / totalAttempts.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun currentRunAccuracyPct(): Int {
        val evaluated = evaluatedMask.count { it }
        if (evaluated == 0) return 0
        val hits = noteJudgements.count { it == NoteJudgement.HIT || it == NoteJudgement.WARN }
        return ((hits.toFloat() / evaluated.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun buildSessionRecord(finalBpm: Int): PracticeSessionRecord {
        achievedBpm = maxOf(achievedBpm, finalBpm)
        val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
        val avgOffset = if (noteTimingOffsetsMs.isNotEmpty()) {
            noteTimingOffsetsMs.average().roundToInt()
        } else 0
        val bias = when {
            avgOffset <= -12 -> "slightly_early"
            avgOffset >= 12 -> "slightly_late"
            else -> "on_time"
        }
        val weak = transitionStats.values
            .filter { it.missed > 0 }
            .sortedByDescending { it.missed.toFloat() / it.total.coerceAtLeast(1) }
            .take(3)
            .map { "${it.label} (misset ${it.missed}/${it.total})" }

        val worstPitch = pitchCentsAccumulator.entries
            .map { (str, values) -> str to values.average().toFloat() }
            .maxByOrNull { abs(it.second) }

        val pitchNote = if (worstPitch != null && abs(worstPitch.second) >= 9f) {
            val stringName = when (worstPitch.first) {
                6 -> "E-streng (tyk)"
                5 -> "A-streng"
                4 -> "D-streng"
                3 -> "G-streng"
                2 -> "B-streng"
                else -> "e-streng (tynd)"
            }
            val dir = if (worstPitch.second > 0) "høj" else "lav"
            "$stringName en smule $dir (${PitchMath.formatSignedCents(worstPitch.second)} cents)"
        } else ""

        return PracticeSessionRecord(
            exerciseId = exercise.id,
            exerciseTitle = exercise.title,
            timestampMs = System.currentTimeMillis(),
            durationSec = durationSec,
            startBpm = startBpm,
            achievedBpm = achievedBpm,
            targetBpm = exercise.targetBpm,
            accuracyPct = currentAccuracyPct(),
            avgTimingMs = avgOffset,
            timingBias = bias,
            bestStreak = bestStreak,
            weakTransitions = weak,
            pitchNote = pitchNote,
            isNewRecord = false
        )
    }

    private fun formatNode(note: NoteEvent): String {
        if (!note.label.isNullOrBlank()) return note.label
        val strLabel = when (note.stringNumber) {
            6 -> "E"
            5 -> "A"
            4 -> "D"
            3 -> "G"
            2 -> "B"
            else -> "e"
        }
        return "$strLabel:${note.fret}"
    }
}
