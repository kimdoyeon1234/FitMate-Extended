package com.fitmate.presentation.workout.pose

import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.accurate.AccuratePoseDetectorOptions
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions

internal class MlKitPoseDetector(hardwareConfig: Int, accurate: Boolean) : PoseDetector {
    private val detector = PoseDetection.getClient(
        if (accurate) AccuratePoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .setPreferredHardwareConfigs(hardwareConfig)
            .build()
        else PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .setPreferredHardwareConfigs(hardwareConfig)
            .build()
    )

    override fun detect(frame: PoseFrame): PoseResult {
        val input = InputImage.fromBitmap(frame.bitmap, frame.sdkRotationDegrees)
        val started = System.nanoTime()
        frame.engineTrace?.sdkCall(started)
        frame.timing?.mark(PoseMark.SDK_START, started)
        val task = detector.process(input)
        frame.timing?.mark(PoseMark.TASK_SUBMITTED)
        // The session never interrupts this worker. Also preserve ownership if an external
        // interrupt arrives while the SDK is still reading the bitmap.
        var interrupted = false
        try {
            while (true) {
                try {
                    val pose = Tasks.await(task)
                    val ended = System.nanoTime()
                    frame.engineTrace?.normalReturn(ended)
                    frame.sdkNanos = ended - started
                    frame.timing?.mark(PoseMark.TASK_DONE, ended)
                    frame.timing?.mark(PoseMark.SDK_DONE, ended)
                    return PoseResult(frame.id, pose.allPoseLandmarks.map { point ->
                        PoseLandmark(
                            id = point.landmarkType,
                            xPixels = point.position.x,
                            yPixels = point.position.y,
                            source = LandmarkSource.MlKit(point.position3D.z, point.inFrameLikelihood)
                        )
                    })
                } catch (_: InterruptedException) {
                    interrupted = true
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt()
        }
    }

    override fun close() = detector.close()
}
