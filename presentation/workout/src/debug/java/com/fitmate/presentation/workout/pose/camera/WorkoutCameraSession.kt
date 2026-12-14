package com.fitmate.presentation.workout.pose.camera

import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.os.SystemClock
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import java.util.concurrent.Executors

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
internal class WorkoutCameraSession(
    private val preview: PreviewView,
    private val owner: LifecycleOwner,
    private val front: Boolean,
    private val onSwitchAvailable: (Boolean) -> Unit,
    private val onFrame: (FrameStats) -> Unit,
    private val onError: (String) -> Unit,
    private val consumer: CameraFrameConsumer? = null
) {
    private val main = ContextCompat.getMainExecutor(preview.context)
    private val worker = Executors.newSingleThreadExecutor()
    private val controller = LifecycleCameraController(preview.context.applicationContext)
    private val sampler = FrameStatsSampler()
    private var closed = false
    @Volatile private var sensorUsesRealtimeClock = false
    private var cameraState: LiveData<CameraState>? = null
    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_DESTROY) close()
    }
    private val observer = Observer<CameraState> { state ->
        state.error?.let { fail("카메라 실행 오류 (코드 ${it.code}).") }
    }

    fun start() {
        owner.lifecycle.addObserver(lifecycleObserver)
        val initialized = controller.initializationFuture
        initialized.addListener({
            if (!closed) {
                try {
                    initialized.get()
                    val requested = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    val other = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                    check(controller.hasCamera(requested)) { "요청한 렌즈를 사용할 수 없어요." }
                    onSwitchAvailable(controller.hasCamera(other))

                    controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                    controller.imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                    controller.cameraSelector = requested
                    if (consumer != null) {
                        controller.imageAnalysisOutputImageFormat = ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
                    }
                    controller.setImageAnalysisAnalyzer(worker, object : ImageAnalysis.Analyzer {
                        @Volatile private var sensorToPreview: Matrix? = null

                        override fun getTargetCoordinateSystem(): Int =
                            if (consumer == null) ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL
                            else ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED

                        override fun updateTransform(matrix: Matrix?) {
                            sensorToPreview = matrix?.let(::Matrix)
                        }

                        override fun analyze(image: ImageProxy) {
                            val stats = try {
                                val receivedNanos = System.nanoTime()
                                val sensorToCallbackNanos = if (sensorUsesRealtimeClock) {
                                    val capture = image.imageInfo.timestamp
                                    (SystemClock.elapsedRealtimeNanos() - capture).takeIf { capture > 0 && it >= 0 }
                                } else null
                                val sample = sampler.receive(
                                    receivedNanos, image.width, image.height, image.imageInfo.rotationDegrees
                                )
                                consumer?.onFrame(image, receivedNanos, sensorToPreview, sensorToCallbackNanos)
                                sample
                            } finally {
                                image.close()
                            }
                            if (stats != null) main.execute {
                                if (!closed) onFrame(stats)
                            }
                        }
                    })
                    preview.controller = controller
                    controller.bindToLifecycle(owner)
                    val cameraInfo = controller.cameraInfo
                    if (consumer != null && cameraInfo != null) {
                        sensorUsesRealtimeClock = runCatching {
                            Camera2CameraInfo.from(cameraInfo).getCameraCharacteristic(
                                CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE
                            ) == CameraMetadata.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME
                        }.getOrDefault(false)
                    }
                    cameraState = cameraInfo?.cameraState
                    cameraState?.observe(owner, observer)
                } catch (error: Exception) {
                    Log.w("FitMateCamera", "카메라 시작 실패", error)
                    fail("카메라를 열 수 없어요. 권한과 렌즈 사용 가능 여부를 확인해 주세요.")
                }
            }
        }, main)
    }

    private fun fail(message: String) {
        consumer?.onCameraError(message)
        close()
        onError(message)
    }

    fun close() {
        if (closed) return
        closed = true
        consumer?.close()
        owner.lifecycle.removeObserver(lifecycleObserver)
        cameraState?.removeObserver(observer)
        try {
            controller.clearImageAnalysisAnalyzer()
            preview.controller = null
        } finally {
            try {
                controller.unbind()
            } finally {
                // 이미 제출된 콜백도 실행되어 각 ImageProxy를 해제한다.
                worker.shutdown()
            }
        }
    }
}
