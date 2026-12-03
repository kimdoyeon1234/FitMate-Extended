package com.fitmate.presentation.workout.pose

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

internal data class UprightPixels(
    val frame: Bitmap,
    private val bufferWidth: Int,
    private val bufferHeight: Int,
    private val rotation: Int,
    private val bufferToPreview: Matrix?
) {
    fun previewPoints(landmarks: List<PoseLandmark>): Map<Int, PixelPoint> {
        val transform = bufferToPreview ?: return emptyMap()
        return landmarks.associate { point ->
            val preview = projectUprightPoint(
                PixelPoint(point.xPixels, point.yPixels), bufferWidth, bufferHeight, rotation
            ) { buffer ->
                val values = floatArrayOf(buffer.x, buffer.y)
                transform.mapPoints(values)
                PixelPoint(values[0], values[1])
            }
            point.id to preview
        }
    }
}

/** Copies the full buffer. Only the display transform applies preview cropping and mirroring. */
internal fun copyUpright(image: ImageProxy, sensorToPreview: Matrix?, timing: PoseTiming? = null): UprightPixels {
    val rotation = image.imageInfo.rotationDegrees
    val bufferToSensor = Matrix()
    val transform = if (
        sensorToPreview != null && image.imageInfo.sensorToBufferTransformMatrix.invert(bufferToSensor)
    ) Matrix().apply { setConcat(sensorToPreview, bufferToSensor) } else null

    val source = image.toBitmap()
    timing?.mark(PoseMark.COPIED)
    val upright = try {
        if (rotation == 0) source else Bitmap.createBitmap(
            source, 0, 0, source.width, source.height,
            Matrix().apply { setRotate(rotation.toFloat()) }, false
        )
    } catch (error: Exception) {
        source.recycle()
        throw error
    }
    timing?.mark(PoseMark.ROTATED)
    if (source !== upright) source.recycle()
    return UprightPixels(upright, image.width, image.height, rotation, transform)
}
