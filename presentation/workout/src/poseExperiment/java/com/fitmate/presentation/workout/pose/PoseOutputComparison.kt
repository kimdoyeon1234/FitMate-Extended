package com.fitmate.presentation.workout.pose

import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.sqrt

/** Only aggregate counts and distances are retained. */
internal class PoseOutputComparison {
    private var pixelFrames = 0
    private var differentPixels = 0
    private var resultFrames = 0
    private var differentIds = 0
    private var differentUsableIds = 0
    private var invalidCoordinatePairs = 0
    private var points = 0L
    private var squaredDistance = 0.0
    private var max = 0.0
    private val distances = mutableListOf<Double>()
    private val byJoint = sortedMapOf<Int, MutableList<Double>>()

    val passes: Boolean
        get() = pixelFrames == resultFrames && differentPixels == 0 && differentIds == 0 &&
            differentUsableIds == 0 && invalidCoordinatePairs == 0 && max <= MAX_PIXEL_DISTANCE

    val verified: Boolean get() = passes && pixelFrames > 0 && points > 0

    fun recordPixels(equal: Boolean) {
        pixelFrames++
        if (!equal) differentPixels++
    }

    fun recordLandmarks(reference: PoseResult, candidate: PoseResult, width: Int, height: Int) {
        check(reference.frameId == candidate.frameId)
        resultFrames++
        val expected = reference.landmarks.associateBy { it.id }
        val actual = candidate.landmarks.associateBy { it.id }
        if (expected.keys != actual.keys) differentIds++
        if (expected.values.filter { it.isUsable(width, height) }.map { it.id }.toSet() !=
            actual.values.filter { it.isUsable(width, height) }.map { it.id }.toSet()) differentUsableIds++
        for ((id, before) in expected) {
            val after = actual[id] ?: continue
            val distance = hypot(after.xPixels.toDouble() - before.xPixels, after.yPixels.toDouble() - before.yPixels)
            if (!distance.isFinite()) {
                invalidCoordinatePairs++
                continue
            }
            distances.add(distance)
            byJoint.getOrPut(id) { mutableListOf() }.add(distance)
            points++
            squaredDistance += distance * distance
            max = maxOf(max, distance)
        }
    }

    fun toJson() = JSONObject().apply {
        put("pixel_frames", pixelFrames)
        put("frames_with_pixel_difference", differentPixels)
        put("landmark_frames", resultFrames)
        put("frames_with_landmark_id_difference", differentIds)
        put("frames_with_usable_id_difference", differentUsableIds)
        put("invalid_coordinate_pairs", invalidCoordinatePairs)
        put("matched_points", points)
        put("coordinate_tolerance_px", MAX_PIXEL_DISTANCE)
        setNullable("max_distance_px", max.takeIf { points > 0 })
        setNullable("rms_distance_px", if (points > 0) sqrt(squaredDistance / points) else null)
        setNullable("distance_px", summarizePoseDistances(distances)?.toJson())
        put("joint_distances_px", JSONObject().apply {
            for ((id, values) in byJoint) put(id.toString(), summarizePoseDistances(values)?.toJson())
        })
        put("passed", verified)
    }

    companion object {
        private const val MAX_PIXEL_DISTANCE = 0.5
    }
}

internal data class PoseDistanceStats(val count: Int, val mean: Double, val median: Double, val p95: Double) {
    fun toJson() = JSONObject().apply {
        put("count", count)
        put("mean", mean)
        put("median", median)
        put("p95", p95)
    }
}

/** Verification is frame-capped and retains only scalar distances until export. */
internal fun summarizePoseDistances(values: List<Double>): PoseDistanceStats? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val middle = sorted.size / 2
    val median = if (sorted.size % 2 == 0) (sorted[middle - 1] + sorted[middle]) / 2 else sorted[middle]
    val p95Index = kotlin.math.ceil(sorted.size * 0.95).toInt() - 1
    return PoseDistanceStats(sorted.size, values.average(), median, sorted[p95Index])
}
