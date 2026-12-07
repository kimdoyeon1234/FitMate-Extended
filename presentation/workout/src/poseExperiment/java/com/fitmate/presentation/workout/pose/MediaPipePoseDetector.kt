package com.fitmate.presentation.workout.pose

import android.content.Context
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker

internal class MediaPipePoseDetector(context: Context, delegate: Delegate) : PoseDetector {
    private val gpuThread = if (delegate == Delegate.GPU) Thread.currentThread() else null
    private val landmarker = PoseLandmarker.createFromOptions(
        context,
        PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(
                BaseOptions.builder()
                    .setModelAssetPath("pose_landmarker_lite.task")
                    .setDelegate(delegate)
                    .build()
            )
            .setRunningMode(RunningMode.VIDEO)
            .setNumPoses(1)
            .build()
    )

    override fun detect(frame: PoseFrame): PoseResult {
        checkGpuThread()
        val width = frame.bitmap.width
        val height = frame.bitmap.height
        val input = BitmapImageBuilder(frame.bitmap).build()
        val result = try {
            val started = System.nanoTime()
            frame.engineTrace?.sdkCall(started)
            frame.timing?.mark(PoseMark.SDK_START, started)
            landmarker.detectForVideo(input, frame.timestampMillis).also {
                val ended = System.nanoTime()
                frame.engineTrace?.normalReturn(ended)
                frame.sdkNanos = ended - started
                frame.timing?.mark(PoseMark.SDK_DONE, ended)
            }
        } finally {
            input.close()
        }
        val world = result.worldLandmarks().firstOrNull()
        val landmarks = result.landmarks().firstOrNull().orEmpty().mapIndexed { index, point ->
            val worldPoint = world?.getOrNull(index)
            PoseLandmark(
                id = index,
                xPixels = point.x() * width,
                yPixels = point.y() * height,
                source = LandmarkSource.MediaPipe(
                    normalized = Point3(point.x(), point.y(), point.z()),
                    visibility = point.visibility().orElse(null),
                    presence = point.presence().orElse(null),
                    worldMeters = worldPoint?.let { Point3(it.x(), it.y(), it.z()) },
                    worldVisibility = worldPoint?.visibility()?.orElse(null),
                    worldPresence = worldPoint?.presence()?.orElse(null)
                )
            )
        }
        return PoseResult(frame.id, landmarks)
    }

    override fun close() {
        checkGpuThread()
        landmarker.close()
    }

    private fun checkGpuThread() {
        check(gpuThread == null || Thread.currentThread() === gpuThread) {
            "GPU delegate는 초기화한 작업 스레드에서 사용해야 합니다."
        }
    }
}
