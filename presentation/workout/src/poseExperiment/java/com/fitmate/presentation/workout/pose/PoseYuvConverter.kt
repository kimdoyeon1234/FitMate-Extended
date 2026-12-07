package com.fitmate.presentation.workout.pose

import java.nio.ByteBuffer

internal enum class PoseVideoPipeline(val optimized: Boolean, val verifies: Boolean = false) {
    LEGACY(false), OPTIMIZED(true), VERIFY(true, true), VERIFY_LEGACY(false, true)
}

internal data class PoseYuvPlane(val data: ByteBuffer, val rowStride: Int, val pixelStride: Int)

internal data class PoseYuvColor(val kr: Double, val kb: Double, val fullRange: Boolean) {
    val redV = 2 * (1 - kr)
    val blueU = 2 * (1 - kb)
    private val kg = 1 - kr - kb
    val greenU = kb * blueU / kg
    val greenV = kr * redV / kg

    fun y(value: Int): Double = if (fullRange) value.toDouble() else (value - 16) * 255.0 / 219
    fun chroma(value: Int): Double = (value - 128) * (if (fullRange) 1.0 else 255.0 / 224)
}

internal class PoseYuvConverter {
    private var pixels = IntArray(0)
    private var lumaRow = ByteArray(0)
    private var uRow = ByteArray(0)
    private var vRow = ByteArray(0)
    private var table: ColorTable? = null

    /** Borrowed until the next call. Bitmap creation copies these pixels before reuse. */
    fun convert(left: Int, top: Int, width: Int, height: Int, y: PoseYuvPlane, u: PoseYuvPlane,
        v: PoseYuvPlane, color: PoseYuvColor, optimized: Boolean): IntArray {
        if (pixels.size != width * height) pixels = IntArray(width * height)
        if (optimized) {
            val lookup = table?.takeIf { it.color == color } ?: ColorTable(color).also { table = it }
            bulk(left, top, width, height, y, u, v, lookup)
        } else {
            legacy(left, top, width, height, y, u, v, color)
        }
        return pixels
    }

    private fun bulk(left: Int, top: Int, width: Int, height: Int, y: PoseYuvPlane, u: PoseYuvPlane,
        v: PoseYuvPlane, lookup: ColorTable) {
        val chromaLeft = left / 2
        val chromaWidth = (left + width - 1) / 2 - chromaLeft + 1
        val yBytes = (width - 1) * y.pixelStride + 1
        val uBytes = (chromaWidth - 1) * u.pixelStride + 1
        val vBytes = (chromaWidth - 1) * v.pixelStride + 1
        if (lumaRow.size < yBytes) lumaRow = ByteArray(yBytes)
        if (uRow.size < uBytes) uRow = ByteArray(uBytes)
        if (vRow.size < vBytes) vRow = ByteArray(vBytes)
        val yBuffer = y.data.duplicate()
        val uBuffer = u.data.duplicate()
        val vBuffer = v.data.duplicate()
        val yBase = yBuffer.position() + left * y.pixelStride
        val uBase = uBuffer.position() + chromaLeft * u.pixelStride
        val vBase = vBuffer.position() + chromaLeft * v.pixelStride
        var previousChromaRow = -1
        var index = 0
        for (row in top until top + height) {
            yBuffer.position(yBase + row * y.rowStride)
            yBuffer.get(lumaRow, 0, yBytes)
            if (row / 2 != previousChromaRow) {
                previousChromaRow = row / 2
                uBuffer.position(uBase + previousChromaRow * u.rowStride)
                vBuffer.position(vBase + previousChromaRow * v.rowStride)
                uBuffer.get(uRow, 0, uBytes)
                vBuffer.get(vRow, 0, vBytes)
            }
            for (column in 0 until width) {
                val chroma = (column + left % 2) / 2
                val luma = lookup.y[lumaRow[column * y.pixelStride].toInt() and 255]
                val ui = uRow[chroma * u.pixelStride].toInt() and 255
                val vi = vRow[chroma * v.pixelStride].toInt() and 255
                pixels[index++] = pack(luma + lookup.redV[vi], luma - lookup.greenU[ui] - lookup.greenV[vi],
                    luma + lookup.blueU[ui])
            }
        }
    }

    private fun legacy(left: Int, top: Int, width: Int, height: Int, y: PoseYuvPlane, u: PoseYuvPlane,
        v: PoseYuvPlane, color: PoseYuvColor) {
        val yBase = y.data.position()
        val uBase = u.data.position()
        val vBase = v.data.position()
        var index = 0
        for (row in top until top + height) {
            val yOffset = yBase + row * y.rowStride
            val uOffset = uBase + row / 2 * u.rowStride
            val vOffset = vBase + row / 2 * v.rowStride
            for (column in left until left + width) {
                val luma = color.y(y.data.get(yOffset + column * y.pixelStride).toInt() and 255)
                val cb = color.chroma(u.data.get(uOffset + column / 2 * u.pixelStride).toInt() and 255)
                val cr = color.chroma(v.data.get(vOffset + column / 2 * v.pixelStride).toInt() and 255)
                pixels[index++] = pack(luma + color.redV * cr, luma - color.greenU * cb - color.greenV * cr,
                    luma + color.blueU * cb)
            }
        }
    }

    private fun pack(red: Double, green: Double, blue: Double): Int =
        (255 shl 24) or (red.toInt().coerceIn(0, 255) shl 16) or
            (green.toInt().coerceIn(0, 255) shl 8) or blue.toInt().coerceIn(0, 255)

    private class ColorTable(val color: PoseYuvColor) {
        val y = DoubleArray(256, color::y)
        val redV = DoubleArray(256) { color.redV * color.chroma(it) }
        val blueU = DoubleArray(256) { color.blueU * color.chroma(it) }
        val greenU = DoubleArray(256) { color.greenU * color.chroma(it) }
        val greenV = DoubleArray(256) { color.greenV * color.chroma(it) }
    }
}
