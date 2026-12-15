package com.fitmate.presentation.workout.pose

import android.graphics.Bitmap

/** Owned ARGB_8888 pixels. The caller keeps them alive through detect(). Results use upright coordinates. */
internal data class PoseFrame(
    val id: Long,
    val timestampMillis: Long,
    val bitmap: Bitmap,
    val timing: PoseTiming? = null,
    val engineTrace: PoseEngineTrace? = null,
    val sdkRotationDegrees: Int = 0
) {
    val uprightWidth: Int get() = if (rotationSwapsPoseAxes(sdkRotationDegrees)) bitmap.height else bitmap.width
    val uprightHeight: Int get() = if (rotationSwapsPoseAxes(sdkRotationDegrees)) bitmap.width else bitmap.height
    var sdkNanos: Long = -1
}

internal enum class PoseModel(val label: String, val modelAsset: String? = null) {
    MEDIAPIPE_LITE("MediaPipe Lite", "pose_landmarker_lite.task"),
    MEDIAPIPE_FULL("MediaPipe Full", "pose_landmarker_full.task"),
    MEDIAPIPE_HEAVY("MediaPipe Heavy", "pose_landmarker_heavy.task"),
    ML_KIT_BASE("ML Kit Base"),
    ML_KIT_ACCURATE("ML Kit Accurate");

    val isMediaPipe: Boolean get() = modelAsset != null
    val sdkVersion: String get() = if (isMediaPipe) "0.10.35" else "18.0.0-beta5"
    val cameraInitializationLimitMs: Long get() = when (this) {
        MEDIAPIPE_FULL -> 30_000L
        MEDIAPIPE_HEAVY -> 60_000L
        else -> POSE_INITIALIZATION_LIMIT_MS
    }
}

internal data class Point3(val x: Float, val y: Float, val z: Float)

internal sealed interface LandmarkSource {
    data class MediaPipe(
        val normalized: Point3,
        val visibility: Float?,
        val presence: Float?,
        val worldMeters: Point3?,
        val worldVisibility: Float?,
        val worldPresence: Float?
    ) : LandmarkSource

    data class MlKit(val imageRelativeDepth: Float, val inFrameLikelihood: Float) : LandmarkSource
}

internal data class PoseLandmark(
    val id: Int,
    val xPixels: Float,
    val yPixels: Float,
    val source: LandmarkSource
) {
    fun isUsable(width: Int, height: Int): Boolean {
        val inFrame = xPixels >= 0 && xPixels < width && yPixels >= 0 && yPixels < height
        return inFrame && when (source) {
            is LandmarkSource.MediaPipe ->
                (source.visibility ?: 0f) >= 0.5f && (source.presence ?: 0f) >= 0.5f
            is LandmarkSource.MlKit -> source.inFrameLikelihood >= 0.5f
        }
    }
}

internal data class PoseResult(val frameId: Long, val landmarks: List<PoseLandmark>)

/** Serialized worker contract. Completion means the SDK has stopped borrowing the frame. */
internal interface PoseDetector : AutoCloseable {
    fun detect(frame: PoseFrame): PoseResult
    override fun close()
}
