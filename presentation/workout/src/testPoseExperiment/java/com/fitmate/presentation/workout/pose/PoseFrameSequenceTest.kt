package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseFrameSequenceTest {
    @Test
    fun preservesRawPtsFactAcrossFramesWithOmissionsOrRepeatedPts() {
        val sequence = PoseFrameSequence()
        sequence.record(1, 100)
        sequence.record(3, 100)
        assertTrue(sequence.monotonicPts)
        sequence.record(4, 99)
        assertFalse(sequence.monotonicPts)
        sequence.record(8, 110)
        assertFalse(sequence.monotonicPts)
        assertEquals(4L, sequence.count)
    }

    @Test
    fun largerCameraModelsReceiveEnoughInitializationTime() {
        assertEquals(10_000L, PoseModel.MEDIAPIPE_LITE.cameraInitializationLimitMs)
        assertEquals(10_000L, PoseModel.ML_KIT_ACCURATE.cameraInitializationLimitMs)
        assertEquals(30_000L, PoseModel.MEDIAPIPE_FULL.cameraInitializationLimitMs)
        val heavy = PoseEngineTrace(0L, PoseModel.MEDIAPIPE_HEAVY.cameraInitializationLimitMs)
        heavy.submitted(1_000L)
        assertFalse(heavy.times.initializationExpired(60_000_000_999L))
        assertTrue(heavy.times.initializationExpired(60_000_001_000L))
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsRepeatedFrameId() {
        val sequence = PoseFrameSequence()
        sequence.record(1, 100)
        sequence.record(1, 101)
    }
}
