package com.fitmate.presentation.workout.pose

import android.app.Application
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.fitmate.presentation.workout.pose.camera.CameraFrameConsumer
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Activity 재진입 시에도 이전 엔진 종료와 다음 엔진 초기화를 직렬화한다.
private object PoseInferenceQueue {
    val worker = ThreadPoolExecutor(0, 1, 10, TimeUnit.SECONDS, LinkedBlockingQueue())
    val inFlight = AtomicBoolean()
}

internal data class PoseExperimentUiState(
    val model: PoseModel = PoseModel.MEDIAPIPE_LITE,
    val status: String = "카메라를 켜면 분석을 준비합니다.",
    val ready: Boolean = false,
    val failed: Boolean = false,
    val measuring: Boolean = false,
    val visibleLandmarks: Int? = null,
    val previewPoints: Map<Int, PixelPoint> = emptyMap(),
    val timing: PoseTiming? = null,
    val cameraOnly: Boolean = false,
    val detailedTiming: Boolean = true
)

internal class PoseExperimentViewModel(application: Application) : AndroidViewModel(application) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = PoseInferenceQueue.worker
    private val inFlight = PoseInferenceQueue.inFlight
    private val metrics = PoseMetrics()
    private var current: Session? = null
    private var nextSession = 0L
    private var measurementRevision = 0L

    var uiState by mutableStateOf(PoseExperimentUiState())
        private set

    var sessionKey by mutableStateOf(0)
        private set

    var snapshot by mutableStateOf(metrics.snapshot(System.nanoTime()))
        private set

    fun select(model: PoseModel) {
        if (model == uiState.model && !uiState.cameraOnly) return
        current?.close()
        resetMeasurement()
        uiState = uiState.copy(model = model, cameraOnly = false)
        sessionKey++
    }

    fun selectCameraOnly() {
        if (uiState.cameraOnly) return
        current?.close()
        uiState = uiState.copy(cameraOnly = true)
        sessionKey++
    }

    fun toggleDetailedTiming() {
        if (uiState.measuring) return
        uiState = uiState.copy(detailedTiming = !uiState.detailedTiming)
        current?.detailedTiming = uiState.detailedTiming
    }

    fun onOverlayDraw(timing: PoseTiming) {
        if (uiState.timing !== timing || !timing.mark(PoseMark.DRAWN)) return
        metrics.record(timing)
    }

    fun retry() {
        current?.close()
        sessionKey++
    }

    fun startMeasurement() {
        if (!uiState.ready) return
        measurementRevision++
        metrics.start(System.nanoTime())
        uiState = uiState.copy(measuring = true)
        snapshot = metrics.snapshot(System.nanoTime())
    }

    fun stopMeasurement() {
        measurementRevision++
        metrics.stop(System.nanoTime())
        uiState = uiState.copy(measuring = false)
        snapshot = metrics.snapshot(System.nanoTime())
    }

    fun resetMeasurement() {
        measurementRevision++
        metrics.reset()
        uiState = uiState.copy(measuring = false)
        snapshot = metrics.snapshot(System.nanoTime())
    }

    suspend fun refreshMetrics() {
        val revision = measurementRevision
        val value = withContext(Dispatchers.Default) { metrics.snapshot(System.nanoTime()) }
        if (revision == measurementRevision) snapshot = value
    }

    fun open(): CameraFrameConsumer {
        current?.close()
        resetMeasurement()
        metrics.clearResolution()
        uiState = uiState.copy(status = if (uiState.cameraOnly) "카메라 기준선" else "모델 초기화 중")
        return Session(uiState.model, uiState.cameraOnly, ++nextSession, uiState.detailedTiming).also {
            current = it
            it.start()
        }
    }

    override fun onCleared() {
        current?.close()
    }

    private inner class Session(
        private val model: PoseModel, private val cameraOnly: Boolean, private val sessionId: Long,
        @Volatile var detailedTiming: Boolean
    ) : CameraFrameConsumer {
        private val life = PoseSessionState()
        private val ready = AtomicBoolean()
        private var nextFrame = 0L
        private var lastTimestampMillis = -1L
        // This reference is accessed only on the serial inference worker.
        private var detector: PoseDetector? = null
        private val initTimeout = Runnable { fail("모델 초기화 시간이 초과됐어요.") }

        fun start() {
            if (cameraOnly) {
                uiState = uiState.copy(ready = true)
                return
            }
            main.postDelayed(initTimeout, 10_000)
            worker.execute {
                if (!life.isOpen) return@execute
                try {
                    detector = when (model) {
                        PoseModel.MEDIAPIPE_LITE -> MediaPipePoseDetector(getApplication())
                        PoseModel.ML_KIT_BASE -> MlKitPoseDetector()
                    }
                    main.post {
                        main.removeCallbacks(initTimeout)
                        if (isCurrent()) {
                            ready.set(true)
                            uiState = uiState.copy(ready = true, status = "첫 프레임 대기 중")
                        }
                    }
                } catch (error: Exception) {
                    report("모델을 초기화할 수 없어요.", error)
                } catch (error: LinkageError) {
                    report("모델 런타임을 불러올 수 없어요.", error)
                }
            }
        }

        override fun onFrame(image: ImageProxy, receivedNanos: Long, sensorToPreview: Matrix?) {
            if (!life.isOpen) return
            val token = metrics.onReceive(receivedNanos, image.width, image.height)
            if (cameraOnly) return
            if (!ready.get()) {
                metrics.event(token, PoseEvent.NOT_READY)
                return
            }
            if (!inFlight.compareAndSet(false, true)) {
                metrics.event(token, PoseEvent.BUSY)
                return
            }
            val id = ++nextFrame
            val timing = token?.takeIf { detailedTiming }?.let {
                PoseTiming(PoseFrameKey(sessionId, id), it, receivedNanos)
            }
            val timestamp = maxOf(lastTimestampMillis + 1, receivedNanos / 1_000_000)
            lastTimestampMillis = timestamp
            val pixels = try {
                copyUpright(image, sensorToPreview, timing)
            } catch (error: Exception) {
                inFlight.set(false)
                metrics.event(token, PoseEvent.ERROR)
                report("카메라 프레임을 변환할 수 없어요.", error)
                return
            }
            val timeout = Runnable {
                if (isCurrent()) metrics.event(token, PoseEvent.TIMEOUT)
                fail("자세 추론 시간이 초과됐어요.")
            }
            main.postDelayed(timeout, 5_000)
            try {
                timing?.mark(PoseMark.QUEUED)
                worker.runOwned(
                    release = {
                        main.removeCallbacks(timeout)
                        // Closing MediaPipe's MPImage also recycles the wrapped Bitmap.
                        if (!pixels.frame.isRecycled) pixels.frame.recycle()
                        inFlight.set(false)
                    }
                ) {
                    if (life.isOpen) {
                        timing?.mark(PoseMark.WORKER)
                        metrics.event(token, PoseEvent.SUBMITTED)
                        infer(PoseFrame(id, timestamp, pixels.frame, timing), pixels, receivedNanos, token)
                    } else {
                        metrics.discard(token, timing)
                    }
                }
            } catch (_: RejectedExecutionException) {
                metrics.event(token, PoseEvent.ERROR)
                main.post { fail("추론 워커에 프레임을 제출할 수 없어요.") }
            }
        }

        private fun infer(frame: PoseFrame, pixels: UprightPixels, received: Long, token: Long?) {
            try {
                val width = frame.bitmap.width
                val height = frame.bitmap.height
                val result = checkNotNull(detector).detect(frame)
                val completed = System.nanoTime()
                frame.timing?.mark(PoseMark.ADAPTER_DONE, completed)
                check(result.frameId == frame.id)
                val usable = result.landmarks.filter { it.isUsable(width, height) }
                val left = usable.any { it.id == 23 } && usable.any { it.id == 25 } && usable.any { it.id == 27 }
                val right = usable.any { it.id == 24 } && usable.any { it.id == 26 } && usable.any { it.id == 28 }
                frame.timing?.mark(PoseMark.LANDMARKS)
                val overlay = pixels.previewPoints(usable)
                frame.timing?.mark(PoseMark.PROJECTED)
                if (!life.isOpen) {
                    metrics.discard(token, frame.timing)
                    return
                }
                if (result.landmarks.isEmpty()) metrics.event(token, PoseEvent.EMPTY)
                metrics.onComplete(token, completed - received, usable.isNotEmpty(), frame.timing, left, right)
                main.post {
                    if (isCurrent()) {
                        uiState = uiState.copy(
                            status = when {
                                usable.isNotEmpty() -> "자세 인식 중"
                                result.landmarks.isNotEmpty() -> "유효 관절이 부족해요."
                                else -> "사람을 찾는 중"
                            },
                            visibleLandmarks = usable.size,
                            previewPoints = overlay,
                            timing = frame.timing
                        )
                        frame.timing?.mark(PoseMark.APPLIED)
                        metrics.record(frame.timing)
                    } else {
                        metrics.discard(token, frame.timing)
                        snapshot = metrics.snapshot(System.nanoTime())
                    }
                }
            } catch (error: Exception) {
                metrics.event(token, PoseEvent.ERROR)
                report("자세를 분석할 수 없어요.", error)
            } catch (error: LinkageError) {
                metrics.event(token, PoseEvent.ERROR)
                report("자세 분석 런타임에 오류가 발생했어요.", error)
            }
        }

        private fun report(message: String, error: Throwable) {
            Log.w("FitMatePose", "$message (${error.javaClass.simpleName})")
            main.post { fail(message) }
        }

        private fun isCurrent(): Boolean = life.isOpen && current === this

        private fun fail(message: String) {
            if (!isCurrent()) return
            close()
            uiState = uiState.copy(status = message, failed = true)
        }

        override fun close() {
            if (!life.close()) return
            main.removeCallbacks(initTimeout)
            if (current === this) {
                current = null
                stopMeasurement()
                uiState = uiState.copy(ready = false, measuring = false, visibleLandmarks = null,
                    previewPoints = emptyMap(), timing = null, status = "카메라 세션 종료")
            }
            // 진행 중인 호출 뒤에 닫는다. 네이티브 호출이 끝나기 전에 끊지 않는다.
            worker.execute {
                try {
                    detector?.close()
                } catch (error: Exception) {
                    Log.w("FitMatePose", "모델 종료 오류 (${error.javaClass.simpleName})")
                } finally {
                    detector = null
                }
            }
        }
    }
}
