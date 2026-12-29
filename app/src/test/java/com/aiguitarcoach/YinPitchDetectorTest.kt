package com.aiguitarcoach

import com.aiguitarcoach.audio.YinPitchDetector
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class YinPitchDetectorTest {

    private fun sineWave(freqHz: Float, sampleRate: Int = 44100, length: Int = 2048): FloatArray =
        FloatArray(length) { i ->
            (0.8 * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }

    @Test
    fun detectsOpenGuitarStringsWithinOnePercent() {
        val sampleRate = 44100
        val targets = listOf(82.41f, 110.0f, 146.83f, 196.0f, 246.94f, 329.63f, 659.25f)
        val detector = YinPitchDetector(sampleRate = sampleRate, bufferSize = 2048)

        for (target in targets) {
            detector.resetSmoothing()
            val signal = sineWave(target, sampleRate, 2048)
            val result = detector.detect(signal)
            val errPct = abs(result.frequencyHz - target) / target * 100f
            assertTrue(
                "Expected ~$target Hz but got ${result.frequencyHz} Hz (err=$errPct%)",
                errPct < 1.0f && result.confidence > 0.7f
            )
        }
    }

    @Test
    fun silenceReturnsZeroFrequency() {
        val detector = YinPitchDetector()
        val result = detector.detect(FloatArray(2048))
        assertTrue(result.frequencyHz == 0f)
    }
}
