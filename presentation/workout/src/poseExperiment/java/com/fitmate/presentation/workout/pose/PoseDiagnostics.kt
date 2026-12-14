package com.fitmate.presentation.workout.pose

internal const val POSE_INITIALIZATION_LIMIT_MS = 10_000L
internal const val POSE_WARMUP_WAIT_SECONDS = 15
private const val POSE_NS_PER_MS = 1_000_000.0

internal enum class PoseEnginePhase(val label: String, val ready: Boolean = false) {
    WAITING("초기화 대기"),
    INITIALIZING("초기화 중"),
    READY("SDK 준비 완료", true),
    FIRST_RETURN("첫 정상 반환", true),
    FIRST_VALID("첫 유효 자세 검출", true),
    FAILED("초기화 실패"),
    TIMED_OUT("초기화 시간 초과")
}

internal data class PoseEngineTimes(
    val selected: Long,
    val submitted: Long? = null,
    val workerStarted: Long? = null,
    val sdkCreateStarted: Long? = null,
    val sdkCreated: Long? = null,
    val firstSdkCall: Long? = null,
    val firstNormalReturn: Long? = null,
    val firstValid: Long? = null,
    val initializationLimitMs: Long = POSE_INITIALIZATION_LIMIT_MS
) {
    val queueMillis: Double? get() = elapsed(submitted, workerStarted)
    val initializationMillis: Double? get() = elapsed(sdkCreateStarted, sdkCreated)
    val firstInferenceMillis: Double? get() = elapsed(firstSdkCall, firstNormalReturn)
    val firstValidMillis: Double? get() = elapsed(sdkCreated, firstValid)
    val phase: PoseEnginePhase
        get() = when {
            firstValid != null -> PoseEnginePhase.FIRST_VALID
            firstNormalReturn != null -> PoseEnginePhase.FIRST_RETURN
            sdkCreated != null -> PoseEnginePhase.READY
            submitted != null -> PoseEnginePhase.INITIALIZING
            else -> PoseEnginePhase.WAITING
        }

    fun initializationExpired(now: Long): Boolean {
        val queued = submitted ?: return false
        return (sdkCreated ?: now) - queued >= initializationLimitMs * 1_000_000L
    }

    private fun elapsed(start: Long?, end: Long?): Double? =
        if (start == null || end == null || end < start) null else (end - start) / POSE_NS_PER_MS
}

/** 각 엔진의 첫 시각은 생성한 세션에 속한다. 프레임마다 복사하거나 게시하지 않는다. */
internal class PoseEngineTrace(selected: Long, initializationLimitMs: Long = POSE_INITIALIZATION_LIMIT_MS) {
    @Volatile
    var times = PoseEngineTimes(selected, initializationLimitMs = initializationLimitMs)
        private set

    fun submitted(now: Long) { times = times.copy(submitted = now) }
    fun workerStarted(now: Long) { times = times.copy(workerStarted = now) }
    fun sdkCreateStarted(now: Long) { times = times.copy(sdkCreateStarted = now) }
    fun sdkCreated(now: Long) { times = times.copy(sdkCreated = now) }

    fun sdkCall(now: Long) {
        if (times.firstSdkCall == null) times = times.copy(firstSdkCall = now)
    }

    fun normalReturn(now: Long) {
        if (times.firstNormalReturn == null) times = times.copy(firstNormalReturn = now)
    }

    fun validReturn(now: Long) {
        if (times.firstValid == null) times = times.copy(firstValid = now)
    }
}

internal enum class PoseDetection { EMPTY, ALL_INVALID, VALID }

internal data class DetectionSummary(
    val normal: Long,
    val empty: Long,
    val invalid: Long,
    val valid: Long,
    val mapFailures: Long,
    val longestEmpty: Long,
    val longestLoss: Long,
    val longestLossMillis: Double
)

internal class DetectionDiagnostics {
    private var normal = 0L
    private var empty = 0L
    private var invalid = 0L
    private var valid = 0L
    private var mapFailures = 0L
    private var emptyStreak = 0L
    private var lossStreak = 0L
    private var lossStarted = 0L
    private var longestEmpty = 0L
    private var longestLoss = 0L
    private var longestLossNanos = 0L

    fun record(detection: PoseDetection, now: Long, mapFailed: Boolean = false) {
        normal++
        if (mapFailed) mapFailures++
        when (detection) {
            PoseDetection.EMPTY -> empty++
            PoseDetection.ALL_INVALID -> invalid++
            PoseDetection.VALID -> valid++
        }
        if (detection == PoseDetection.EMPTY) {
            emptyStreak++
            longestEmpty = maxOf(longestEmpty, emptyStreak)
        } else emptyStreak = 0
        if (detection == PoseDetection.VALID) {
            lossStreak = 0
        } else {
            if (lossStreak == 0L) lossStarted = now
            lossStreak++
            longestLoss = maxOf(longestLoss, lossStreak)
            longestLossNanos = maxOf(longestLossNanos, (now - lossStarted).coerceAtLeast(0))
        }
    }

    fun snapshot() = DetectionSummary(
        normal, empty, invalid, valid, mapFailures, longestEmpty, longestLoss,
        longestLossNanos / POSE_NS_PER_MS
    )
}

internal enum class WarmupPolicy(val label: String) {
    FIXED_AFTER_RETURN("첫 정상 반환 기준"),
    AFTER_VALID_POSE("첫 유효 자세 기준")
}

internal enum class EngineReuse(val label: String) {
    REUSE("엔진 재사용"),
    RECREATE("회차별 엔진 재생성")
}

internal data class BenchmarkOptions(
    val repetitions: Int = BENCHMARK_REPETITIONS,
    val warmup: WarmupPolicy = WarmupPolicy.FIXED_AFTER_RETURN,
    val reuse: EngineReuse = EngineReuse.REUSE
) {
    init {
        require(repetitions == 1 || repetitions == BENCHMARK_REPETITIONS)
    }

    fun recreateBeforeRound(cameraOnly: Boolean): Boolean = !cameraOnly && reuse == EngineReuse.RECREATE

    fun remainingAfter(completedRound: Int): List<Int> =
        ((completedRound + 1)..repetitions).toList()
}

/** 메인 스레드에서 종료 통계의 소유권을 한 번만 넘긴다. */
internal class ActiveAttempt<T : Any> {
    var current: T? = null
        private set

    fun begin(attempt: T) {
        check(current == null)
        current = attempt
    }

    fun take(): T? = current.also { current = null }
}

internal data class WarmupSummary(
    val requestedAt: Long,
    val firstReturn: Long?,
    val firstValid: Long?,
    val waiting: DetectionSummary,
    val warmup: DetectionSummary
)

/** 카메라나 추론 스레드에서 트리거를 고정하므로 UI 폴링 간격이 워밍업 시작 시각을 바꾸지 않는다. */
internal class BenchmarkRoundSignal(
    private val requestedAt: Long,
    private val policy: WarmupPolicy,
    private val cameraOnly: Boolean
) {
    private val first = BenchmarkFirstFrame(requestedAt)
    val start: Long get() = first.time.get()
    private val waiting = DetectionDiagnostics()
    private val warmup = DetectionDiagnostics()
    private var firstReturn: Long? = null
    private var firstValid: Long? = null

    @Synchronized
    fun accept(now: Long, detection: PoseDetection?, mapFailed: Boolean = false) {
        if (now <= requestedAt) return
        if (start == 0L && now - requestedAt >= POSE_WARMUP_WAIT_SECONDS * 1_000_000_000L) return
        if (cameraOnly) {
            if (start == 0L) first.accept(now)
            return
        }
        if (detection == null) return
        if (firstReturn == null) firstReturn = now
        if (detection == PoseDetection.VALID && firstValid == null) firstValid = now
        if (start > 0L && now - start >= BENCHMARK_WARMUP_SECONDS * 1_000_000_000L) return
        if (start == 0L && (policy == WarmupPolicy.FIXED_AFTER_RETURN || detection == PoseDetection.VALID)) first.accept(now)
        if (start == 0L) waiting.record(detection, now, mapFailed) else warmup.record(detection, now, mapFailed)
    }

    @Synchronized
    fun snapshot() = WarmupSummary(requestedAt, firstReturn, firstValid, waiting.snapshot(), warmup.snapshot())
}
