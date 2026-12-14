package com.fitmate.presentation.workout.pose

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/** Fixed cohort for both SDKs, using the published BlazePose left/right indices. */
internal val comparisonJointIds = intArrayOf(11, 12, 13, 14, 15, 16, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32)

internal class PoseFrameSequence {
    private val digest = MessageDigest.getInstance("SHA-256")
    private val pair = ByteBuffer.allocate(16)
    private var lastId = 0L
    private var lastPts: Long? = null
    var count = 0L
        private set
    var monotonicPts = true
        private set

    fun record(id: Long, pts: Long) {
        check(id > lastId)
        if (lastPts?.let { pts < it } == true) monotonicPts = false
        lastId = id
        lastPts = pts
        count++
        pair.clear()
        pair.putLong(id).putLong(pts)
        digest.update(pair.array())
    }

    fun toJson() = JSONObject().apply {
        put("frames", count)
        put("monotonic_raw_pts", monotonicPts)
        put("sha256_be_int64_frame_id_pts_us", digest.digest().joinToString("") { "%02x".format(it) })
    }
}

/** Coordinate samples stay in app-private storage and are consumed by local aggregation only. */
internal class PoseJointTrace(private val compareCoordinates: Boolean) {
    private val geometric = LongArray(33)
    private val usable = LongArray(33)
    private val points = arrayOfNulls<PoseLandmark>(33)
    private val record = ByteBuffer.allocate(16 + comparisonJointIds.size * 8).order(ByteOrder.LITTLE_ENDIAN)
    private val coordinates = if (compareCoordinates) ByteArrayOutputStream(230_000) else null
    private var completed = 0L
    private var capped = false

    fun record(result: PoseResult, pts: Long, width: Int, height: Int) {
        completed++
        points.fill(null)
        for (point in result.landmarks) {
            if (point.id in points.indices) points[point.id] = point
        }
        for ((id, point) in points.withIndex()) {
            if (point != null && point.inFrame(width, height)) {
                geometric[id]++
                if (point.isUsable(width, height)) usable[id]++
            }
        }
        val output = coordinates ?: return
        if (completed > 5_000L) {
            capped = true
            return
        }
        record.clear()
        record.putLong(result.frameId).putLong(pts)
        for (joint in comparisonJointIds) {
            val point = points[joint]?.takeIf { it.inFrame(width, height) }
            record.putFloat(point?.xPixels ?: Float.NaN).putFloat(point?.yPixels ?: Float.NaN)
        }
        output.write(record.array())
    }

    fun writeCoordinates(output: java.io.OutputStream) {
        coordinates?.writeTo(output)
    }

    fun summary() = JSONObject().apply {
        put("completed", completed)
        put("geometric_joint_counts", JSONArray(geometric.toList()))
        put("sdk_usable_joint_counts", JSONArray(usable.toList()))
        put("coordinate_trace_capped", capped)
    }

    private fun PoseLandmark.inFrame(width: Int, height: Int) =
        xPixels >= 0 && xPixels < width && yPixels >= 0 && yPixels < height
}
