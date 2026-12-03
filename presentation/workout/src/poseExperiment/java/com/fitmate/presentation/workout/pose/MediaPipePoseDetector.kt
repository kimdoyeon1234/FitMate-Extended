package com.fitmate.presentation.workout.pose

import android.content.Context
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker

internal class MediaPipePoseDetector(context: Context) : PoseDetector {
    private val landmarker = PoseLandmarker.createFromOptions(
        context,
        PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(
                BaseOptions.builder()
                    .setModelAssetPath("pose_landmarker_lite.task")
                    .setDelegate(Delegate.CPU)
                    .build()
            )
            .setRunningMode(RunningMode.VIDEO)
            .setNumPoses(1)
            .build()
    )

    override fun detect(frame: PoseFrame): PoseResult {
        val width = frame.bitmap.width
        val height = frame.bitmap.height
        val input = BitmapImageBuilder(frame.bitmap).build()
        val result = try {
            frame.timing?.mark(PoseMark.SDK_START)
            landmarker.detectForVideo(input, frame.timestampMillis).also {
                frame.timing?.mark(PoseMark.SDK_DONE)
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

    override fun close() = landmarker.close()
}
