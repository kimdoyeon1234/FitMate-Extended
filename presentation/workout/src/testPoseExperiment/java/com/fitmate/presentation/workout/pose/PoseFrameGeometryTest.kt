package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Test

class PoseFrameGeometryTest {
    @Test
    fun rightAngleMetadataUsesSameUprightDimensionsAsBitmapRotation() {
        val expected = mapOf(0 to (640 to 480), 90 to (480 to 640), 180 to (640 to 480), 270 to (480 to 640))
        expected.forEach { (rotation, dimensions) ->
            val metadataDimensions = if (rotationSwapsPoseAxes(rotation)) 480 to 640 else 640 to 480
            assertEquals(dimensions, metadataDimensions)
        }
    }

    @Test
    fun rotationAndMirrorPreserveJointAngleForAllOrientations() {
        val joints = listOf(PixelPoint(50f, 20f), PixelPoint(50f, 120f), PixelPoint(130f, 180f))
        fun angle(points: List<PixelPoint>): Double {
            val (hip, knee, ankle) = points
            val a = kotlin.math.atan2((hip.y - knee.y).toDouble(), (hip.x - knee.x).toDouble())
            val b = kotlin.math.atan2((ankle.y - knee.y).toDouble(), (ankle.x - knee.x).toDouble())
            return kotlin.math.acos(kotlin.math.cos(a - b))
        }
        for (rotation in listOf(0, 90, 180, 270)) {
            val projected = joints.map { point ->
                projectUprightPoint(point, 640, 480, rotation) { buffer ->
                    PixelPoint(390f - (buffer.x - 30f) * 0.5f, (buffer.y - 20f) * 0.5f)
                }
            }
            assertEquals(angle(joints), angle(projected), 0.0001)
        }
    }

    @Test
    fun inverseRotationsPreservePixelsInNonSquareBuffer() {
        val expected = PixelPoint(100f, 150f)
        assertEquals(expected, uprightToBuffer(expected, 640, 480, 0))
        assertEquals(expected, uprightToBuffer(PixelPoint(330f, 100f), 640, 480, 90))
        assertEquals(expected, uprightToBuffer(PixelPoint(540f, 330f), 640, 480, 180))
        assertEquals(expected, uprightToBuffer(PixelPoint(150f, 540f), 640, 480, 270))
    }

    @Test
    fun rotationIsUndoneBeforeFrontPreviewMirroringAndCrop() {
        val upright = PixelPoint(330f, 100f)
        val croppedAndMirrored = projectUprightPoint(upright, 640, 480, 90) { buffer ->
            PixelPoint(300f - (buffer.x - 40f) * 0.5f, (buffer.y - 20f) * 0.5f)
        }
        assertEquals(PixelPoint(270f, 65f), croppedAndMirrored)
    }
}
