package com.fitmate.presentation.workout.pose

import android.app.Application
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.os.Trace
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.fitmate.presentation.workout.pose.camera.CameraFrameConsumer
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Activity 재진입 시에도 이전 엔진 종료와 다음 엔진 초기화를 직렬화한다.
private object PoseInferenceQueue {
    // 유휴 시간 이후에도 GPU 엔진을 생성한 스레드에서 호출하고 닫는다.
    val worker = newPoseInferenceWorker()
    val inFlight = AtomicBoolean()
}

internal data class PoseExperimentUiState(
    val model: PoseModel = PoseModel.MEDIAPIPE_LITE,
    val acceleration: PoseAcceleration = PoseAcceleration.CPU,
    val initializationMillis: Double? = null,
    val firstInferenceMillis: Double? = null,
    val status: String = "카메라를 켜면 분석을 준비합니다.",
    val enginePhase: PoseEnginePhase = PoseEnginePhase.WAITING,
    val firstValidMillis: Double? = null,
    val canSaveInitializationFailure: Boolean = false,
    val visibleLandmarks: Int? = null,
    val previewPoints: Map<Int, PixelPoint> = emptyMap(),
    val timing: PoseTiming? = null,
    val cameraOnly: Boolean = false,
    val detailedTiming: Boolean = true,
    val rotationMode: CameraPoseRotation = CameraPoseRotation.BITMAP
) {
    val canCompareRotation: Boolean get() = !cameraOnly && model == PoseModel.ML_KIT_BASE && acceleration == PoseAcceleration.CPU
    val effectiveRotation: CameraPoseRotation get() = if (canCompareRotation) rotationMode else CameraPoseRotation.BITMAP
    val ready: Boolean get() = enginePhase.ready
    val failed: Boolean get() = enginePhase == PoseEnginePhase.FAILED || enginePhase == PoseEnginePhase.TIMED_OUT
}

internal class PoseExperimentViewModel(application: Application) : AndroidViewModel(application) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = PoseInferenceQueue.worker
    private val inFlight = PoseInferenceQueue.inFlight
    private val metrics = PoseMetrics(trackRequiredJoints = true)
    private var selectedAt = System.nanoTime()
    private var failedEngineTimes: PoseEngineTimes? = null
    val benchmark = PoseBenchmark(application, viewModelScope, metrics, ::publishSnapshot)
    var options by mutableStateOf(BenchmarkOptions())
        private set
    private var lensDirection: String? = null
    private var current: Session? = null
    private var nextSession = 0L
    private var measurementRevision = 0L

    var uiState by mutableStateOf(PoseExperimentUiState())
        private set

    var sessionKey by mutableStateOf(0)
        private set

    var snapshot by mutableStateOf(metrics.snapshot(System.nanoTime()))
        private set

    fun select(model: PoseModel) =
        select(model, if (model == uiState.model) uiState.acceleration else PoseAcceleration.CPU)

    fun selectAcceleration(acceleration: PoseAcceleration) = select(uiState.model, acceleration)

    private fun select(model: PoseModel, acceleration: PoseAcceleration) {
        if (model == uiState.model && acceleration == uiState.acceleration && !uiState.cameraOnly) return
        current?.close()
        resetMeasurement()
        selectedAt = System.nanoTime()
        uiState = uiState.copy(model = model, acceleration = acceleration, cameraOnly = false)
        sessionKey++
    }

    fun selectCameraOnly() {
        if (uiState.cameraOnly) return
        current?.close()
        selectedAt = System.nanoTime()
        uiState = uiState.copy(cameraOnly = true)
        sessionKey++
    }

    fun selectRotation(mode: CameraPoseRotation) {
        if (benchmark.isRunning || !uiState.canCompareRotation || mode == uiState.rotationMode) return
        current?.close()
        resetMeasurement()
        selectedAt = System.nanoTime()
        uiState = uiState.copy(rotationMode = mode)
        sessionKey++
    }

    fun toggleDetailedTiming() {
        if (benchmark.isRunning) return
        uiState = uiState.copy(detailedTiming = !uiState.detailedTiming)
        current?.detailedTiming = uiState.detailedTiming
    }

    fun onOverlayDraw(timing: PoseTiming) {
        if (uiState.timing !== timing || !timing.mark(PoseMark.DRAWN)) return
        Trace.beginSection("FitMatePose.firstOverlayDraw")
        try {
            metrics.record(timing)
        } finally {
            Trace.endSection()
        }
    }

    fun retry() {
        current?.close()
        selectedAt = System.nanoTime()
        sessionKey++
    }

    private fun publishSnapshot(value: PoseMetricsSnapshot) {
        measurementRevision++
        snapshot = value
    }

    fun startMeasurement() {
        if (canStartMeasurement) benchmark.startManual(condition())
    }

    fun stopMeasurement() = benchmark.finishManual()

    fun resetMeasurement() {
        if (benchmark.isRunning) return
        metrics.reset()
        benchmark.resetDisplay()
        publishSnapshot(metrics.snapshot(System.nanoTime()))
    }

    fun updateOptions(value: BenchmarkOptions) {
        if (!benchmark.isRunning) options = value
    }

    suspend fun refreshMetrics() {
        if (!benchmark.isRunning) return
        val revision = measurementRevision
        val value = withContext(Dispatchers.Default) { metrics.snapshot(System.nanoTime()) }
        if (benchmark.isRunning && revision == measurementRevision) snapshot = value
    }

    val canStartMeasurement: Boolean get() = current != null && uiState.ready && !benchmark.isRunning

    private fun condition(): BenchmarkCondition {
        val state = uiState
        val session = current
        return BenchmarkCondition(
            model = state.model.name.takeUnless { state.cameraOnly },
            requestedAcceleration = state.acceleration.label(state.model).takeUnless { state.cameraOnly },
            lens = lensDirection,
            detailedTiming = state.detailedTiming,
            startup = { uiState.initializationMillis to uiState.firstInferenceMillis },
            engineTimes = { session?.engineTimes() ?: failedEngineTimes },
            rotationMode = state.effectiveRotation.takeUnless { state.cameraOnly }
        )
    }

    fun startBenchmark() {
        if (!canStartMeasurement) return
        val session = current ?: return
        benchmark.start(condition(), options, session::recreateEngine, session::armFirstFrame)
    }

    fun saveInitializationFailure() {
        if (!uiState.canSaveInitializationFailure || benchmark.isRunning) return
        benchmark.recordInitializationFailure(condition(), uiState.status)
        uiState = uiState.copy(canSaveInitializationFailure = false)
    }

    fun stopBenchmark() = benchmark.stop("사용자가 중단했어요.")

    fun exportBenchmark(uri: Uri, selected: Set<String>?) = benchmark.export(uri, selected)

    fun open(front: Boolean): CameraFrameConsumer {
        current?.close()
        lensDirection = if (front) "front" else "back"
        metrics.clearResolution()
        if (!benchmark.isRunning && benchmark.outcome == null) resetMeasurement()
        failedEngineTimes = null
        uiState = uiState.copy(
            status = if (uiState.cameraOnly) "카메라 기준선" else "모델 초기화 중",
            enginePhase = PoseEnginePhase.WAITING, canSaveInitializationFailure = false,
            initializationMillis = null, firstInferenceMillis = null, firstValidMillis = null
        )
        return Session(
            uiState.model, uiState.acceleration, uiState.cameraOnly, ++nextSession, uiState.effectiveRotation,
            uiState.detailedTiming
        ).also {
            current = it
            it.start()
        }
    }

    override fun onCleared() {
        current?.close()
    }

    private inner class Session(
        private val model: PoseModel, private val acceleration: PoseAcceleration,
        private val cameraOnly: Boolean, private val sessionId: Long,
        private val rotationMode: CameraPoseRotation,
        @Volatile var detailedTiming: Boolean
    ) : CameraFrameConsumer {
        @Volatile private var roundSignal: BenchmarkRoundSignal? = null
        @Volatile private var engine = PoseEngineTrace(selectedAt, model.cameraInitializationLimitMs)

        fun armFirstFrame(signal: BenchmarkRoundSignal) { roundSignal = signal }

        fun engineTimes(): PoseEngineTimes? = if (cameraOnly) null else engine.times
        private val life = PoseSessionState()
        private val ready = AtomicBoolean()
        private val lastTimedGateRelease = AtomicLong()
        private var nextFrame = 0L
        private var lastTimestampMillis = -1L
        // This reference is accessed only on the serial inference worker.
        private var detector: PoseDetector? = null
        private var initTimeout: Runnable? = null
        private var pendingInitialization: CompletableDeferred<Boolean>? = null
        private var firstInference = true

        private fun initializationError(reason: String): String =
            "${model.label} / ${acceleration.label(model)} 초기화 실패 ($reason). " +
                if (model.isMediaPipe && acceleration == PoseAcceleration.HARDWARE) {
                    "앱 CPU 자동 폴백 없음. CPU를 선택해 다시 실행할 수 있어요."
                } else ""

        fun start() {
            if (cameraOnly) uiState = uiState.copy(enginePhase = PoseEnginePhase.READY)
            else initializeEngine()
        }

        suspend fun recreateEngine(): Boolean = isCurrent() && initializeEngine().await()

        private fun initializeEngine(): CompletableDeferred<Boolean> {
            ready.set(false)
            roundSignal = null
            initTimeout?.let(main::removeCallbacks)
            pendingInitialization?.complete(false)
            val completion = CompletableDeferred<Boolean>()
            pendingInitialization = completion
            val limit = model.cameraInitializationLimitMs
            val limitSeconds = limit / 1_000
            val attempt = PoseEngineTrace(selectedAt, limit)
            engine = attempt
            uiState = uiState.copy(
                enginePhase = PoseEnginePhase.INITIALIZING, status = "모델 초기화 중 (최대 ${limitSeconds}초)",
                initializationMillis = null, firstInferenceMillis = null, firstValidMillis = null,
                visibleLandmarks = null, previewPoints = emptyMap(), timing = null
            )
            val watchdog = Runnable {
                if (isCurrent() && engine === attempt && attempt.times.initializationExpired(System.nanoTime())) {
                    fail(initializationError("제출부터 준비까지 ${limitSeconds}초 초과"), PoseEnginePhase.TIMED_OUT)
                }
            }
            initTimeout = watchdog
            attempt.submitted(System.nanoTime())
            main.postDelayed(watchdog, limit)
            worker.execute {
                if (!life.isOpen || engine !== attempt) return@execute
                attempt.workerStarted(System.nanoTime())
                try {
                    val previous = detector
                    detector = null
                    previous?.close()
                    if (!life.isOpen || engine !== attempt) return@execute
                    attempt.sdkCreateStarted(System.nanoTime())
                    detector = acceleration.createDetector(getApplication(), model)
                    val now = System.nanoTime()
                    attempt.sdkCreated(now)
                    firstInference = true
                    main.post {
                        main.removeCallbacks(watchdog)
                        if (!isCurrent() || engine !== attempt) return@post
                        if (attempt.times.initializationExpired(now)) {
                            fail(initializationError("제출부터 준비까지 ${limitSeconds}초 초과"), PoseEnginePhase.TIMED_OUT)
                        } else {
                            ready.set(true)
                            uiState = uiState.copy(enginePhase = PoseEnginePhase.READY, status = "첫 정상 반환 대기 중",
                                initializationMillis = attempt.times.initializationMillis)
                            completion.complete(true)
                        }
                    }
                } catch (error: Exception) {
                    report(initializationError(error.message?.lineSequence()?.firstOrNull()?.take(160)
                        ?: error.javaClass.simpleName), error, attempt, PoseEnginePhase.FAILED)
                } catch (error: LinkageError) {
                    report(initializationError("런타임 연결 오류: ${error.javaClass.simpleName}"),
                        error, attempt, PoseEnginePhase.FAILED)
                }
            }
            return completion
        }

        override fun onFrame(
            image: ImageProxy, receivedNanos: Long, sensorToPreview: Matrix?, sensorToCallbackNanos: Long?
        ) {
            if (!life.isOpen) return
            val token = metrics.onReceive(
                receivedNanos, image.width, image.height,
                if (detailedTiming && !cameraOnly) image.imageInfo.timestamp else null
            )
            if (cameraOnly) {
                roundSignal?.accept(receivedNanos, null)
                return
            }
            val attempt = engine
            if (!ready.get() || engine !== attempt) {
                metrics.event(token, PoseEvent.NOT_READY)
                return
            }
            if (!inFlight.compareAndSet(false, true)) {
                metrics.event(token, PoseEvent.BUSY)
                return
            }
            val id = ++nextFrame
            val timing = token?.takeIf { detailedTiming }?.let {
                PoseTiming(PoseFrameKey(sessionId, id), it, receivedNanos, sensorToCallbackNanos)
            }
            val acquired = timing?.let { System.nanoTime() }
            if (acquired != null) {
                val previousRelease = lastTimedGateRelease.getAndSet(0L)
                if (previousRelease > 0) {
                    metrics.cameraSpan(token, CameraPoseSpan.GATE_IDLE, acquired - previousRelease, acquired)
                }
            }
            if (timing != null && sensorToCallbackNanos != null) {
                metrics.cameraSpan(token, CameraPoseSpan.SENSOR_TO_CALLBACK, sensorToCallbackNanos, receivedNanos)
            }
            fun releaseGate() {
                val end = acquired?.let { System.nanoTime() }
                if (end != null) lastTimedGateRelease.set(end)
                inFlight.set(false)
                if (end != null && acquired != null) {
                    val held = end - acquired
                    metrics.cameraSpan(token, CameraPoseSpan.GATE_HELD, held, end)
                    val rotation = timing?.elapsed(PoseMark.COPIED, PoseMark.ROTATED)
                    if (rotation != null) {
                        metrics.cameraSpan(token, CameraPoseSpan.GATE_WITHOUT_ROTATION_ESTIMATE, held - rotation, end)
                    }
                }
            }
            val timestamp = maxOf(lastTimestampMillis + 1, receivedNanos / 1_000_000)
            lastTimestampMillis = timestamp
            val pixels = try {
                copyUpright(image, sensorToPreview, timing, rotationMode)
            } catch (error: Exception) {
                releaseGate()
                metrics.event(token, PoseEvent.ERROR)
                report("카메라 프레임을 변환할 수 없어요.", error, attempt)
                return
            }
            val timeout = Runnable {
                if (isCurrent() && engine === attempt) {
                    metrics.event(token, PoseEvent.TIMEOUT)
                    fail("자세 추론 시간이 초과됐어요.")
                }
            }
            main.postDelayed(timeout, 5_000)
            try {
                timing?.mark(PoseMark.QUEUED)
                worker.runOwned(
                    release = {
                        main.removeCallbacks(timeout)
                        // Closing MediaPipe's MPImage also recycles the wrapped Bitmap.
                        if (!pixels.frame.isRecycled) pixels.frame.recycle()
                        releaseGate()
                    }
                ) {
                    if (life.isOpen && engine === attempt) {
                        timing?.mark(PoseMark.WORKER)
                        metrics.event(token, PoseEvent.SUBMITTED)
                        val frame = PoseFrame(id, timestamp, pixels.frame, timing, attempt, pixels.sdkRotationDegrees)
                        infer(frame, pixels, receivedNanos, token, attempt)
                    } else {
                        metrics.discard(token, timing)
                    }
                }
            } catch (_: RejectedExecutionException) {
                metrics.event(token, PoseEvent.ERROR)
                main.post { if (engine === attempt) fail("추론 워커에 프레임을 제출할 수 없어요.") }
            }
        }

        private fun infer(
            frame: PoseFrame, pixels: UprightPixels, received: Long, token: Long?, attempt: PoseEngineTrace
        ) {
            try {
                val width = frame.uprightWidth
                val height = frame.uprightHeight
                val firstStarted = if (firstInference) System.nanoTime() else null
                val result = checkNotNull(detector).detect(frame)
                val completed = System.nanoTime()
                firstInference = false
                val firstMillis = firstStarted?.let { (completed - it) / 1_000_000.0 }
                frame.timing?.mark(PoseMark.ADAPTER_DONE, completed)
                check(result.frameId == frame.id)
                val usable = result.landmarks.filter { it.isUsable(width, height) }
                val left = usable.any { it.id == 23 } && usable.any { it.id == 25 } && usable.any { it.id == 27 }
                val right = usable.any { it.id == 24 } && usable.any { it.id == 26 } && usable.any { it.id == 28 }
                frame.timing?.mark(PoseMark.LANDMARKS)
                val overlay = pixels.previewPoints(usable)
                frame.timing?.mark(PoseMark.PROJECTED)
                if (!life.isOpen || engine !== attempt) {
                    metrics.discard(token, frame.timing)
                    return
                }
                val detection = when {
                    usable.isNotEmpty() -> PoseDetection.VALID
                    result.landmarks.isEmpty() -> PoseDetection.EMPTY
                    else -> PoseDetection.ALL_INVALID
                }
                if (detection == PoseDetection.EMPTY) metrics.event(token, PoseEvent.EMPTY)
                if (detection == PoseDetection.VALID) attempt.validReturn(completed)
                val mapFailed = detection == PoseDetection.VALID &&
                    (overlay.size < usable.size || overlay.values.any { !it.x.isFinite() || !it.y.isFinite() })
                metrics.onComplete(
                    token, completed - received, usable.isNotEmpty(), frame.timing, left, right,
                    completedAt = completed, sdkNanos = frame.sdkNanos, usable = usable, width = width, height = height,
                    detection = detection, mapFailed = mapFailed
                )
                roundSignal?.accept(completed, detection, mapFailed)
                main.post {
                    if (isCurrent() && engine === attempt) {
                        uiState = uiState.copy(
                            enginePhase = attempt.times.phase,
                            firstValidMillis = attempt.times.firstValidMillis,
                            status = when {
                                usable.isNotEmpty() -> "자세 인식 중"
                                result.landmarks.isNotEmpty() -> "유효 관절이 부족해요."
                                else -> "사람을 찾는 중"
                            },
                            visibleLandmarks = usable.size,
                            previewPoints = overlay,
                            timing = frame.timing,
                            firstInferenceMillis = firstMillis ?: uiState.firstInferenceMillis
                        )
                        frame.timing?.mark(PoseMark.APPLIED)
                        metrics.record(frame.timing)
                    } else {
                        metrics.discard(token, frame.timing)
                    }
                }
            } catch (error: Exception) {
                metrics.event(token, PoseEvent.ERROR)
                report("자세를 분석할 수 없어요.", error, attempt)
            } catch (error: LinkageError) {
                metrics.event(token, PoseEvent.ERROR)
                report("자세 분석 런타임에 오류가 발생했어요.", error, attempt)
            }
        }

        override fun onCameraError(message: String) {
            if (isCurrent()) benchmark.stop(message, failed = true)
        }

        private fun report(
            message: String, error: Throwable, attempt: PoseEngineTrace, phase: PoseEnginePhase? = null
        ) {
            Log.w("FitMatePose", error.javaClass.simpleName)
            main.post { if (engine === attempt) fail(message, phase) }
        }

        private fun isCurrent(): Boolean = life.isOpen && current === this

        private fun fail(message: String, phase: PoseEnginePhase? = null) {
            if (!isCurrent()) return
            val wasMeasuring = benchmark.isRunning
            failedEngineTimes = engineTimes()
            benchmark.stop(message, failed = true)
            close()
            uiState = uiState.copy(status = message, enginePhase = phase ?: PoseEnginePhase.FAILED,
                canSaveInitializationFailure = phase != null && !wasMeasuring)
        }

        override fun close() {
            if (!life.close()) return
            initTimeout?.let(main::removeCallbacks)
            pendingInitialization?.complete(false)
            ready.set(false)
            if (current === this) {
                benchmark.stop("카메라 또는 모델 세션이 끝났어요.")
                current = null
                uiState = uiState.copy(enginePhase = PoseEnginePhase.WAITING, visibleLandmarks = null,
                    previewPoints = emptyMap(), timing = null, status = "카메라 세션 종료")
            }
            // 진행 중인 호출 뒤에 닫는다. 네이티브 호출이 끝나기 전에 끊지 않는다.
            worker.execute {
                try {
                    detector?.close()
                } catch (error: Exception) {
                    Log.w("FitMatePose", "모델 종료 오류 (${error.javaClass.simpleName})")
                } catch (error: LinkageError) {
                    Log.w("FitMatePose", "모델 종료 연결 오류 (${error.javaClass.simpleName})")
                } finally {
                    detector = null
                }
            }
        }
    }
}
