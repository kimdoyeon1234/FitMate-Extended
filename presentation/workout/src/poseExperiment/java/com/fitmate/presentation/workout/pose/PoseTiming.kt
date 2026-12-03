package com.fitmate.presentation.workout.pose

internal enum class PoseMark(val label: String) {
    RECEIVED("카메라 수신"), COPIED("Bitmap 복사"), ROTATED("회전"), QUEUED("워커 제출"),
    WORKER("워커 대기"), SDK_START("SDK 호출 준비"), TASK_SUBMITTED("ML Kit Task 제출"),
    TASK_DONE("ML Kit Task 완료 관측"), SDK_DONE("SDK 반환"), ADAPTER_DONE("어댑터 반환"),
    LANDMARKS("랜드마크 후처리"), PROJECTED("프리뷰 좌표 변환"), APPLIED("UI 적용"), DRAWN("첫 그리기")
}

internal data class PoseFrameKey(val session: Long, val frame: Long)

internal class PoseTiming(val key: PoseFrameKey, val epoch: Long, received: Long) {
    private val stamps = LongArray(PoseMark.entries.size) { Long.MIN_VALUE }
    private var recorded = 0
    var completed = false
    var discarded = false

    init {
        mark(PoseMark.RECEIVED, received)
    }

    fun mark(point: PoseMark, now: Long = System.nanoTime()): Boolean {
        if (stamps[point.ordinal] != Long.MIN_VALUE) return false
        stamps[point.ordinal] = now
        return true
    }

    fun recordAvailable(record: (PoseMark, Long) -> Unit) {
        var previous = stamps[recorded]
        for (index in recorded + 1 until stamps.size) {
            val now = stamps[index]
            if (now == Long.MIN_VALUE) continue
            if (now >= previous) record(PoseMark.entries[index], now - previous)
            recorded = index
            previous = now
        }
    }
}

internal enum class PoseEvent(val label: String) {
    SUBMITTED("모델 제출"), BUSY("추론 중 건너뜀"), NOT_READY("모델 준비 전"),
    EMPTY("빈 포즈"), ERROR("오류"), TIMEOUT("타임아웃"), STALE("이전 세션 폐기")
}

internal data class LatencyStats(val mean: Double, val median: Double, val p95: Double, val p99: Double)

internal class LatencyHistogram {
    private val buckets = LongArray(10_001)
    private var largest = 0
    private var total = 0.0
    private var count = 0L

    fun add(nanos: Long) {
        val bucket = (nanos / 1_000_000).coerceIn(0, buckets.lastIndex.toLong()).toInt()
        buckets[bucket]++
        largest = maxOf(largest, bucket)
        total += nanos
        count++
    }

    fun snapshot(): LatencyStats? {
        if (count == 0L) return null
        val first = (count + 1) / 2
        val second = count / 2 + 1
        val tail = kotlin.math.ceil(count * 0.95).toLong()
        val tail99 = kotlin.math.ceil(count * 0.99).toLong()
        var seen = 0L
        var p95 = -1
        var lower = -1
        var upper = -1
        for (bucket in 0..largest) {
            seen += buckets[bucket]
            if (lower < 0 && seen >= first) lower = bucket
            if (upper < 0 && seen >= second) upper = bucket
            if (p95 < 0 && seen >= tail) p95 = bucket
            if (seen >= tail99) return LatencyStats(total / count / 1_000_000.0, (lower + upper) / 2.0, p95.toDouble(), bucket.toDouble())
        }
        error("히스토그램 표본 수 불일치")
    }
}
