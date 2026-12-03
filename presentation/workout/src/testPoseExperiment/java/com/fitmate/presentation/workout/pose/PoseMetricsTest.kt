package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PoseMetricsTest {
    @Test
    fun reportsMeasuredRatesMeanAndNearestRankP95() {
        val metrics = PoseMetrics()
        metrics.start(0)
        (1..20).forEach { index ->
            val token = metrics.onReceive(index * 30_000_000L)
            metrics.onComplete(token, index * 1_000_000L, index <= 10)
        }
        metrics.onReceive(700_000_000)
        metrics.stop(1_000_000_000)
        val result = metrics.snapshot(5_000_000_000)
        assertEquals(21.0, result.receivedFps!!, 0.001)
        assertEquals(20.0, result.completedFps!!, 0.001)
        assertEquals(10.0, result.validFps!!, 0.001)
        assertEquals(10.5, result.meanMillis!!, 0.001)
        assertEquals(19.0, result.p95Millis!!, 0.001)
    }

    @Test
    fun oldCallbacksDoNotEnterNewOrStoppedMeasurement() {
        val metrics = PoseMetrics()
        metrics.start(0)
        val stale = metrics.onReceive(1)
        metrics.start(2)
        metrics.onComplete(stale, 1, true)
        val interrupted = metrics.onReceive(3)
        metrics.stop(4)
        metrics.onComplete(interrupted, 1, true)
        assertNull(metrics.snapshot(5).meanMillis)
        metrics.reset()
        assertNull(metrics.snapshot(6).receivedFps)
    }
}
