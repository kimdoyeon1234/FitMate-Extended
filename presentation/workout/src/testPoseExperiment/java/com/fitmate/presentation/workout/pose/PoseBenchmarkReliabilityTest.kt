package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseBenchmarkReliabilityTest {
    @Test
    fun initializationTimeoutIncludesQueueButCreationDurationDoesNot() {
        val clock = PoseEngineTrace(1_000_000L)
        assertEquals(PoseEnginePhase.WAITING, clock.times.phase)
        clock.submitted(2_000_000L)
        clock.workerStarted(3_002_000_000L)
        clock.sdkCreateStarted(4_002_000_000L)
        assertEquals(PoseEnginePhase.INITIALIZING, clock.times.phase)
        assertFalse(clock.times.initializationExpired(10_001_999_999L))
        assertTrue(clock.times.initializationExpired(10_002_000_000L))
        clock.sdkCreated(9_002_000_000L)
        assertFalse(clock.times.initializationExpired(10_003_000_000L))
        assertEquals(3_000.0, clock.times.queueMillis!!, 0.001)
        assertEquals(5_000.0, clock.times.initializationMillis!!, 0.001)
    }

    @Test
    fun bothButtonsCanUseSdkReadinessWithoutEquatingEmptyReturnAndValidPose() {
        val clock = PoseEngineTrace(1)
        assertFalse(clock.times.phase.ready)
        clock.submitted(2)
        assertFalse(clock.times.phase.ready)
        clock.sdkCreated(3)
        assertTrue(clock.times.phase.ready)
        clock.sdkCall(4)
        clock.normalReturn(5)
        assertEquals(PoseEnginePhase.FIRST_RETURN, clock.times.phase)
        clock.validReturn(8)
        clock.normalReturn(9)
        clock.validReturn(10)
        assertEquals(PoseEnginePhase.FIRST_VALID, clock.times.phase)
        assertEquals(8L, clock.times.firstValid)
        assertFalse(PoseEnginePhase.TIMED_OUT.ready)
        assertFalse(PoseEnginePhase.FAILED.ready)
    }

    @Test
    fun warmupPoliciesSeparateEmptyReturnsAndRetainLostPoseSamples() {
        val fixed = BenchmarkRoundSignal(1, WarmupPolicy.FIXED_AFTER_RETURN, false)
        val valid = BenchmarkRoundSignal(1, WarmupPolicy.AFTER_VALID_POSE, false)
        fixed.accept(2, PoseDetection.EMPTY)
        valid.accept(2, PoseDetection.EMPTY)
        assertEquals(2L, fixed.start)
        assertEquals(0L, valid.start)
        valid.accept(3, PoseDetection.ALL_INVALID)
        valid.accept(4, PoseDetection.VALID, mapFailed = true)
        valid.accept(1_000_000_004L, PoseDetection.EMPTY)
        valid.accept(2_000_000_004L, PoseDetection.EMPTY)
        valid.accept(10_000_000_004L, PoseDetection.VALID)
        val result = valid.snapshot()
        assertEquals(4L, valid.start)
        assertEquals(2L, result.waiting.normal)
        assertEquals(1L, result.waiting.invalid)
        assertEquals(3L, result.warmup.normal)
        assertEquals(1L, result.warmup.valid)
        assertEquals(1L, result.warmup.mapFailures)
        assertEquals(2L, result.warmup.longestEmpty)
        assertEquals(1_000.0, result.warmup.longestLossMillis, 0.001)
    }

    @Test
    fun lateValidResultCannotStartAnExpiredRound() {
        val gate = BenchmarkRoundSignal(100, WarmupPolicy.AFTER_VALID_POSE, false)
        gate.accept(200, PoseDetection.EMPTY)
        gate.accept(100L + POSE_WARMUP_WAIT_SECONDS * 1_000_000_000L, PoseDetection.VALID)
        assertEquals(0L, gate.start)
        assertEquals(1L, gate.snapshot().waiting.empty)
    }

    @Test
    fun requiredRunCountsAndUnexecutedRoundsAreExplicit() {
        val single = BenchmarkOptions(1)
        val repeated = BenchmarkOptions(5, reuse = EngineReuse.RECREATE)
        assertTrue(single.remainingAfter(1).isEmpty())
        assertEquals(listOf(3, 4, 5), repeated.remainingAfter(2))
        assertFalse(single.recreateBeforeRound(cameraOnly = false))
        assertFalse(repeated.recreateBeforeRound(cameraOnly = true))
        assertTrue(repeated.recreateBeforeRound(cameraOnly = false))
    }

    @Test
    fun finalizationCanClaimEachAttemptOnlyOnce() {
        val active = ActiveAttempt<String>()
        active.begin("manual")
        assertEquals("manual", active.take())
        assertEquals(null, active.take())
        active.begin("automatic")
        assertEquals("automatic", active.take())
        assertEquals(null, active.take())
    }

    @Test
    fun archiveKeepsV1FieldsAndExportsSelectedV2Failure() {
        val legacy = """{"schema_version":1,"experiment_id":"a","status":"success"}"""
        val failed = """{"schemaVersion":2,"experiment_id":"b","status":"failed","reason":"timeout"}"""
        val rows = listOf(ArchiveEntry("a", legacy), ArchiveEntry("b", failed))
        val all = encodePoseArchive(rows, null)
        assertTrue(all.contains(legacy))
        assertTrue(all.contains(failed))
        val selected = encodePoseArchive(rows, setOf("b"))
        assertFalse(selected.contains(legacy))
        assertTrue(selected.contains(failed))
    }
}
