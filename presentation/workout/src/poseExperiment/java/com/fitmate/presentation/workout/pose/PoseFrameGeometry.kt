package com.fitmate.presentation.workout.pose

internal data class PixelPoint(val x: Float, val y: Float)

internal fun projectUprightPoint(
    point: PixelPoint,
    width: Int,
    height: Int,
    rotation: Int,
    mapBufferToPreview: (PixelPoint) -> PixelPoint
): PixelPoint = mapBufferToPreview(uprightToBuffer(point, width, height, rotation))

/** Inverse of the clockwise rotation applied to the full sensor buffer for inference. */
internal fun uprightToBuffer(point: PixelPoint, width: Int, height: Int, rotation: Int): PixelPoint =
    when (rotation) {
        0 -> point
        90 -> PixelPoint(point.y, height - point.x)
        180 -> PixelPoint(width - point.x, height - point.y)
        270 -> PixelPoint(width - point.y, point.x)
        else -> error("Unsupported CameraX rotation: $rotation")
    }
