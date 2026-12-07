package com.fitmate.presentation.workout.pose

import java.util.concurrent.Executors

internal fun newPoseInferenceWorker() =
    Executors.newSingleThreadExecutor { task -> Thread(task, "FitMatePoseInference") }

internal enum class PoseAcceleration {
    CPU,
    HARDWARE;

    fun label(model: PoseModel): String = when {
        this == CPU -> "CPU"
        model == PoseModel.MEDIAPIPE_LITE -> "GPU"
        else -> "CPU_GPU"
    }

    fun backendDescription(model: PoseModel): String = when (model) {
        PoseModel.MEDIAPIPE_LITE -> "${label(model)} delegate 요청 · 실제 백엔드 미확인 · 앱 CPU 자동 재시도 없음"
        PoseModel.ML_KIT_BASE -> "${label(model)} 선호 요청 · 실제 백엔드 미확인"
    }

    // 실패는 호출자에게 전달한다. 다른 설정으로 재시도하려면 새 세션을 선택한다.
    fun <T> create(model: PoseModel, mediaPipe: (Boolean) -> T, mlKit: (Boolean) -> T): T =
        when (model) {
            PoseModel.MEDIAPIPE_LITE -> mediaPipe(this == HARDWARE)
            PoseModel.ML_KIT_BASE -> mlKit(this == HARDWARE)
        }
}
