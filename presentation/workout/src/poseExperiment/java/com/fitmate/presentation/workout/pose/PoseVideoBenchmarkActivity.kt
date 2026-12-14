package com.fitmate.presentation.workout.pose

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.util.AtomicFile
import android.widget.TextView
import android.view.WindowManager
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class PoseVideoBenchmarkActivity : Activity() {
    private val cancelled = AtomicBoolean()
    private val stops = AtomicInteger()
    private var label: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        label = TextView(this).also { it.text = "영상 벤치마크 실행 중"; setContentView(it) }
        val id = intent.getStringExtra("run_id")
        if (id == null || !id.matches(Regex("[a-zA-Z0-9_-]{1,80}")) || !running.compareAndSet(false, true)) {
            finish()
            return
        }
        val model = intent.getStringExtra("model")
        val acceleration = intent.getStringExtra("acceleration")
        val mode = intent.getStringExtra("mode")
        val pipeline = intent.getStringExtra("pipeline") ?: PoseVideoPipeline.LEGACY.name
        val warmup = intent.getIntExtra("warmup_seconds", 10)
        val duration = intent.getIntExtra("measurement_seconds", 0)
        val hash = intent.getStringExtra("video_sha256")
        val trace = PoseJointTrace(intent.getBooleanExtra("compare_coordinates", false))
        val context = applicationContext
        val folder = File(context.noBackupFilesDir, "pose-video")
        val worker = newPoseInferenceWorker()
        worker.execute {
            try {
                val progress = AtomicFile(File(folder, "$id.progress.json"))
                val run = PoseVideoBenchmark(context, File(folder, "input.mp4"), cancelled, trace) { state ->
                    progress.writeAtomically { it.write(state.toString().toByteArray(Charsets.UTF_8)) }
                }.run(id, model, acceleration, mode, warmup, duration, hash, pipeline)
                run.put("activity_stops", stops.get())
                if (intent.getBooleanExtra("compare_coordinates", false) && run.optString("status") == "success") {
                    try {
                        AtomicFile(File(folder, "$id.joints")).writeAtomically(trace::writeCoordinates)
                    } catch (failure: Exception) {
                        run.put("coordinate_trace_error", failure.javaClass.simpleName)
                    }
                }
                AtomicFile(File(folder, "$id.json")).writeAtomically { it.write(run.toString(2).toByteArray(Charsets.UTF_8)) }
                progress.delete()
                runOnUiThread {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    label?.text = "영상 벤치마크: " + run.optString("status")
                }
            } finally {
                running.set(false)
                worker.shutdown()
            }
        }
    }

    override fun onStop() {
        stops.incrementAndGet()
        super.onStop()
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
    private val cancelled: AtomicBoolean,
    private val jointTrace: PoseJointTrace = PoseJointTrace(false),
    private val checkpoint: ((JSONObject) -> Unit)? = null
) {
    private val candidateSequence = PoseFrameSequence()
    private val completedSequence = PoseFrameSequence()
    private var checkpointNumber = 0
    private var lastCheckpointNanos = 0L

    private fun progress(phase: String, force: Boolean = false) {
        val save = checkpoint ?: return
        val now = System.nanoTime()
        if (!force && now - lastCheckpointNanos < 5_000_000_000L) return
        lastCheckpointNanos = now
        save(JSONObject().apply {
            put("sequence", ++checkpointNumber)
            put("phase", phase)
            put("completed_frames", completedSequence.count)
            put("candidate_frames", candidateSequence.count)
            put("playback_dropped_frames", dropped)
            if (measuredFrom > 0L) {
                val snapshot = metrics.snapshot(now)
                put("valid_frames", snapshot.valid)
                put("measurement_seconds_at_checkpoint", snapshot.elapsed)
            }
        })
    }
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
    private val equivalence = PoseOutputComparison()

    fun run(id: String, modelName: String?, request: String?, modeName: String?,
        warmupSeconds: Int, durationSeconds: Int, hash: String?, pipelineName: String): JSONObject {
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
            put("pipeline", pipelineName)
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
        var terminalDiagnostics: JSONObject? = null
        try {
            progress("initializing", force = true)
            val model = PoseModel.valueOf(requireNotNull(modelName))
            val acceleration = PoseAcceleration.valueOf(requireNotNull(request))
            val mode = PoseVideoMode.valueOf(requireNotNull(modeName))
            val pipeline = PoseVideoPipeline.valueOf(pipelineName)
            require(!pipeline.verifies ||
                (mode == PoseVideoMode.THROUGHPUT && warmupSeconds in 0..10 && durationSeconds in 1..10)) {
                "동등성 검증은 짧은 최대 처리량 구간(측정 1~10초)을 사용하세요."
            }
            require(warmupSeconds in 0..600 && durationSeconds in 0..3600)
            require(input.isFile) { "앱 전용 입력 영상이 없습니다." }
            row.put("requested_acceleration", acceleration.label(model))
            row.put("sdk_version", model.sdkVersion)
            row.put("adapter_input", if (model.isMediaPipe) "BitmapImageBuilder/VIDEO" else "InputImage.fromBitmap(rotation=0)/STREAM_MODE")
            fun createDetector() = acceleration.createDetector(context, model)
            val reference = if (pipeline.verifies) {
                row.put("verification_method", "separate_sequential_sessions")
                val frames = mutableMapOf<Long, Pair<Long, PoseResult>>()
                val referenceRunner = PoseVideoBenchmark(context, input, cancelled)
                PoseVideoDecoder().use { decoder ->
                    val info = decoder.open(input)
                    createDetector().use { detector ->
                        referenceRunner.measure(decoder, detector, info, mode,
                            PoseVideoSchedule(warmupSeconds, durationSeconds), PoseVideoPipeline.LEGACY, JSONObject()) { result, pts, _, _ ->
                            check(frames.size < 1_200) { "검증 프레임 수 제한을 초과했습니다." }
                            frames[result.frameId] = pts to result
                        }
                    }
                }
                frames
            } else null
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
                progress("initializing", force = true)
                createDetector().use { detector ->
                    progress("streaming", force = true)
                    row.put("initialization_ms", (System.nanoTime() - initialization) / 1_000_000.0)
                    try {
                        measure(decoder, detector, info, mode, schedule, pipeline, row) { result, pts, width, height ->
                            if (reference != null) {
                                val (expectedPts, expected) = checkNotNull(reference.remove(result.frameId))
                                check(expectedPts == pts) { "비교 프레임의 원본 PTS가 일치하지 않습니다." }
                                equivalence.recordLandmarks(expected, result, width, height)
                            }
                        }
                        check(cancelled.get() || reference.isNullOrEmpty()) { "비교 대상 프레임이 남았습니다." }
                    } finally {
                        stopped = System.nanoTime()
                        cpuEnd = Process.getElapsedCpuTime()
                        terminalThermal = thermal()
                        terminalDiagnostics = deviceDiagnostics()
                        if (measuredFrom > 0L) terminalPss = pss()
                    }
                }
            }
            status = when {
                cancelled.get() -> "interrupted"
                pipeline.verifies && !equivalence.verified -> "failed"
                metrics.snapshot(stopped).completed == 0L -> "failed"
                else -> "success"
            }
            reason = when (status) {
                "interrupted" -> "영상 실험 중단"
                "failed" -> if (!pipeline.verifies || equivalence.verified) "본 측정 구간에 정상 SDK 반환이 없습니다."
                    else "픽셀 또는 랜드마크 동등성 기준을 충족하지 못했습니다."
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
        row.setNullable("device_diagnostics_end", terminalDiagnostics)
        row.put("decoded_frames", decoded)
        row.put("candidate_sequence", candidateSequence.toJson())
        row.put("completed_sequence", completedSequence.toJson())
        row.put("joint_quality", jointTrace.summary())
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
        if (PoseVideoPipeline.entries.any { it.name == pipelineName && it.verifies }) {
            row.put("output_comparison", equivalence.toJson())
        }
        return row
    }

    private fun measure(decoder: PoseVideoDecoder, detector: PoseDetector, info: PoseVideoInfo,
        mode: PoseVideoMode, schedule: PoseVideoSchedule, pipeline: PoseVideoPipeline, row: JSONObject,
        onResult: (PoseResult, Long, Int, Int) -> Unit) {
        var playbackStart = 0L
        var end = false
        while (!end && !cancelled.get()) {
            var bitmap: android.graphics.Bitmap? = null
            var framePts = 0L
            var frameStart = 0L
            var sdkMillis = 0L
            var warmup = false
            try {
                if (!decoder.next(cancelled::get) { image, pts, decodeNanos, format ->
                        framePts = pts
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
                            row.put("device_diagnostics_start", deviceDiagnostics())
                            cpuStart = Process.getElapsedCpuTime()
                            measuredFrom = System.nanoTime()
                            playbackStart += measuredFrom - resourceStart
                            metrics.start(measuredFrom, trackStability = true)
                        }
                        progress("streaming")
                        val due = playbackStart + pos * 1_000
                        if (!warmup) {
                            decoded++
                            candidateSequence.record(outputFrames, pts)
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
                        val raw = decoder.copyPixels(image, format, optimized = pipeline.optimized)
                        if (!warmup) copying.add(System.nanoTime() - frameStart)
                        val rotateStart = System.nanoTime()
                        try {
                            bitmap = raw.uprightPoseFrame(info.rotation)
                        } finally {
                            if (bitmap !== raw) raw.recycle()
                        }
                        if (!warmup) rotation.add(if (info.rotation == 0) 0 else System.nanoTime() - rotateStart)
                        if (pipeline.verifies) {
                            val original = decoder.copyPixels(image, format, optimized = false)
                            val expected = try {
                                original.uprightPoseFrame(info.rotation)
                            } catch (failure: Exception) {
                                original.recycle()
                                throw failure
                            }
                            try {
                                equivalence.recordPixels(checkNotNull(bitmap).sameAs(expected))
                            } finally {
                                expected.recycle()
                                if (expected !== original) original.recycle()
                            }
                        }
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
                onResult(result, framePts, width, height)
                val usable = result.landmarks.filter { it.isUsable(width, height) }
                val detection = when {
                    usable.isNotEmpty() -> PoseDetection.VALID
                    result.landmarks.isEmpty() -> PoseDetection.EMPTY
                    else -> PoseDetection.ALL_INVALID
                }
                val done = System.nanoTime()
                if (warmup) warmupDetection.record(detection, done)
                else {
                    completedSequence.record(result.frameId, framePts)
                    jointTrace.record(result, framePts, width, height)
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

    private fun deviceDiagnostics() = JSONObject().apply {
        val power = context.getSystemService(PowerManager::class.java)
        setNullable("interactive", power?.isInteractive)
        setNullable("power_save", power?.isPowerSaveMode)
        setNullable("keyguard_locked", context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked)
        setNullable("art_gc_count", Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull())
        setNullable("art_gc_time_ms", Debug.getRuntimeStat("art.gc.gc-time")?.toLongOrNull())
        setNullable("native_heap_allocated_bytes", Debug.getNativeHeapAllocatedSize())
    }

    private fun pss() = runCatching { Debug.getPss().takeIf { it > 0 } }.getOrNull()
    private fun thermal(): Int? = if (Build.VERSION.SDK_INT >= 29) {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus
    } else null
}

private inline fun AtomicFile.writeAtomically(write: (java.io.OutputStream) -> Unit) {
    val output = startWrite()
    try {
        write(output)
        finishWrite(output)
    } catch (failure: Exception) {
        failWrite(output)
        throw failure
    }
}
