package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Test

class PoseFrameGeometryTest {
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
