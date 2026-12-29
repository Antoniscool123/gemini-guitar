package com.aiguitarcoach.domain

import com.aiguitarcoach.data.TuningPreset
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

data class PitchInfo(
    val frequencyHz: Float,
    val midiNote: Int,
    val noteName: String,
    val noteNameWithOctave: String,
    val centsOffset: Float
)

object PitchMath {
    private val NOTE_NAMES = arrayOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )

    fun frequencyToPitchInfo(freqHz: Float, referenceHz: Float = 440f): PitchInfo? {
        if (freqHz <= 0f || !freqHz.isFinite() || referenceHz <= 0f) return null
        val midiFloat = 69.0 + 12.0 * log2(freqHz.toDouble() / referenceHz.toDouble())
        val midiNearest = midiFloat.roundToInt()
        if (midiNearest !in 24..108) return null
        val cents = ((midiFloat - midiNearest) * 100.0).toFloat()
        val pc = ((midiNearest % 12) + 12) % 12
        val octave = (midiNearest / 12) - 1
        val name = NOTE_NAMES[pc]
        return PitchInfo(
            frequencyHz = freqHz,
            midiNote = midiNearest,
            noteName = name,
            noteNameWithOctave = "$name$octave",
            centsOffset = cents
        )
    }

    fun midiToFrequency(midi: Int, referenceHz: Float = 440f): Float =
        (referenceHz * 2.0.pow((midi - 69) / 12.0)).toFloat()

    fun expectedMidiForNote(tuning: TuningPreset, stringNumber: Int, fret: Int): Int {
        val idx = (6 - stringNumber).coerceIn(0, 5)
        return tuning.stringMidi[idx] + fret.coerceAtLeast(0)
    }

    fun closestStringIndex(freqHz: Float, tuning: TuningPreset, referenceHz: Float = 440f): Int {
        var bestIdx = 0
        var bestDist = Float.MAX_VALUE
        for (i in tuning.stringMidi.indices) {
            val targetFreq = midiToFrequency(tuning.stringMidi[i], referenceHz)
            val dist = abs(12.0 * log2((freqHz / targetFreq).toDouble())).toFloat()
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    fun centsBetween(freqHz: Float, targetMidi: Int, referenceHz: Float = 440f): Float {
        val targetFreq = midiToFrequency(targetMidi, referenceHz)
        if (freqHz <= 0f || targetFreq <= 0f) return 0f
        return (1200.0 * log2((freqHz / targetFreq).toDouble())).toFloat()
    }

    fun midiToNoteName(midi: Int): String {
        val pc = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        return "${NOTE_NAMES[pc]}$octave"
    }

    fun formatSignedCents(cents: Float): String {
        val rounded = cents.roundToInt()
        return if (rounded > 0) "+$rounded" else "$rounded"
    }
}
