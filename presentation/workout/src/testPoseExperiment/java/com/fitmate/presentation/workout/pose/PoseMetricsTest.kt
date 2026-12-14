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
    fun requiredJointGateCountsEitherSideOnceAndTracksConsecutiveMissingResults() {
        val metrics = PoseMetrics(trackRequiredJoints = true)
        metrics.start(0)
        val samples = listOf(true to true, false to false, false to false, true to false)
        samples.forEachIndexed { index, (left, right) ->
            val now = (index + 1) * 100_000_000L
            metrics.onComplete(
                metrics.onReceive(now), 1L, true,
                leftUsable = left, rightUsable = right, completedAt = now
            )
        }
        val gate = checkNotNull(metrics.snapshot(500_000_000).requiredJoints)
        assertEquals(2L, gate.valid)
        assertEquals(2L, gate.invalid)
        assertEquals(2L, gate.longestLoss)
        assertEquals(100.0, gate.longestLossMillis, 0.001)
        metrics.start(600_000_000)
        assertEquals(0L, metrics.snapshot(700_000_000).requiredJoints?.normal ?: -1L)
        assertNull(PoseMetrics().snapshot(0).requiredJoints)
    }

    @Test
    fun recordsPairedCameraSpansOnceAndSkipsUnknownSensorClock() {
        val metrics = PoseMetrics()
        metrics.start(0)
        val ms = 1_000_000L
        listOf(20L, null).forEachIndexed { index, sensorDelay ->
            val received = (index + 1) * 100 * ms
            val token = checkNotNull(metrics.onReceive(received, sensorTimestamp = received - 20 * ms))
            val frame = PoseTiming(PoseFrameKey(1, index.toLong()), token, received, sensorDelay?.times(ms))
            frame.mark(PoseMark.COPIED, received + 4 * ms)
            frame.mark(PoseMark.ROTATED, received + 30 * ms)
            frame.mark(PoseMark.ADAPTER_DONE, received + 50 * ms)
            assertEquals(26 * ms, frame.elapsed(PoseMark.COPIED, PoseMark.ROTATED) ?: -1)
            metrics.onComplete(token, 50 * ms, true, frame, completedAt = received + 50 * ms)
            frame.mark(PoseMark.DRAWN, received + 70 * ms)
            metrics.record(frame)
            metrics.record(frame)
            metrics.cameraSpan(token, CameraPoseSpan.GATE_HELD, 55 * ms, received + 55 * ms)
            metrics.cameraSpan(token, CameraPoseSpan.GATE_IDLE, 110 * ms, received)
        }
        metrics.stop(300 * ms)
        metrics.cameraSpan(metrics.onReceive(301 * ms), CameraPoseSpan.GATE_HELD, ms, 301 * ms)
        val spans = metrics.snapshot(300 * ms).cameraSpans
        assertEquals(2L, spans.getValue(CameraPoseSpan.CALLBACK_TO_UPRIGHT).count)
        assertEquals(2L, spans.getValue(CameraPoseSpan.CALLBACK_TO_FIRST_DRAW).count)
        assertEquals(70.0, spans.getValue(CameraPoseSpan.CALLBACK_TO_FIRST_DRAW).latency.p95, 0.001)
        assertEquals(1L, spans.getValue(CameraPoseSpan.SENSOR_TO_FIRST_DRAW).count)
        assertEquals(90.0, spans.getValue(CameraPoseSpan.SENSOR_TO_FIRST_DRAW).latency.p95, 0.001)
        assertEquals(2L, spans.getValue(CameraPoseSpan.GATE_HELD).count)
        assertEquals(1L, spans.getValue(CameraPoseSpan.GATE_IDLE).count)
        assertEquals(100.0, spans.getValue(CameraPoseSpan.SENSOR_DELIVERED_INTERVAL).latency.mean, 0.001)
        assertEquals(20.0, spans.getValue(CameraPoseSpan.RESULT_TO_FIRST_DRAW).latency.p95, 0.001)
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
