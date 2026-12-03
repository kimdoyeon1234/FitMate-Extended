package com.fitmate.presentation.workout.pose

import org.junit.Assert.*
import org.junit.Test

class PoseTimingTest {
    @Test
    fun timingPairsUseOneFrameAndIgnoreMissingAndDuplicateMarks() {
        val metrics = PoseMetrics()
        metrics.start(0)
        val token = checkNotNull(metrics.onReceive(1, 640, 480))
        val timing = PoseTiming(PoseFrameKey(1, 1), token, 1)
        timing.mark(PoseMark.COPIED, 2_000_001)
        timing.mark(PoseMark.ADAPTER_DONE, 12_000_001)
        metrics.onComplete(token, 12_000_000, true, timing, leftUsable = true)
        metrics.onComplete(token, 12_000_000, true, timing)
        timing.mark(PoseMark.APPLIED, 15_000_001)
        assertTrue(timing.mark(PoseMark.DRAWN, 19_000_001))
        assertFalse(timing.mark(PoseMark.DRAWN, 25_000_001))
        metrics.record(timing)
        val result = metrics.snapshot(1_000_000_000)
        assertEquals(1L, result.completed)
        assertEquals(1L, result.left)
        assertEquals("640 × 480", result.resolution)
        assertEquals(2.0, result.phases.getValue(PoseMark.COPIED).mean, 0.001)
        assertEquals(4.0, result.phases.getValue(PoseMark.DRAWN).p95, 0.001)
        assertFalse(PoseMark.TASK_DONE in result.phases)
    }

    @Test
    fun incompleteOldFrameIsDiscardedAndCannotEnterNewMeasurement() {
        val metrics = PoseMetrics()
        metrics.start(0)
        val old = checkNotNull(metrics.onReceive(1))
        val timing = PoseTiming(PoseFrameKey(1, 1), old, 1)
        metrics.event(old, PoseEvent.TIMEOUT)
        metrics.stop(2)
        metrics.reset()
        metrics.start(3)
        val current = checkNotNull(metrics.onReceive(4))
        assertNotEquals(old, current)
        assertNotEquals(timing.key, PoseFrameKey(2, 1))
        metrics.discard(old, timing)
        metrics.discard(old, timing)
        metrics.onComplete(old, 20, true, timing)
        val result = metrics.snapshot(30)
        assertEquals(0L, result.completed)
        assertEquals(1L, result.events[PoseEvent.STALE])
        assertEquals(0L, result.events[PoseEvent.TIMEOUT])
    }

    @Test
    fun histogramKeepsMeanAndBoundsPercentileStorage() {
        val histogram = LatencyHistogram()
        listOf(1L, 3L, 7L, 10_001L).forEach { histogram.add(it * 1_000_000) }
        val result = checkNotNull(histogram.snapshot())
        assertEquals(2503.0, result.mean, 0.001)
        assertEquals(5.0, result.median, 0.001)
        assertEquals(10_000.0, result.p95, 0.001)
    }
}
