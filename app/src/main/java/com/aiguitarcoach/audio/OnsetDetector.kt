package com.aiguitarcoach.audio

class OnsetDetector(
    private val ratioThreshold: Float = 2.0f,
    private val minRmsFloor: Float = 0.015f,
    private val cooldownNs: Long = 95_000_000L
) {
    private var previousRms = 0f
    private var lastOnsetNs = 0L

    fun process(rms: Float, nowNs: Long): Boolean {
        val rising = rms > minRmsFloor && rms > previousRms * ratioThreshold
        val cooledDown = (nowNs - lastOnsetNs) >= cooldownNs
        previousRms = previousRms * 0.65f + rms * 0.35f
        return if (rising && cooledDown) {
            lastOnsetNs = nowNs
            true
        } else {
            false
        }
    }

    fun reset() {
        previousRms = 0f
        lastOnsetNs = 0L
    }
}
