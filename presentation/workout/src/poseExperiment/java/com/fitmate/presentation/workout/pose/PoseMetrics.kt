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
    val resolution: String?
)

internal class PoseMetrics {
    private var epoch = 0L
    private var startNanos: Long? = null
    private var stopNanos: Long? = null
    private var received = 0L
    private var completed = 0L
    private var valid = 0L
    private var left = 0L
    private var right = 0L
    private var lastWidth = 0
    private var lastHeight = 0
    private var latency = LatencyHistogram()
    private val phases = mutableMapOf<PoseMark, LatencyHistogram>()
    private val events = LongArray(PoseEvent.entries.size)

    @Synchronized
    fun start(now: Long) {
        reset()
        startNanos = now
    }

    @Synchronized
    fun stop(now: Long) {
        if (startNanos != null && stopNanos == null) stopNanos = now
    }

    @Synchronized
    fun reset() {
        epoch++
        startNanos = null
        stopNanos = null
        received = 0
        completed = 0
        valid = 0
        left = 0
        right = 0
        latency = LatencyHistogram()
        phases.clear()
        events.fill(0)
    }

    @Synchronized
    fun onReceive(now: Long, width: Int = 0, height: Int = 0): Long? {
        lastWidth = width
        lastHeight = height
        val start = startNanos ?: return null
        if (stopNanos != null || now < start) return null
        received++
        return epoch
    }

    @Synchronized
    fun event(token: Long?, event: PoseEvent) {
        if (token == epoch && stopNanos == null) events[event.ordinal]++
    }

    @Synchronized
    fun clearResolution() {
        lastWidth = 0
        lastHeight = 0
    }

    @Synchronized
    fun onComplete(
        token: Long?, latencyNanos: Long, hasUsablePose: Boolean, timing: PoseTiming? = null,
        leftUsable: Boolean = false, rightUsable: Boolean = false
    ) {
        if (token != epoch || stopNanos != null || startNanos == null || timing?.completed == true) return
        if (timing != null) timing.completed = true
        latency.add(latencyNanos)
        completed++
        if (hasUsablePose) valid++
        if (leftUsable) left++
        if (rightUsable) right++
        record(timing)
    }

    @Synchronized
    fun record(timing: PoseTiming?) {
        if (timing == null || timing.epoch != epoch || stopNanos != null || !timing.completed) return
        timing.recordAvailable { phase, nanos -> phases.getOrPut(phase, ::LatencyHistogram).add(nanos) }
    }

    @Synchronized
    fun discard(token: Long?, timing: PoseTiming?) {
        if (token == null || timing?.discarded == true) return
        if (timing != null) timing.discarded = true
        events[PoseEvent.STALE.ordinal]++
    }

    @Synchronized
    fun snapshot(now: Long): PoseMetricsSnapshot {
        val elapsed = ((startNanos?.let { (stopNanos ?: now) - it } ?: 0L) / 1_000_000_000.0)
            .coerceAtLeast(0.0)
        fun fps(count: Long) = count.takeIf { elapsed > 0 }?.div(elapsed)
        val total = latency.snapshot()
        return PoseMetricsSnapshot(
            fps(received), fps(completed), fps(valid), total?.mean, total?.p95, elapsed,
            received, completed, valid, PoseEvent.entries.associateWith { events[it.ordinal] },
            phases.mapNotNull { (key, value) -> value.snapshot()?.let { key to it } }.toMap(),
            left, right, if (lastWidth > 0) "$lastWidth × $lastHeight" else null
        )
    }
}
