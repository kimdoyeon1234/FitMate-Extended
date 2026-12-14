package com.fitmate.presentation.workout.pose

import android.content.Context
import com.google.mediapipe.tasks.core.Delegate
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors

internal fun newPoseInferenceWorker() =
    Executors.newSingleThreadExecutor { task -> Thread(task, "FitMatePoseInference") }

internal enum class PoseAcceleration {
    CPU,
    HARDWARE;

    fun label(model: PoseModel): String = when {
        this == CPU -> "CPU"
        model.isMediaPipe -> "GPU"
        else -> "CPU_GPU"
    }

    fun backendDescription(model: PoseModel): String = if (model.isMediaPipe) {
        "${label(model)} delegate 요청 · 실제 백엔드 미확인 · 앱 CPU 자동 재시도 없음"
    } else {
        "${label(model)} 선호 요청 · 실제 백엔드 미확인"
    }

    // 실패는 호출자에게 전달한다. 다른 설정으로 재시도하려면 새 세션을 선택한다.
    fun <T> create(model: PoseModel, mediaPipe: (Boolean) -> T, mlKit: (Boolean) -> T): T =
        if (model.isMediaPipe) mediaPipe(this == HARDWARE) else mlKit(this == HARDWARE)

    fun createDetector(context: Context, model: PoseModel): PoseDetector = create(model,
        mediaPipe = { gpu ->
            MediaPipePoseDetector(context, if (gpu) Delegate.GPU else Delegate.CPU, checkNotNull(model.modelAsset))
        },
        mlKit = { accelerated ->
            MlKitPoseDetector(if (accelerated) PoseDetectorOptions.CPU_GPU else PoseDetectorOptions.CPU,
                accurate = model == PoseModel.ML_KIT_ACCURATE)
        }
    )
}
