package com.fitmate.presentation.workout.pose

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

internal const val BENCHMARK_WARMUP_SECONDS = 10
internal const val BENCHMARK_SAMPLE_SECONDS = 60
internal const val BENCHMARK_REPETITIONS = 5
private const val NANOS_PER_SECOND = 1_000_000_000L

internal enum class BenchmarkPhase(val label: String) {
    ENGINE("엔진 초기화"), FIRST_FRAME("첫 결과 대기"), WARMUP("워밍업"), MEASURING("측정 중")
}

internal class BenchmarkFirstFrame(private val requestedAt: Long) {
    val time = AtomicLong()

    fun accept(now: Long) {
        if (now > requestedAt && time.get() == 0L) time.compareAndSet(0L, now)
    }
}

internal enum class BenchmarkOutcome(val label: String) {
    SUCCESS("완료"), FAILED("실패"), INTERRUPTED("중단")
}

internal enum class MeasurementMode { MANUAL, AUTOMATIC }

internal data class BenchmarkProgress(
    val round: Int,
    val totalRounds: Int,
    val phase: BenchmarkPhase,
    val remainingSeconds: Int
)

internal data class BenchmarkCondition(
    val model: String?,
    val requestedAcceleration: String?,
    val lens: String?,
    val detailedTiming: Boolean,
    val startup: () -> Pair<Double?, Double?>,
    val engineTimes: () -> PoseEngineTimes?,
    val rotationMode: CameraPoseRotation? = null
)

internal data class BenchmarkWindow(val start: Long, val durationSeconds: Int) {
    val end = start + durationSeconds * NANOS_PER_SECOND

    fun remaining(now: Long): Int =
        ((end - now).coerceIn(0L, durationSeconds * NANOS_PER_SECOND) + NANOS_PER_SECOND - 1)
            .div(NANOS_PER_SECOND).toInt()
}

private data class BenchmarkResources(
    val monotonicNanos: Long,
    val processCpuMillis: Long,
    val pssKiB: Long?,
    val thermalStatus: Int?
)

internal fun processCpuPercent(startCpuMs: Long, endCpuMs: Long, elapsedNanos: Long): Double? =
    if (elapsedNanos > 0L && endCpuMs >= startCpuMs) {
        (endCpuMs - startCpuMs) * 100_000_000.0 / elapsedNanos
    } else null

internal data class SavedPoseRun(
    val id: String,
    val date: String,
    val model: String,
    val request: String,
    val mode: String,
    val status: String,
    val quality: String?
)

internal data class ArchiveEntry(val id: String, val json: String)

internal fun encodePoseArchive(entries: List<ArchiveEntry>, selected: Set<String>?): String =
    entries.asSequence().filter { selected == null || it.id in selected }
        .joinToString(",\n", "{\"schemaVersion\":2,\"schema_version\":2,\"runs\":[\n", "\n]}") { it.json }

internal class PoseBenchmark(
    private val context: Context,
    private val scope: CoroutineScope,
    private val metrics: PoseMetrics,
    private val publishFinalSnapshot: (PoseMetricsSnapshot) -> Unit
) {
    // v1 저장소의 원본 항목은 그대로 유지한다.
    private val store = context.getSharedPreferences("pose_benchmark_v1", Context.MODE_PRIVATE)
    private var job: Job? = null
    private var runGeneration = 0L
    private val active = ActiveAttempt<Attempt>()

    var progress by mutableStateOf<BenchmarkProgress?>(null)
        private set
    var mode by mutableStateOf<MeasurementMode?>(null)
        private set
    var outcome by mutableStateOf<BenchmarkOutcome?>(null)
        private set
    var history by mutableStateOf(readHistory())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val isRunning: Boolean get() = mode != null
    val measuringManually: Boolean get() = mode == MeasurementMode.MANUAL

    private data class Attempt(
        val key: String,
        val condition: BenchmarkCondition,
        val row: JSONObject,
        val round: Int,
        val options: BenchmarkOptions?,
        val createdNanos: Long,
        var started: BenchmarkResources? = null,
        var resolution: String? = null,
        var signal: BenchmarkRoundSignal? = null,
        var warmupFinished: Long? = null,
        var frozenSnapshot: PoseMetricsSnapshot? = null
    )

    fun resetDisplay() {
        if (isRunning) return
        outcome = null
        message = null
    }

    fun startManual(condition: BenchmarkCondition) {
        if (isRunning) return
        resetDisplay()
        val attempt = newAttempt(UUID.randomUUID().toString(), 1, condition, null, MeasurementMode.MANUAL)
        active.begin(attempt)
        mode = MeasurementMode.MANUAL
        beginMeasurement(attempt, null, null)
    }

    fun finishManual() {
        if (!measuringManually) return
        finish(BenchmarkOutcome.SUCCESS, null)
    }

    fun start(
        condition: BenchmarkCondition,
        options: BenchmarkOptions,
        prepareRound: suspend () -> Boolean,
        armFirstFrame: (BenchmarkRoundSignal) -> Unit
    ) {
        if (isRunning) return
        resetDisplay()
        mode = MeasurementMode.AUTOMATIC
        val series = UUID.randomUUID().toString()
        val generation = ++runGeneration
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                for (round in 1..options.repetitions) {
                    metrics.reset()
                    publishFinalSnapshot(metrics.snapshot(System.nanoTime()))
                    val attempt = newAttempt(series, round, condition, options, MeasurementMode.AUTOMATIC)
                    active.begin(attempt)
                    if (options.recreateBeforeRound(cameraOnly = condition.model == null)) {
                        progress = BenchmarkProgress(round, options.repetitions, BenchmarkPhase.ENGINE,
                            ((condition.engineTimes()?.initializationLimitMs ?: POSE_INITIALIZATION_LIMIT_MS) / 1_000).toInt())
                        if (!prepareRound()) {
                            finish(BenchmarkOutcome.FAILED, "회차별 엔진을 준비하지 못했어요.", abandonSeries = true)
                            break
                        }
                    }
                    val requested = System.nanoTime()
                    val signal = BenchmarkRoundSignal(requested, options.warmup, condition.model == null)
                    attempt.signal = signal
                    armFirstFrame(signal)
                    val waitingWindow = BenchmarkWindow(requested, POSE_WARMUP_WAIT_SECONDS)
                    val warmupStart = withTimeoutOrNull(POSE_WARMUP_WAIT_SECONDS * 1_000L) {
                        while (signal.start == 0L) {
                            progress = BenchmarkProgress(round, options.repetitions,
                                BenchmarkPhase.FIRST_FRAME, waitingWindow.remaining(System.nanoTime()))
                            delay(100)
                        }
                        signal.start
                    } ?: signal.start.takeIf { it > 0L }
                    if (warmupStart == null) {
                        finish(BenchmarkOutcome.FAILED, warmupFailure(condition, options), abandonSeries = true)
                        break
                    }
                    val warmupWindow = BenchmarkWindow(warmupStart, BENCHMARK_WARMUP_SECONDS)
                    waitFor(attempt, BenchmarkPhase.WARMUP, warmupWindow)
                    attempt.warmupFinished = warmupWindow.end
                    val pss = withContext(Dispatchers.IO) { readPss() }
                    val window = checkNotNull(beginMeasurement(attempt, pss, BENCHMARK_SAMPLE_SECONDS))
                    waitFor(attempt, BenchmarkPhase.MEASURING, window)
                    val end = resources(null)
                    metrics.stop(window.end)
                    val snapshot = metrics.snapshot(window.end)
                    attempt.frozenSnapshot = snapshot
                    val endPss = withContext(Dispatchers.IO) { readPss() }
                    val termination = when {
                        snapshot.resolutionChanged || attempt.resolution != snapshot.resolution ->
                            BenchmarkOutcome.INTERRUPTED to "측정 중 분석 해상도가 변경됐어요."
                        snapshot.received == 0L || (condition.model != null && snapshot.completed == 0L) ->
                            BenchmarkOutcome.FAILED to "측정 구간에 프레임 또는 정상 모델 반환이 없었어요."
                        else -> BenchmarkOutcome.SUCCESS to null
                    }
                    finish(termination.first, termination.second, end.copy(pssKiB = endPss), snapshot,
                        abandonSeries = termination.first != BenchmarkOutcome.SUCCESS)
                    if (termination.first != BenchmarkOutcome.SUCCESS) break
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                finish(BenchmarkOutcome.FAILED, "벤치마크를 진행할 수 없어요.", abandonSeries = true)
            } finally {
                if (runGeneration == generation) {
                    progress = null
                    mode = null
                }
            }
        }
    }

    private fun warmupFailure(condition: BenchmarkCondition, options: BenchmarkOptions): String = when {
        condition.model == null -> "카메라 프레임 대기 시간 초과"
        options.warmup == WarmupPolicy.AFTER_VALID_POSE -> "첫 유효 자세 검출 대기 시간 초과"
        else -> "첫 SDK 정상 반환 대기 시간 초과"
    }

    private fun beginMeasurement(attempt: Attempt, pss: Long?, seconds: Int?): BenchmarkWindow? {
        attempt.resolution = metrics.snapshot(System.nanoTime()).resolution
        val start = resources(pss)
        attempt.started = start
        attempt.row.put("measurement_started_at_utc", Instant.now().toString())
        val window = seconds?.let { BenchmarkWindow(start.monotonicNanos, it) }
        metrics.start(start.monotonicNanos, window?.end, trackStability = true)
        if (window == null) publishFinalSnapshot(metrics.snapshot(start.monotonicNanos))
        return window
    }

    private suspend fun waitFor(attempt: Attempt, phase: BenchmarkPhase, window: BenchmarkWindow) {
        val total = checkNotNull(attempt.options).repetitions
        while (true) {
            val remaining = window.remaining(System.nanoTime())
            if (remaining == 0) return
            progress = BenchmarkProgress(attempt.round, total, phase, remaining)
            delay(((window.end - System.nanoTime() + 999_999) / 1_000_000).coerceIn(1L, 200L))
        }
    }

    fun stop(reason: String, failed: Boolean = false) {
        runGeneration++
        job?.cancel()
        job = null
        finish(if (failed) BenchmarkOutcome.FAILED else BenchmarkOutcome.INTERRUPTED, reason, abandonSeries = true)
        progress = null
        mode = null
    }

    fun recordInitializationFailure(condition: BenchmarkCondition, reason: String) {
        if (isRunning) return
        active.begin(newAttempt(UUID.randomUUID().toString(), 1, condition, null, null))
        finish(BenchmarkOutcome.FAILED, reason)
    }

    private fun newAttempt(
        series: String,
        round: Int,
        condition: BenchmarkCondition,
        options: BenchmarkOptions?,
        method: MeasurementMode?
    ): Attempt {
        val key = "$series-$round"
        val createdNanos = System.nanoTime()
        @Suppress("DEPRECATION")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        val row = JSONObject().apply {
            put("schemaVersion", 2)
            put("schema_version", 2)
            put("series_id", series)
            put("experiment_id", key)
            put("round", round)
            put("repetitions", options?.repetitions ?: 1)
            put("started_at_utc", Instant.now().toString())
            setNullable("device_model", Build.MODEL)
            setNullable("android_version", Build.VERSION.RELEASE)
            put("android_api", Build.VERSION.SDK_INT)
            put("abis", JSONArray(Build.SUPPORTED_ABIS.toList()))
            setNullable("app_version", version)
            setNullable("model", condition.model)
            setNullable("sdk_version", PoseModel.entries.firstOrNull { it.name == condition.model }?.sdkVersion)
            put("mode", if (condition.model == null) "camera_only" else "pose")
            put("measurement_method", method?.name?.lowercase(Locale.ROOT) ?: "initialization")
            put("detailed_timing", condition.detailedTiming)
            setNullable("rotation_mode", condition.rotationMode?.name?.lowercase(Locale.ROOT))
            setNullable("requested_acceleration", condition.requestedAcceleration)
            put("actual_backend_status", if (condition.model == null) "not_applicable" else "unverified")
            setNullable("lens", condition.lens)
            setNullable("engine_reuse_policy", options?.reuse?.name?.lowercase(Locale.ROOT)?.takeIf { condition.model != null })
            setNullable("warmup_policy", options?.let {
                if (condition.model == null) "first_camera_frame" else it.warmup.name.lowercase(Locale.ROOT)
            })
            setNullable("warmup_target_seconds", options?.let { BENCHMARK_WARMUP_SECONDS })
            setNullable("warmup_wait_limit_seconds", options?.let { POSE_WARMUP_WAIT_SECONDS })
            setNullable("measurement_target_seconds", options?.let { BENCHMARK_SAMPLE_SECONDS })
            put("status", "running")
        }
        store.edit().putString(key, row.toString()).apply()
        return Attempt(key, condition, row, round, options, createdNanos)
    }

    private fun finish(
        terminal: BenchmarkOutcome,
        reason: String?,
        end: BenchmarkResources = resources(null),
        frozen: PoseMetricsSnapshot? = null,
        abandonSeries: Boolean = false
    ) {
        val attempt = active.take() ?: return
        if (measuringManually) mode = null
        val started = attempt.started
        val snapshot = if (started == null) null else frozen ?: attempt.frozenSnapshot ?: run {
            metrics.stop(end.monotonicNanos)
            metrics.snapshot(end.monotonicNanos)
        }
        if (snapshot != null) publishFinalSnapshot(snapshot)
        val engine = attempt.condition.engineTimes()
        val (initialization, first) = attempt.condition.startup()
        val warmup = attempt.signal?.snapshot()
        attempt.row.apply {
            put("status", terminal.name.lowercase(Locale.ROOT))
            put("finished_at_utc", Instant.now().toString())
            setNullable("reason", reason)
            setNullable("resolution", attempt.resolution ?: metrics.snapshot(end.monotonicNanos).resolution)
            setNullable("initialization_ms", engine?.initializationMillis ?: initialization)
            setNullable("first_result_ms", first)
            setNullable("first_sdk_return_ms", engine?.firstInferenceMillis)
            setNullable("first_valid_detection_ms", engine?.firstValidMillis)
            setNullable("engine_timestamps_elapsed_ms", engine?.toJson())
            setNullable("engine_selected_relative_to_attempt_ms", engine?.let { (it.selected - attempt.createdNanos) / 1_000_000.0 })
            setNullable("warmup_wait_started_elapsed_ms", warmup?.let { (it.requestedAt - attempt.createdNanos) / 1_000_000.0 })
            setNullable("attempt_finished_elapsed_ms", (end.monotonicNanos - attempt.createdNanos) / 1_000_000.0)
            setNullable("warmup_success", attempt.options?.let { attempt.warmupFinished != null })
            setNullable("warmup_observed_seconds", attempt.signal?.start?.takeIf { it > 0 }?.let {
                ((attempt.warmupFinished ?: end.monotonicNanos) - it).coerceIn(0, BENCHMARK_WARMUP_SECONDS * NANOS_PER_SECOND) / 1_000_000_000.0
            })
            setNullable("wait_for_warmup_ms", warmup?.let {
                ((attempt.signal?.start?.takeIf { value -> value > 0 } ?: end.monotonicNanos) - it.requestedAt) / 1_000_000.0
            })
            val usesModel = attempt.condition.model != null
            setNullable("waiting_detection", warmup?.waiting?.toJson()?.takeIf { usesModel })
            setNullable("warmup_detection", warmup?.warmup?.toJson()?.takeIf { usesModel })
            setNullable("warmup_valid_percent", warmup?.warmup?.validPercent())
            setNullable("round_first_normal_return_elapsed_ms", warmup?.firstReturn?.let {
                (it - warmup.requestedAt) / 1_000_000.0
            })
            setNullable("round_first_valid_wait_ms", warmup?.firstValid?.let { (it - warmup.requestedAt) / 1_000_000.0 })
            setNullable("warmup_started_elapsed_ms", attempt.signal?.start?.takeIf { it > 0 }?.let {
                (it - checkNotNull(warmup).requestedAt) / 1_000_000.0
            })
            setNullable("warmup_finished_elapsed_ms", attempt.warmupFinished?.let {
                (it - checkNotNull(warmup).requestedAt) / 1_000_000.0
            })
            setNullable("measurement_started_elapsed_ms", started?.let { (it.monotonicNanos - attempt.createdNanos) / 1_000_000.0 })
            setNullable("measurement_ended_elapsed_ms", snapshot?.let {
                (checkNotNull(started).monotonicNanos - attempt.createdNanos) / 1_000_000.0 + it.elapsed * 1_000.0
            })
            setNullable("measurement_started_since_selection_ms", started?.let { whenSelected(it.monotonicNanos, engine) })
            setNullable("measurement_ended_since_selection_ms", snapshot?.let {
                val start = checkNotNull(started).monotonicNanos
                whenSelected(start + (snapshot.elapsed * 1_000_000_000L).toLong(), engine)
            })
            put("not_run_rounds", JSONArray(if (abandonSeries) attempt.options?.remainingAfter(attempt.round)
                .orEmpty() else emptyList<Int>()))
            setNullable("valid_detection_quality", snapshot?.let {
                if (attempt.condition.model == null) "not_applicable"
                else if (it.valid == 0L) "no_valid_detection" else "valid_detection_observed"
            })
            setNullable("thermal_status_start", started?.thermalStatus)
            setNullable("thermal_status_end", end.thermalStatus)
            setNullable("pss_start_kib", started?.pssKiB)
            setNullable("pss_end_kib", end.pssKiB.takeIf { started != null })
            setNullable("process_cpu_one_core_percent", started?.let {
                processCpuPercent(it.processCpuMillis, end.processCpuMillis, end.monotonicNanos - it.monotonicNanos)
            })
            setNullable("process_cpu_window_ms", started?.let { (end.monotonicNanos - it.monotonicNanos) / 1_000_000.0 })
            setNullable("metrics", snapshot?.toJson(attempt.condition.model == null))
        }
        store.edit().putString(attempt.key, attempt.row.toString()).apply()
        history = readHistory()
        outcome = terminal
        message = if (terminal == BenchmarkOutcome.SUCCESS && snapshot?.valid == 0L && attempt.condition.model != null) {
            "완료 기록 저장 · 유효 검출 0건"
        } else if (reason != null) "${terminal.label} 기록 저장 · $reason" else "${terminal.label} 기록 저장"
    }

    private fun whenSelected(now: Long, engine: PoseEngineTimes?): Double? =
        engine?.let { (now - it.selected) / 1_000_000.0 }

    private fun entries(): List<ArchiveEntry> =
        store.all.mapNotNull { (id, raw) -> (raw as? String)?.let { ArchiveEntry(id, it) } }

    private fun readHistory(): List<SavedPoseRun> =
        entries().mapNotNull { entry ->
            runCatching {
                val row = JSONObject(entry.json)
                val status = row.optString("status")
                SavedPoseRun(entry.id, row.optString("started_at_utc"), row.optString("model").takeUnless { row.isNull("model") } ?: "카메라만",
                    row.optString("requested_acceleration").takeUnless { row.isNull("requested_acceleration") } ?: "—",
                    row.optString("measurement_method", "automatic"),
                    if (status == "running") "interrupted" else status,
                    row.optString("valid_detection_quality").takeUnless { row.isNull("valid_detection_quality") })
            }.getOrNull()
        }.sortedWith(compareByDescending<SavedPoseRun> { it.date }.thenBy { it.id })

    fun export(uri: Uri, selected: Set<String>?) {
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    val rows = entries().sortedBy { it.id }.map { entry ->
                        val row = JSONObject(entry.json)
                        if (row.optInt("schemaVersion") == 2 && row.optString("status") == "running") {
                            row.put("status", "interrupted")
                            row.put("reason", "프로세스 종료 전 최종 결과를 저장하지 못했습니다.")
                            entry.copy(json = row.toString())
                        } else entry
                    }
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use {
                        it.write(encodePoseArchive(rows, selected))
                    }
                }
                "벤치마크 JSON 저장 완료"
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                "벤치마크 JSON을 저장할 수 없어요."
            }
        }
    }

    private fun resources(pss: Long?) = BenchmarkResources(
        System.nanoTime(), Process.getElapsedCpuTime(), pss,
        if (Build.VERSION.SDK_INT >= 29) context.getSystemService(PowerManager::class.java)?.currentThermalStatus else null
    )

    private fun readPss(): Long? = runCatching { Debug.getPss().takeIf { it > 0 } }.getOrNull()
}

private fun PoseEngineTimes.toJson() = JSONObject().apply {
    put("selected_elapsed_ms", 0)
    setNullable("submitted_elapsed_ms", submitted?.let { (it - selected) / 1_000_000.0 })
    setNullable("worker_started_elapsed_ms", workerStarted?.let { (it - selected) / 1_000_000.0 })
    setNullable("sdk_create_started_elapsed_ms", sdkCreateStarted?.let { (it - selected) / 1_000_000.0 })
    setNullable("sdk_created_elapsed_ms", sdkCreated?.let { (it - selected) / 1_000_000.0 })
    setNullable("first_sdk_call_elapsed_ms", firstSdkCall?.let { (it - selected) / 1_000_000.0 })
    setNullable("first_normal_return_elapsed_ms", firstNormalReturn?.let { (it - selected) / 1_000_000.0 })
    setNullable("first_valid_elapsed_ms", firstValid?.let { (it - selected) / 1_000_000.0 })
    setNullable("worker_queue_ms", queueMillis)
    put("initialization_limit_ms", initializationLimitMs)
}

private fun DetectionSummary.validPercent(): Double? = if (normal == 0L) null else valid * 100.0 / normal

internal fun DetectionSummary.toJson() = JSONObject().apply {
    put("normal_sdk_returns", normal)
    put("empty_poses", empty)
    put("all_landmarks_invalid", invalid)
    put("valid_detections", valid)
    put("preview_mapping_failures", mapFailures)
    put("longest_consecutive_empty_poses", longestEmpty)
    put("longest_consecutive_loss_frames", longestLoss)
    put("longest_loss_span_ms", longestLossMillis)
    setNullable("valid_percent", validPercent())
}

internal fun JSONObject.setNullable(name: String, value: Any?) {
    put(name, value ?: JSONObject.NULL)
}

internal fun LatencyStats.toJson() = JSONObject().apply {
    put("mean_ms", mean)
    put("p50_ms", median)
    put("p95_ms", p95)
    put("p99_ms", p99)
}

internal fun PoseMetricsSnapshot.toJson(cameraOnly: Boolean) = JSONObject().apply {
    put("measurement_seconds", elapsed)
    put("received_frames", received)
    put("completed_frames", completed)
    put("valid_frames", valid)
    put("left_required_joint_frames", left)
    put("right_required_joint_frames", right)
    setNullable("left_required_joint_percent", if (!cameraOnly && completed > 0) left * 100.0 / completed else null)
    setNullable("right_required_joint_percent", if (!cameraOnly && completed > 0) right * 100.0 / completed else null)
    setNullable("received_fps", receivedFps)
    setNullable("completed_fps", completedFps)
    setNullable("valid_fps", validFps)
    setNullable("callback_to_result_latency", totalLatency?.toJson())
    setNullable("sdk_latency", sdkLatency?.toJson())
    val busy = events[PoseEvent.BUSY] ?: 0
    val submitted = events[PoseEvent.SUBMITTED] ?: 0L
    setNullable("submitted_frames", submitted.takeUnless { cameraOnly })
    setNullable("busy_drop_percent", if (!cameraOnly && received > 0) busy * 100.0 / received else null)
    setNullable("not_submitted_percent", if (!cameraOnly && received > 0) (received - submitted) * 100.0 / received else null)
    setNullable("uncompleted_after_callback_frames", (received - completed).takeUnless { cameraOnly })
    put("event_counts", JSONObject(events.mapKeys { it.key.name }))
    if (!cameraOnly) {
        put("detection", detection.toJson())
        if (cameraSpans.isNotEmpty()) put("camera_latency", JSONObject().apply {
            cameraSpans.forEach { (span, sample) ->
                put(span.name.lowercase(java.util.Locale.ROOT), sample.latency.toJson().put("samples", sample.count))
            }
        })
        requiredJoints?.let { gate ->
            put("required_joint_gate", JSONObject().apply {
                put("either_side_frames", gate.valid)
                put("held_frames", gate.invalid)
                setNullable("held_percent_of_completed", if (gate.normal > 0) gate.invalid * 100.0 / gate.normal else null)
                put("longest_missing_frames", gate.longestLoss)
                put("longest_missing_span_ms", gate.longestLossMillis)
            })
        }
    }
    put("phase_latency", JSONObject(phases.mapKeys { it.key.name }.mapValues { it.value.toJson() }))
    setNullable("joint_rms_percent_of_image_diagonal", jointRmsPercent)
    put("joint_pairs", jointPairs)
}
