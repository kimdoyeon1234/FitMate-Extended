package com.fitmate.presentation.workout.pose

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.util.AtomicFile
import android.widget.TextView
import com.google.mediapipe.tasks.core.Delegate
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean

class PoseVideoBenchmarkActivity : Activity() {
    private val cancelled = AtomicBoolean()
    private var label: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        label = TextView(this).also { it.text = "영상 벤치마크 실행 중"; setContentView(it) }
        val id = intent.getStringExtra("run_id")
        if (id == null || !id.matches(Regex("[a-zA-Z0-9_-]{1,80}")) || !running.compareAndSet(false, true)) {
            finish()
            return
        }
        val model = intent.getStringExtra("model")
        val acceleration = intent.getStringExtra("acceleration")
        val mode = intent.getStringExtra("mode")
        val warmup = intent.getIntExtra("warmup_seconds", 10)
        val duration = intent.getIntExtra("measurement_seconds", 0)
        val hash = intent.getStringExtra("video_sha256")
        val context = applicationContext
        val folder = File(context.noBackupFilesDir, "pose-video")
        val worker = newPoseInferenceWorker()
        worker.execute {
            try {
                val run = PoseVideoBenchmark(context, File(folder, "input.mp4"), cancelled)
                    .run(id, model, acceleration, mode, warmup, duration, hash)
                val destination = AtomicFile(File(folder, "$id.json"))
                val output = destination.startWrite()
                try {
                    output.write(run.toString(2).toByteArray(Charsets.UTF_8))
                    destination.finishWrite(output)
                } catch (failure: Exception) {
                    destination.failWrite(output)
                    throw failure
                }
                runOnUiThread { label?.text = "영상 벤치마크: " + run.optString("status") }
            } finally {
                running.set(false)
                worker.shutdown()
            }
        }
    }

    override fun onDestroy() {
        cancelled.set(true)
        label = null
        super.onDestroy()
    }

    private companion object {
        val running = AtomicBoolean()
    }
}

private class PoseVideoBenchmark(
    private val context: android.content.Context,
    private val input: File,
    private val cancelled: AtomicBoolean
) {
    private val metrics = PoseMetrics()
    private val decoding = LatencyHistogram()
    private val copying = LatencyHistogram()
    private val rotation = LatencyHistogram()
    private val warmupDetection = DetectionDiagnostics()
    private var decoded = 0L
    private var dropped = 0L
    private var measuredFrom = 0L
    private var cpuStart = 0L
    private var firstMeasuredUs: Long? = null
    private var lastMeasuredUs: Long? = null
    private var firstOutputUs: Long? = null
    private var lastOutputUs: Long? = null
    private var outputFrames = 0L
    private var decodeName: String? = null

    fun run(id: String, modelName: String?, request: String?, modeName: String?,
        warmupSeconds: Int, durationSeconds: Int, hash: String?): JSONObject {
        val row = JSONObject().apply {
            put("schemaVersion", 2)
            put("schema_version", 2)
            put("experiment_id", id)
            put("started_at_utc", Instant.now().toString())
            put("device_model", Build.MODEL)
            put("android_version", Build.VERSION.RELEASE)
            put("android_api", Build.VERSION.SDK_INT)
            put("app_version", context.packageManager.getPackageInfo(context.packageName, 0).versionName)
            put("input_source", "video")
            put("measurement_method", "automatic")
            setNullable("video_sha256", hash?.takeIf { it.matches(Regex("[0-9a-f]{64}")) })
            setNullable("video_mode", modeName)
            setNullable("model", modelName)
            put("actual_backend_status", "unverified")
            put("warmup_target_seconds", warmupSeconds)
            setNullable("measurement_target_seconds", durationSeconds.takeIf { it > 0 })
        }
        var status = "failed"
        var reason: String? = null
        var stopped = 0L
        var cpuEnd = 0L
        var terminalThermal: Int? = null
        var terminalPss: Long? = null
        try {
            val model = PoseModel.valueOf(requireNotNull(modelName))
            val acceleration = PoseAcceleration.valueOf(requireNotNull(request))
            val mode = PoseVideoMode.valueOf(requireNotNull(modeName))
            require(warmupSeconds in 0..600 && durationSeconds in 0..3600)
            require(input.isFile) { "앱 전용 입력 영상이 없습니다." }
            row.put("requested_acceleration", acceleration.label(model))
            row.put("sdk_version", if (model == PoseModel.MEDIAPIPE_LITE) "0.10.35" else "18.0.0-beta5")
            row.put("adapter_input", if (model == PoseModel.MEDIAPIPE_LITE) "BitmapImageBuilder/VIDEO" else "InputImage.fromBitmap(rotation=0)/STREAM_MODE")
            val schedule = PoseVideoSchedule(warmupSeconds, durationSeconds)
            PoseVideoDecoder().use { decoder ->
                val info = decoder.open(input)
                row.put("video", JSONObject().apply {
                    put("mime", info.mime)
                    put("encoded_width", info.width)
                    put("encoded_height", info.height)
                    put("rotation_degrees", info.rotation)
                    setNullable("duration_us", info.durationUs)
                    setNullable("declared_fps", info.declaredFps)
                })
                val initialization = System.nanoTime()
                acceleration.create(model,
                    mediaPipe = { gpu -> MediaPipePoseDetector(context, if (gpu) Delegate.GPU else Delegate.CPU) },
                    mlKit = { gpu -> MlKitPoseDetector(if (gpu) PoseDetectorOptions.CPU_GPU else PoseDetectorOptions.CPU) }
                ).use { detector ->
                    row.put("initialization_ms", (System.nanoTime() - initialization) / 1_000_000.0)
                    try {
                        measure(decoder, detector, info, mode, schedule, row)
                    } finally {
                        stopped = System.nanoTime()
                        cpuEnd = Process.getElapsedCpuTime()
                        terminalThermal = thermal()
                        if (measuredFrom > 0L) terminalPss = pss()
                    }
                }
            }
            status = when {
                cancelled.get() -> "interrupted"
                metrics.snapshot(stopped).completed == 0L -> "failed"
                else -> "success"
            }
            reason = when (status) {
                "interrupted" -> "영상 실험 중단"
                "failed" -> "본 측정 구간에 정상 SDK 반환이 없습니다."
                else -> null
            }
        } catch (failure: Exception) {
            status = if (cancelled.get()) "interrupted" else "failed"
            reason = failure.message ?: failure.javaClass.simpleName
        } catch (failure: LinkageError) {
            reason = failure.javaClass.simpleName
        }
        if (measuredFrom > 0L) {
            metrics.stop(stopped)
            val snapshot = metrics.snapshot(stopped)
            val output = snapshot.toJson(cameraOnly = false)
            // The legacy camera metric retains its name and meaning in camera rows.
            output.put("frame_to_result_latency", output.remove("callback_to_result_latency"))
            row.put("metrics", output)
            row.setNullable("process_cpu_one_core_percent", processCpuPercent(cpuStart, cpuEnd, stopped - measuredFrom))
            row.setNullable("pss_end_kib", terminalPss)
        }
        row.put("status", status)
        row.setNullable("reason", reason)
        row.put("finished_at_utc", Instant.now().toString())
        row.setNullable("thermal_status_end", terminalThermal ?: thermal())
        row.put("decoded_frames", decoded)
        row.put("playback_dropped_frames", dropped)
        row.setNullable("playback_drop_percent", if (decoded > 0) dropped * 100.0 / decoded else null)
        row.setNullable("decoder_color", decodeName)
        row.setNullable("first_measured_pts_us", firstMeasuredUs)
        row.setNullable("last_measured_pts_us", lastMeasuredUs)
        row.setNullable("observed_decoded_fps", firstOutputUs?.let { first ->
            lastOutputUs?.takeIf { it > first }?.let { (outputFrames - 1) * 1_000_000.0 / (it - first) }
        })
        row.setNullable("video_decode_latency", decoding.snapshot()?.toJson())
        row.setNullable("image_copy_latency", copying.snapshot()?.toJson())
        row.setNullable("image_rotation_latency", rotation.snapshot()?.toJson())
        row.put("warmup_detection", warmupDetection.snapshot().toJson())
        return row
    }

    private fun measure(decoder: PoseVideoDecoder, detector: PoseDetector, info: PoseVideoInfo, mode: PoseVideoMode,
        schedule: PoseVideoSchedule, row: JSONObject) {
        var playbackStart = 0L
        var end = false
        while (!end && !cancelled.get()) {
            var bitmap: android.graphics.Bitmap? = null
            var frameStart = 0L
            var sdkMillis = 0L
            var warmup = false
            try {
                if (!decoder.next(cancelled::get) { image, pts, decodeNanos, format ->
                        val pos = schedule.positionUs(pts)
                        if (schedule.isFinished(pos)) {
                            end = true
                            return@next
                        }
                        outputFrames++
                        if (firstOutputUs == null) firstOutputUs = pos
                        lastOutputUs = pos
                        if (playbackStart == 0L) playbackStart = System.nanoTime()
                        warmup = schedule.isWarmup(pos)
                        sdkMillis = schedule.sdkMillis(pos)
                        if (!warmup && measuredFrom == 0L) {
                            val resourceStart = System.nanoTime()
                            row.setNullable("pss_start_kib", pss())
                            row.setNullable("thermal_status_start", thermal())
                            cpuStart = Process.getElapsedCpuTime()
                            measuredFrom = System.nanoTime()
                            playbackStart += measuredFrom - resourceStart
                            metrics.start(measuredFrom, trackStability = true)
                        }
                        val due = playbackStart + pos * 1_000
                        if (!warmup) {
                            decoded++
                            decoding.add(decodeNanos)
                            if (firstMeasuredUs == null) firstMeasuredUs = pos
                            lastMeasuredUs = pos
                        }
                        if (mode == PoseVideoMode.REALTIME) {
                            if (schedule.isLate(System.nanoTime() - due, info.declaredFps)) {
                                if (!warmup) dropped++
                                return@next
                            }
                            while (!cancelled.get() && System.nanoTime() < due) {
                                Thread.sleep(((due - System.nanoTime()) / 1_000_000L).coerceIn(1L, 20L))
                            }
                        }
                        if (cancelled.get()) return@next
                        frameStart = System.nanoTime()
                        decodeName = "YUV420 standard=" + format.videoInt(android.media.MediaFormat.KEY_COLOR_STANDARD) +
                            " range=" + format.videoInt(android.media.MediaFormat.KEY_COLOR_RANGE)
                        val raw = decoder.copyPixels(image, format)
                        if (!warmup) copying.add(System.nanoTime() - frameStart)
                        val rotateStart = System.nanoTime()
                        try {
                            bitmap = raw.uprightVideoFrame(info.rotation)
                        } finally {
                            if (bitmap !== raw) raw.recycle()
                        }
                        if (!warmup) rotation.add(if (info.rotation == 0) 0 else System.nanoTime() - rotateStart)
                    }) break
                val pixels = bitmap ?: continue
                val width = pixels.width
                val height = pixels.height
                val token = if (warmup) null else metrics.onReceive(frameStart, width, height)
                if (cancelled.get()) break
                metrics.event(token, PoseEvent.SUBMITTED)
                val frame = PoseFrame(outputFrames, sdkMillis, pixels)
                val result = try {
                    detector.detect(frame)
                } catch (failure: Exception) {
                    metrics.event(token, PoseEvent.ERROR)
                    throw failure
                }
                check(result.frameId == frame.id)
                val usable = result.landmarks.filter { it.isUsable(width, height) }
                val detection = when {
                    usable.isNotEmpty() -> PoseDetection.VALID
                    result.landmarks.isEmpty() -> PoseDetection.EMPTY
                    else -> PoseDetection.ALL_INVALID
                }
                val done = System.nanoTime()
                if (warmup) warmupDetection.record(detection, done)
                else {
                    if (detection == PoseDetection.EMPTY) metrics.event(token, PoseEvent.EMPTY)
                    metrics.onComplete(token, done - frameStart, usable.isNotEmpty(),
                        leftUsable = hasJoints(usable, 23), rightUsable = hasJoints(usable, 24),
                        completedAt = done, sdkNanos = frame.sdkNanos, usable = usable, width = width, height = height,
                        detection = detection)
                }
            } finally {
                bitmap?.let { if (!it.isRecycled) it.recycle() }
            }
        }
    }

    private fun hasJoints(points: List<PoseLandmark>, hip: Int) =
        points.any { it.id == hip } && points.any { it.id == hip + 2 } && points.any { it.id == hip + 4 }

    private fun pss() = runCatching { Debug.getPss().takeIf { it > 0 } }.getOrNull()
    private fun thermal(): Int? = if (Build.VERSION.SDK_INT >= 29) {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus
    } else null
}
