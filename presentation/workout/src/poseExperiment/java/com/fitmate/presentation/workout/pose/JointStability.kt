package com.fitmate.presentation.workout.pose

import kotlin.math.sqrt

internal class JointStability {
    private val previousX = FloatArray(33)
    private val previousY = FloatArray(33)
    private val lastSeen = LongArray(33)
    private var frame = 0L
    private var lastWidth = 0
    private var lastHeight = 0
    private var squares = 0.0
    var pairs = 0L
        private set

    fun reset() {
        frame = 0
        lastSeen.fill(0)
        lastWidth = 0
        lastHeight = 0
        squares = 0.0
        pairs = 0
    }

    fun add(points: List<PoseLandmark>, width: Int, height: Int) {
        frame++
        val sameImage = width == lastWidth && height == lastHeight
        lastWidth = width
        lastHeight = height
        if (width <= 0 || height <= 0) return
        val diagonalSquared = width.toDouble() * width + height.toDouble() * height
        for (point in points) {
            val index = point.id
            if (index !in lastSeen.indices || lastSeen[index] == frame) continue
            if (sameImage && frame > 1 && lastSeen[index] == frame - 1) {
                val dx = (point.xPixels - previousX[index]).toDouble()
                val dy = (point.yPixels - previousY[index]).toDouble()
                squares += (dx * dx + dy * dy) / diagonalSquared
                pairs++
            }
            previousX[index] = point.xPixels
            previousY[index] = point.yPixels
            lastSeen[index] = frame
        }
    }

    fun rmsPercent(): Double? = if (pairs == 0L) null else 100 * sqrt(squares / pairs)
}
