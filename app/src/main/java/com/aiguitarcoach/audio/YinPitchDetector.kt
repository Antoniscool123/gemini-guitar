package com.aiguitarcoach.audio

import kotlin.math.abs

class YinPitchDetector(
    private val sampleRate: Int = 44100,
    private val bufferSize: Int = 2048,
    private val threshold: Float = 0.14f,
    private val minFreqHz: Float = 70f,
    private val maxFreqHz: Float = 1400f
) {
    private val maxTau = (bufferSize / 2).coerceAtMost((sampleRate / minFreqHz).toInt())
    private val minTau = (sampleRate / maxFreqHz).toInt().coerceAtLeast(2)
    private val yinBuffer = FloatArray(maxTau + 2)

    private val recentPitches = FloatArray(3)
    private var historyCount = 0
    private var historyIndex = 0

    data class Result(val frequencyHz: Float, val confidence: Float)

    fun resetSmoothing() {
        historyCount = 0
        historyIndex = 0
        recentPitches.fill(0f)
    }

    fun detect(samples: FloatArray, length: Int = samples.size): Result {
        val usable = length.coerceAtMost(samples.size)
        val effectiveHalf = (usable / 2).coerceAtMost(maxTau)
        if (effectiveHalf <= minTau + 2) return Result(0f, 0f)

        yinBuffer[0] = 0f
        for (tau in 1..effectiveHalf) {
            var sum = 0f
            val limit = usable - effectiveHalf
            var i = 0
            while (i < limit) {
                val delta = samples[i] - samples[i + tau]
                sum += delta * delta
                i++
            }
            yinBuffer[tau] = sum
        }

        var runningSum = 0f
        yinBuffer[0] = 1f
        for (tau in 1..effectiveHalf) {
            runningSum += yinBuffer[tau]
            yinBuffer[tau] = if (runningSum > 1e-9f) {
                yinBuffer[tau] * tau / runningSum
            } else {
                1f
            }
        }

        var tauEstimate = -1
        var tau = minTau
        while (tau < effectiveHalf) {
            if (yinBuffer[tau] < threshold) {
                while (tau + 1 < effectiveHalf && yinBuffer[tau + 1] < yinBuffer[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        if (tauEstimate == -1) {
            var minVal = Float.MAX_VALUE
            var bestTau = -1
            for (t in minTau until effectiveHalf) {
                if (yinBuffer[t] < minVal) {
                    minVal = yinBuffer[t]
                    bestTau = t
                }
            }
            if (bestTau == -1 || minVal > 0.35f) {
                return Result(0f, 0f)
            }
            tauEstimate = bestTau
        }

        val betterTau: Float = if (tauEstimate > 0 && tauEstimate + 1 < effectiveHalf) {
            val s0 = yinBuffer[tauEstimate - 1]
            val s1 = yinBuffer[tauEstimate]
            val s2 = yinBuffer[tauEstimate + 1]
            val denom = 2f * (2f * s1 - s2 - s0)
            if (abs(denom) > 1e-9f) {
                tauEstimate + (s2 - s0) / denom
            } else {
                tauEstimate.toFloat()
            }
        } else {
            tauEstimate.toFloat()
        }

        val freq = if (betterTau > 0f) sampleRate.toFloat() / betterTau else 0f
        val confidence = (1f - yinBuffer[tauEstimate]).coerceIn(0f, 1f)
        if (freq < minFreqHz || freq > maxFreqHz) {
            return Result(0f, 0f)
        }

        return Result(smooth(freq), confidence)
    }

    private fun smooth(freq: Float): Float {
        recentPitches[historyIndex] = freq
        historyIndex = (historyIndex + 1) % recentPitches.size
        if (historyCount < recentPitches.size) historyCount++
        if (historyCount < 3) return freq

        val a = recentPitches[0]
        val b = recentPitches[1]
        val c = recentPitches[2]
        return when {
            (a in b..c) || (a in c..b) -> a
            (b in a..c) || (b in c..a) -> b
            else -> c
        }
    }
}
