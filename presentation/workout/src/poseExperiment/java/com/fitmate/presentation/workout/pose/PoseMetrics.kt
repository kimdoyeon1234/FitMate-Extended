package com.fitmate.presentation.workout.pose

internal data class PoseMetricsSnapshot(
    val receivedFps: Double?,
    val completedFps: Double?,
    val validFps: Double?,
    val meanMillis: Double?,
    val p95Millis: Double?,
    val elapsed: Double,
    val received: Long,
    val completed: Long,
    val valid: Long,
    val events: Map<PoseEvent, Long>,
    val phases: Map<PoseMark, LatencyStats>,
    val left: Long,
    val right: Long,
    val resolution: String?,
    val totalLatency: LatencyStats?,
    val sdkLatency: LatencyStats?,
    val jointRmsPercent: Double?,
    val jointPairs: Long,
    val resolutionChanged: Boolean,
    val detection: DetectionSummary,
    val requiredJoints: DetectionSummary? = null,
    val cameraSpans: Map<CameraPoseSpan, CameraSpanSample> = emptyMap()
)

internal data class CameraSpanSample(val count: Long, val latency: LatencyStats)

internal class PoseMetrics(private val trackRequiredJoints: Boolean = false) {
    private var epoch = 0L
    private var startNanos: Long? = null
    private var stopNanos: Long? = null
    private var deadline: Long? = null
    private var stabilityEnabled = false
    private val stability = JointStability()
    private var detectionDiagnostics = DetectionDiagnostics()
    private var requiredJoints = newRequiredJointDiagnostics()
    private var sdk = LatencyHistogram()
    private var received = 0L
    private var completed = 0L
    private var valid = 0L
    private var left = 0L
    private var right = 0L
    private var previousSensorTimestamp: Long? = null
    private var lastWidth = 0
    private var lastHeight = 0
    private var resolutionChanged = false
    private var latency = LatencyHistogram()
    private val phases = mutableMapOf<PoseMark, LatencyHistogram>()
    private val cameraSpans = mutableMapOf<CameraPoseSpan, LatencyHistogram>()
    private val events = LongArray(PoseEvent.entries.size)

    @Synchronized
    fun start(now: Long, deadlineNanos: Long? = null, trackStability: Boolean = false) {
        reset()
        startNanos = now
        deadline = deadlineNanos
        stabilityEnabled = trackStability
    }

    @Synchronized
    fun stop(now: Long) {
        if (startNanos != null && stopNanos == null) stopNanos = minOf(now, deadline ?: now)
    }

    @Synchronized
    fun reset() {
        epoch++
        startNanos = null
        stopNanos = null
        deadline = null
        stabilityEnabled = false
        resolutionChanged = false
        stability.reset()
        detectionDiagnostics = DetectionDiagnostics()
        requiredJoints = newRequiredJointDiagnostics()
        sdk = LatencyHistogram()
        received = 0
        completed = 0
        valid = 0
        left = 0
        right = 0
        latency = LatencyHistogram()
        phases.clear()
        cameraSpans.clear()
        previousSensorTimestamp = null
        events.fill(0)
    }

    @Synchronized
    fun onReceive(now: Long, width: Int = 0, height: Int = 0, sensorTimestamp: Long? = null): Long? {
        if (stabilityEnabled && stopNanos == null && now < (deadline ?: Long.MAX_VALUE) &&
            width > 0 && lastWidth > 0 && (width != lastWidth || height != lastHeight)
        ) resolutionChanged = true
        lastWidth = width
        lastHeight = height
        val start = startNanos ?: return null
        if (stopNanos != null || now < start || now >= (deadline ?: Long.MAX_VALUE)) return null
        received++
        if (sensorTimestamp != null && sensorTimestamp > 0) {
            previousSensorTimestamp?.let { previous ->
                if (sensorTimestamp > previous) {
                    addCameraSpan(CameraPoseSpan.SENSOR_DELIVERED_INTERVAL, sensorTimestamp - previous)
                }
            }
            previousSensorTimestamp = sensorTimestamp
        }
        return epoch
    }

    @Synchronized
    fun event(token: Long?, event: PoseEvent) {
        if (token == epoch && stopNanos == null && (deadline == null || System.nanoTime() < deadline!!)) {
            events[event.ordinal]++
        }
    }

    @Synchronized
    fun clearResolution() {
        lastWidth = 0
        lastHeight = 0
    }

    @Synchronized
    fun onComplete(
        token: Long?, latencyNanos: Long, hasUsablePose: Boolean, timing: PoseTiming? = null,
        leftUsable: Boolean = false, rightUsable: Boolean = false,
        completedAt: Long = System.nanoTime(), sdkNanos: Long = -1,
        usable: List<PoseLandmark> = emptyList(), width: Int = 0, height: Int = 0,
        detection: PoseDetection = if (hasUsablePose) PoseDetection.VALID else PoseDetection.ALL_INVALID,
        mapFailed: Boolean = false
    ) {
        if (token != epoch || stopNanos != null || startNanos == null || timing?.completed == true) return
        if (deadline?.let { completedAt >= it } == true) return
        if (timing != null) timing.completed = true
        if (stabilityEnabled) {
            if (sdkNanos >= 0) sdk.add(sdkNanos)
            stability.add(usable, width, height)
        }
        latency.add(latencyNanos)
        completed++
        detectionDiagnostics.record(detection, completedAt, mapFailed)
        requiredJoints?.record(
            if (leftUsable || rightUsable) PoseDetection.VALID else PoseDetection.ALL_INVALID,
            completedAt
        )
        if (hasUsablePose) valid++
        if (leftUsable) left++
        if (rightUsable) right++
        record(timing)
    }

    @Synchronized
    fun record(timing: PoseTiming?) {
        if (timing == null || timing.epoch != epoch || stopNanos != null || !timing.completed) return
        if (deadline?.let { System.nanoTime() >= it } == true) return
        timing.recordAvailable { phase, nanos ->
            phases.getOrPut(phase, ::LatencyHistogram).add(nanos)
            when (phase) {
                PoseMark.ROTATED -> addCameraSpan(CameraPoseSpan.CALLBACK_TO_UPRIGHT, timing.sinceCallback(phase))
                PoseMark.DRAWN -> {
                    val callbackToDraw = timing.sinceCallback(phase)
                    timing.elapsed(PoseMark.ADAPTER_DONE, phase)?.let {
                        addCameraSpan(CameraPoseSpan.RESULT_TO_FIRST_DRAW, it)
                    }
                    addCameraSpan(CameraPoseSpan.CALLBACK_TO_FIRST_DRAW, callbackToDraw)
                    timing.sensorToCallbackNanos?.let { addCameraSpan(CameraPoseSpan.SENSOR_TO_FIRST_DRAW, it + callbackToDraw) }
                }
                else -> Unit
            }
        }
    }

    @Synchronized
    fun cameraSpan(token: Long?, span: CameraPoseSpan, nanos: Long, endedAt: Long) {
        val start = startNanos ?: return
        if (token != epoch || stopNanos != null || endedAt < start ||
            deadline?.let { endedAt >= it } == true
        ) return
        if (span == CameraPoseSpan.GATE_IDLE && endedAt - nanos < start) return
        addCameraSpan(span, nanos)
    }

    private fun addCameraSpan(span: CameraPoseSpan, nanos: Long) {
        if (nanos >= 0) cameraSpans.getOrPut(span, ::LatencyHistogram).add(nanos)
    }

    @Synchronized
    fun discard(token: Long?, timing: PoseTiming?) {
        if (token == null || timing?.discarded == true) return
        if (timing != null) timing.discarded = true
        events[PoseEvent.STALE.ordinal]++
    }

    @Synchronized
    fun snapshot(now: Long): PoseMetricsSnapshot {
        val elapsed = ((startNanos?.let { (stopNanos ?: minOf(now, deadline ?: now)) - it } ?: 0L) / 1_000_000_000.0)
            .coerceAtLeast(0.0)
        fun fps(count: Long) = count.takeIf { elapsed > 0 }?.div(elapsed)
        val total = latency.snapshot()
        return PoseMetricsSnapshot(
            fps(received), fps(completed), fps(valid), total?.mean, total?.p95, elapsed,
            received, completed, valid, PoseEvent.entries.associateWith { events[it.ordinal] },
            phases.mapNotNull { (key, value) -> value.snapshot()?.let { key to it } }.toMap(),
            left, right, if (lastWidth > 0) "$lastWidth × $lastHeight" else null,
            total, sdk.snapshot(), stability.rmsPercent(), stability.pairs, resolutionChanged,
            detectionDiagnostics.snapshot(), requiredJoints?.snapshot(),
            cameraSpans.mapNotNull { (span, histogram) ->
                histogram.snapshot()?.let { span to CameraSpanSample(histogram.count, it) }
            }.toMap()
        )
    }

    private fun newRequiredJointDiagnostics() = if (trackRequiredJoints) DetectionDiagnostics() else null
}
