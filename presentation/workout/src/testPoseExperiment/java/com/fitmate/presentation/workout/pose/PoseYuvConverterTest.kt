package com.fitmate.presentation.workout.pose

import java.nio.ByteBuffer
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class PoseYuvConverterTest {
    @Test
    fun limitedAndFullRangeNeutralChromaUseExpectedLevels() {
        val converter = PoseYuvConverter()
        val y = PoseYuvPlane(ByteBuffer.wrap(byteArrayOf(16, 235.toByte())), 2, 1)
        val uv = PoseYuvPlane(ByteBuffer.wrap(byteArrayOf(128.toByte())), 1, 1)
        assertArrayEquals(intArrayOf(0xff000000.toInt(), 0xffffffff.toInt()),
            converter.convert(0, 0, 2, 1, y, uv, uv, PoseYuvColor(0.299, 0.114, false), true))
        assertArrayEquals(intArrayOf(0xff101010.toInt(), 0xffebebeb.toInt()),
            converter.convert(0, 0, 2, 1, y, uv, uv, PoseYuvColor(0.299, 0.114, true), true))
    }

    @Test
    fun bulkOutputMatchesLegacyWithCropsPaddedRowsAndLastPixelLimits() {
        val random = Random(42)
        val converter = PoseYuvConverter()
        for (stride in listOf(1, 2)) {
            val y = plane(11, 9, 1, random)
            val u = plane(6, 5, stride, random)
            val v = plane(6, 5, stride, random)
            for ((kr, kb) in listOf(0.299 to 0.114, 0.2126 to 0.0722, 0.2627 to 0.0593)) {
                for (fullRange in listOf(true, false)) {
                    val color = PoseYuvColor(kr, kb, fullRange)
                    for (left in 0..2) for (top in 0..2) {
                        val reference = converter.convert(left, top, 11 - left, 9 - top, y, u, v, color, false).copyOf()
                        assertArrayEquals(reference, converter.convert(left, top, 11 - left, 9 - top, y, u, v, color, true))
                    }
                }
            }
            assertEquals(3, y.data.position())
            assertEquals(3, u.data.position())
            assertEquals(3, v.data.position())
        }
    }

    @Test
    fun poseComparisonRejectsPixelMismatchMissingPointsAndLargeCoordinateShift() {
        fun pose(x: Float) = PoseResult(1, listOf(PoseLandmark(23, x, 4f, LandmarkSource.MlKit(0f, 1f))))
        fun compare(x: Float, pixels: Boolean, expected: PoseResult = pose(4f)) = PoseOutputComparison().apply {
            recordPixels(pixels)
            recordLandmarks(expected, pose(x), 10, 10)
        }
        assertTrue(compare(4.5f, true).passes)
        assertFalse(compare(4.51f, true).passes)
        assertFalse(compare(4f, false).passes)
        assertFalse(compare(4f, true, PoseResult(1, emptyList())).passes)
        assertFalse(compare(Float.NaN, true).passes)
    }

    @Test
    fun coordinateSummaryUsesExactMedianAndNearestRankP95() {
        val sample = (1..20).map(Int::toDouble).reversed()
        assertEquals(PoseDistanceStats(20, 10.5, 10.5, 19.0), summarizePoseDistances(sample))
        assertEquals(null, summarizePoseDistances(emptyList()))
    }

    private fun plane(columns: Int, rows: Int, stride: Int, random: Random): PoseYuvPlane {
        val rowBytes = (columns - 1) * stride + 1
        val rowStride = rowBytes + 5
        val bytes = random.nextBytes(3 + (rows - 1) * rowStride + rowBytes)
        val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            position(3)
        }.asReadOnlyBuffer()
        return PoseYuvPlane(buffer, rowStride, stride)
    }
}
