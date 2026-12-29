package com.aiguitarcoach.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class ChordEstimate(
    val name: String,
    val confidence: Float
)

class ChordMatcher(private val sampleRate: Int = 44100) {
    private val chroma = FloatArray(12)
    private val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    private val templates: List<Pair<String, IntArray>> = buildList {
        for (root in 0 until 12) {
            add("${noteNames[root]}5" to intArrayOf(root, (root + 7) % 12))
        }
        add("Em" to intArrayOf(4, 7, 11))
        add("Am" to intArrayOf(9, 0, 4))
        add("Dm" to intArrayOf(2, 5, 9))
        add("E" to intArrayOf(4, 8, 11))
        add("A" to intArrayOf(9, 1, 4))
        add("D" to intArrayOf(2, 6, 9))
        add("G" to intArrayOf(7, 11, 2))
        add("C" to intArrayOf(0, 4, 7))
    }

    private val targetMidi = (40..76).toList()

    fun detect(samples: FloatArray, length: Int = samples.size): ChordEstimate? {
        if (length < 512) return null
        chroma.fill(0f)

        var totalEnergy = 0f
        for (midi in targetMidi) {
            val freq = (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
            val energy = goertzelPower(samples, length, freq)
            val pc = ((midi % 12) + 12) % 12
            chroma[pc] += energy
            totalEnergy += energy
        }

        if (totalEnergy <= 1e-6f) return null
        var maxVal = 0f
        for (i in 0 until 12) {
            chroma[i] /= totalEnergy
            if (chroma[i] > maxVal) maxVal = chroma[i]
        }
        if (maxVal < 0.16f) return ChordEstimate("Uklar", 0.15f)

        var bestName = ""
        var bestScore = 0f
        var secondScore = 0f

        for ((name, pcs) in templates) {
            var matched = 0f
            for (pc in pcs) {
                matched += chroma[pc]
            }
            val penalty = (1f - matched) * 0.45f
            val score = (matched / (matched + penalty + 0.05f)).coerceIn(0f, 1f)
            val adjusted = if (pcs.size == 2) score * 0.96f else score
            if (adjusted > bestScore) {
                secondScore = bestScore
                bestScore = adjusted
                bestName = name
            } else if (adjusted > secondScore) {
                secondScore = adjusted
            }
        }

        val margin = (bestScore - secondScore).coerceAtLeast(0f)
        val honestConfidence = (bestScore * 0.7f + margin * 1.4f).coerceIn(0f, 0.98f)
        return ChordEstimate(bestName, honestConfidence)
    }

    private fun goertzelPower(samples: FloatArray, length: Int, freq: Float): Float {
        val omega = (2.0 * PI * freq / sampleRate).toFloat()
        val coeff = 2f * cos(omega)
        var sPrev = 0f
        var sPrev2 = 0f
        var i = 0
        while (i < length) {
            val s = samples[i] + coeff * sPrev - sPrev2
            sPrev2 = sPrev
            sPrev = s
            i++
        }
        val real = sPrev - sPrev2 * cos(omega)
        val imag = sPrev2 * sin(omega)
        return sqrt((real * real + imag * imag).coerceAtLeast(0f))
    }
}
