package com.fitmate.presentation.workout.pose

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

internal data class UprightPixels(
    val frame: Bitmap,
    private val bufferWidth: Int,
    private val bufferHeight: Int,
    private val rotation: Int,
    private val bufferToPreview: Matrix?,
    val sdkRotationDegrees: Int
) {
    fun previewPoints(landmarks: List<PoseLandmark>): Map<Int, PixelPoint> {
        val transform = bufferToPreview ?: return emptyMap()
        val values = FloatArray(2)
        return landmarks.associate { point ->
            val preview = projectUprightPoint(
                PixelPoint(point.xPixels, point.yPixels), bufferWidth, bufferHeight, rotation
            ) { buffer ->
                values[0] = buffer.x
                values[1] = buffer.y
                transform.mapPoints(values)
                PixelPoint(values[0], values[1])
            }
            point.id to preview
        }
    }
}

/** Copies the full buffer. Only the display transform applies preview cropping and mirroring. */
internal fun copyUpright(
    image: ImageProxy,
    sensorToPreview: Matrix?,
    timing: PoseTiming?,
    rotationMode: CameraPoseRotation
): UprightPixels {
    val rotation = image.imageInfo.rotationDegrees
    val bufferToSensor = Matrix()
    val transform = if (
        sensorToPreview != null && image.imageInfo.sensorToBufferTransformMatrix.invert(bufferToSensor)
    ) Matrix().apply { setConcat(sensorToPreview, bufferToSensor) } else null

    val source = image.toBitmap()
    timing?.mark(PoseMark.COPIED)
    if (rotationMode == CameraPoseRotation.SDK_METADATA) {
        return UprightPixels(source, image.width, image.height, rotation, transform, rotation)
    }
    val upright = try {
        source.uprightPoseFrame(rotation)
    } catch (error: Exception) {
        source.recycle()
        throw error
    }
    timing?.mark(PoseMark.ROTATED)
    if (source !== upright) source.recycle()
    return UprightPixels(upright, image.width, image.height, rotation, transform, 0)
}

internal fun Bitmap.uprightPoseFrame(rotation: Int): Bitmap =
    if (rotation == 0) this else Bitmap.createBitmap(this, 0, 0, width, height,
        Matrix().apply { postRotate(rotation.toFloat()) }, false)
