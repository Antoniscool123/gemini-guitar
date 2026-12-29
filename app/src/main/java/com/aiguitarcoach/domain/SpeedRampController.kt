package com.aiguitarcoach.domain

data class SpeedRampDecision(
    val nextBpm: Int,
    val increased: Boolean,
    val consecutiveGoodRuns: Int,
    val suggestSlowDown: Boolean
)

class SpeedRampController(
    private val stepBpm: Int = 5,
    private val accuracyThresholdPct: Int = 85,
    private val requiredCleanRuns: Int = 2,
    private val slowDownThresholdPct: Int = 60,
    private val minBpm: Int = 40,
    private val maxBpm: Int = 240
) {
    var consecutiveGoodRuns: Int = 0
        private set

    fun computeStartBpm(targetBpm: Int, startPercent: Int): Int {
        val clampedPct = startPercent.coerceIn(30, 100)
        return ((targetBpm * clampedPct) / 100.0).toInt().coerceIn(minBpm, targetBpm.coerceAtLeast(minBpm))
    }

    fun reset() {
        consecutiveGoodRuns = 0
    }

    fun onRunCompleted(currentBpm: Int, targetBpm: Int, accuracyPct: Int): SpeedRampDecision {
        return when {
            accuracyPct >= accuracyThresholdPct -> {
                consecutiveGoodRuns++
                if (consecutiveGoodRuns >= requiredCleanRuns && currentBpm < targetBpm) {
                    val next = (currentBpm + stepBpm).coerceAtMost(targetBpm.coerceAtMost(maxBpm))
                    consecutiveGoodRuns = 0
                    SpeedRampDecision(
                        nextBpm = next,
                        increased = next > currentBpm,
                        consecutiveGoodRuns = 0,
                        suggestSlowDown = false
                    )
                } else {
                    SpeedRampDecision(
                        nextBpm = currentBpm,
                        increased = false,
                        consecutiveGoodRuns = consecutiveGoodRuns,
                        suggestSlowDown = false
                    )
                }
            }
            accuracyPct < slowDownThresholdPct -> {
                consecutiveGoodRuns = 0
                SpeedRampDecision(
                    nextBpm = currentBpm,
                    increased = false,
                    consecutiveGoodRuns = 0,
                    suggestSlowDown = true
                )
            }
            else -> {
                consecutiveGoodRuns = 0
                SpeedRampDecision(
                    nextBpm = currentBpm,
                    increased = false,
                    consecutiveGoodRuns = 0,
                    suggestSlowDown = false
                )
            }
        }
    }
}
