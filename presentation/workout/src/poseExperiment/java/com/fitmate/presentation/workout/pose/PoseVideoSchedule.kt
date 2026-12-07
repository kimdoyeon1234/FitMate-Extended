package com.fitmate.presentation.workout.pose

internal enum class PoseVideoMode { REALTIME, THROUGHPUT }

internal class PoseVideoSchedule(warmupSeconds: Int, measurementSeconds: Int) {
    private val warmupUs = warmupSeconds * 1_000_000L
    private val endUs = if (measurementSeconds > 0) warmupUs + measurementSeconds * 1_000_000L else Long.MAX_VALUE
    private var origin: Long? = null
    private var lastUs = 0L
    private var lastSdkMillis = -1L

    fun positionUs(pts: Long): Long {
        val first = origin ?: pts.also { origin = it }
        lastUs = maxOf(lastUs, pts - first)
        return lastUs
    }

    fun sdkMillis(positionUs: Long): Long {
        lastSdkMillis = maxOf(lastSdkMillis + 1, positionUs / 1_000)
        return lastSdkMillis
    }

    fun isWarmup(positionUs: Long) = positionUs < warmupUs
    fun isFinished(positionUs: Long) = positionUs >= endUs

    fun isLate(latenessNanos: Long, sourceFps: Float?): Boolean {
        val budget = (1_000_000_000.0 / (sourceFps ?: 30f)).toLong()
        return latenessNanos > budget
    }
}
