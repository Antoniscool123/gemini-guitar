package com.aiguitarcoach

import com.aiguitarcoach.domain.SpeedRampController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedRampControllerTest {

    @Test
    fun computesStartBpmAtSixtyPercentOfTarget() {
        val controller = SpeedRampController()
        assertEquals(72, controller.computeStartBpm(targetBpm = 120, startPercent = 60))
    }

    @Test
    fun rampsUpOnlyAfterTwoConsecutiveCleanRuns() {
        val controller = SpeedRampController(stepBpm = 5, accuracyThresholdPct = 85, requiredCleanRuns = 2)
        val first = controller.onRunCompleted(currentBpm = 80, targetBpm = 120, accuracyPct = 88)
        assertFalse(first.increased)
        assertEquals(80, first.nextBpm)
        assertEquals(1, first.consecutiveGoodRuns)

        val second = controller.onRunCompleted(currentBpm = 80, targetBpm = 120, accuracyPct = 90)
        assertTrue(second.increased)
        assertEquals(85, second.nextBpm)
    }

    @Test
    fun suggestsSlowDownWhenAccuracyBelowSixty() {
        val controller = SpeedRampController()
        val decision = controller.onRunCompleted(currentBpm = 100, targetBpm = 120, accuracyPct = 52)
        assertTrue(decision.suggestSlowDown)
        assertFalse(decision.increased)
    }
}
