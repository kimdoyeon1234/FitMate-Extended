package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseBenchmarkTest {
    @Test
    fun countdownRoundsUpAndExpiresAtDeadline() {
        val window = BenchmarkWindow(1_000_000_000, BENCHMARK_WARMUP_SECONDS)
        assertEquals(10, window.remaining(1_000_000_000))
        assertEquals(1, window.remaining(window.end - 1))
        assertEquals(0, window.remaining(window.end))
        assertEquals(0, window.remaining(window.end + 1))
    }

    @Test
    fun firstNormalResultIsLatchedAndOlderResultsAreIgnored() {
        val marker = BenchmarkFirstFrame(100L)
        marker.accept(99L)
        assertEquals(0L, marker.time.get())
        marker.accept(101L)
        marker.accept(102L)
        assertEquals(101L, marker.time.get())
    }

    @Test
    fun cpuPercentUsesOneCoreAndSeparateWallInterval() {
        assertEquals(150.0, processCpuPercent(100, 250, 100_000_000)!!, 0.001)
        assertNull(processCpuPercent(200, 100, 10))
        assertNull(processCpuPercent(100, 100, 0))
    }

    @Test
    fun windowRejectsWarmupAndLateResultsAndCapturesSdkSeparately() {
        val metrics = PoseMetrics()
        val start = 1_000_000_000L
        val end = 2_000_000_000L
        metrics.start(start, end, trackStability = true)
        assertNull(metrics.onReceive(start - 1, 640, 480))
        val token = checkNotNull(metrics.onReceive(start, 640, 480))
        metrics.onComplete(token, 20_000_000, true, completedAt = start + 20_000_000, sdkNanos = 8_000_000)
        assertNull(metrics.onReceive(end, 640, 480))
        metrics.onComplete(token, 70_000_000, true, completedAt = end, sdkNanos = 60_000_000)
        metrics.stop(end + 10)
        val result = metrics.snapshot(end + 20)
        assertEquals(1.0, result.elapsed, 0.0001)
        assertEquals(1L, result.received)
        assertEquals(1L, result.completed)
        assertEquals(20.0, result.totalLatency!!.mean, 0.001)
        assertEquals(8.0, result.sdkLatency!!.p99, 0.001)
    }

    @Test
    fun recordsTransientResolutionChangeAndResetsOnNextRun() {
        val metrics = PoseMetrics()
        metrics.onReceive(1, 640, 480)
        metrics.start(2, 20, trackStability = true)
        metrics.onReceive(3, 320, 240)
        metrics.onReceive(4, 640, 480)
        assertTrue(metrics.snapshot(5).resolutionChanged)
        metrics.start(6, 20, trackStability = true)
        assertFalse(metrics.snapshot(7).resolutionChanged)
    }

    @Test
    fun stabilityUsesSuccessiveValidPairsAndNormalizesByDiagonal() {
        val stability = JointStability()
        fun joint(x: Float) = PoseLandmark(11, x, 0f, LandmarkSource.MlKit(0f, 1f))
        stability.add(listOf(joint(0f)), 3, 4)
        stability.add(listOf(joint(1f)), 3, 4)
        stability.add(emptyList(), 3, 4)
        stability.add(listOf(joint(2f)), 3, 4)
        stability.add(listOf(joint(2f)), 6, 8)
        assertEquals(1L, stability.pairs)
        assertEquals(20.0, stability.rmsPercent()!!, 0.001)
        stability.reset()
        assertNull(stability.rmsPercent())
    }

    @Test
    fun p99CapturesTailPastP95() {
        val histogram = LatencyHistogram()
        repeat(98) { histogram.add(1_000_000) }
        repeat(2) { histogram.add(9_000_000) }
        val result = checkNotNull(histogram.snapshot())
        assertEquals(1.0, result.p95, 0.001)
        assertEquals(9.0, result.p99, 0.001)
    }
}
