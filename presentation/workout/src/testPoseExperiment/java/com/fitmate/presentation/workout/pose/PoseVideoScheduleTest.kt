package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseVideoScheduleTest {
    @Test
    fun videoWindowsUseRelativePresentationTime() {
        val schedule = PoseVideoSchedule(warmupSeconds = 2, measurementSeconds = 3)
        assertEquals(0L, schedule.positionUs(900_000))
        assertTrue(schedule.isWarmup(schedule.positionUs(2_899_999)))
        assertFalse(schedule.isWarmup(schedule.positionUs(2_900_000)))
        assertFalse(schedule.isFinished(schedule.positionUs(5_899_999)))
        assertTrue(schedule.isFinished(schedule.positionUs(5_900_000)))
    }

    @Test
    fun duplicateAndRegressivePtsDoNotReverseTime() {
        val schedule = PoseVideoSchedule(warmupSeconds = 0, measurementSeconds = 0)
        val pts = listOf(900L, 1_000L, 1_000L, 800L, 41_000L)
        val positions = pts.map(schedule::positionUs)
        assertEquals(listOf(0L, 100L, 100L, 100L, 40_100L), positions)
        assertEquals(listOf(0L, 1L, 2L, 3L, 40L), positions.map(schedule::sdkMillis))
        assertFalse(schedule.isFinished(Long.MAX_VALUE - 1))
    }

    @Test
    fun realtimeDropBudgetUsesOneNominalFrame() {
        val schedule = PoseVideoSchedule(0, 0)
        assertFalse(schedule.isLate(40_000_000, 25f))
        assertTrue(schedule.isLate(40_000_001, 25f))
        assertFalse(schedule.isLate(33_333_333, null))
        assertTrue(schedule.isLate(33_333_334, null))
    }
}
