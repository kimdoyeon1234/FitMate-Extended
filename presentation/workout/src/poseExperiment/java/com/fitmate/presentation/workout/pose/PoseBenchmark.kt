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
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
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
    FIRST_FRAME("첫 프레임 대기"), WARMUP("워밍업"), MEASURING("측정 중")
}

internal class BenchmarkFirstFrame(private val requestedAt: Long) {
    val time = AtomicLong()

    fun accept(now: Long) {
        if (now > requestedAt && time.get() == 0L) time.compareAndSet(0L, now)
    }
}

internal enum class BenchmarkOutcome { SUCCESS, FAILED, INTERRUPTED }

internal data class BenchmarkProgress(
    val round: Int,
    val phase: BenchmarkPhase,
    val remainingSeconds: Int
)

internal data class BenchmarkCondition(
    val model: String?,
    val requestedAcceleration: String?,
    val lens: String?,
    val detailedTiming: Boolean,
    val startup: () -> Pair<Double?, Double?>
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

internal class PoseBenchmark(
    private val context: Context,
    private val scope: CoroutineScope,
    private val metrics: PoseMetrics
) {
    private val store = context.getSharedPreferences("pose_benchmark_v1", Context.MODE_PRIVATE)
    private var job: Job? = null
    private var active: Attempt? = null

    var progress by mutableStateOf<BenchmarkProgress?>(null)
        private set
    var savedCount by mutableStateOf(store.all.size)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private data class Attempt(
        val key: String,
        val condition: BenchmarkCondition,
        val row: JSONObject,
        var started: BenchmarkResources? = null,
        var resolution: String? = null
    )

    fun start(condition: BenchmarkCondition, armFirstFrame: (Long) -> BenchmarkFirstFrame) {
        if (job?.isActive == true) return
        message = null
        val series = UUID.randomUUID().toString()
        job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            for (round in 1..BENCHMARK_REPETITIONS) {
                metrics.reset()
                val requestTime = System.nanoTime()
                val signal = armFirstFrame(requestTime)
                val attempt = newAttempt(series, round, condition)
                active = attempt
                progress = BenchmarkProgress(round, BenchmarkPhase.FIRST_FRAME, 15)
                val first = withTimeoutOrNull(15_000) {
                    var frame = signal.time.get()
                    while (frame <= requestTime) {
                        progress = BenchmarkProgress(round, BenchmarkPhase.FIRST_FRAME,
                            BenchmarkWindow(requestTime, 15).remaining(System.nanoTime()))
                        delay(100)
                        frame = signal.time.get()
                    }
                    frame
                }
                if (first == null) {
                    finish(BenchmarkOutcome.FAILED, "새 정상 결과 또는 카메라 프레임 대기 시간 초과")
                    break
                }
                waitFor(round, BenchmarkPhase.WARMUP, BenchmarkWindow(first, BENCHMARK_WARMUP_SECONDS))
                val pss = withContext(Dispatchers.IO) { readPss() }
                attempt.resolution = metrics.snapshot(System.nanoTime()).resolution
                val start = resources(pss)
                attempt.started = start
                attempt.row.put("warmup_elapsed_seconds", (start.monotonicNanos - first) / 1_000_000_000.0)
                attempt.row.put("measurement_started_at_utc", Instant.now().toString())
                val window = BenchmarkWindow(start.monotonicNanos, BENCHMARK_SAMPLE_SECONDS)
                metrics.start(window.start, window.end, trackStability = true)
                waitFor(round, BenchmarkPhase.MEASURING, window)
                val end = resources(null)
                metrics.stop(window.end)
                val snapshot = metrics.snapshot(window.end)
                val endPss = withContext(Dispatchers.IO) { readPss() }
                if (snapshot.resolutionChanged || attempt.resolution != snapshot.resolution) {
                    finish(BenchmarkOutcome.INTERRUPTED, "측정 중 분석 해상도가 변경됐어요.",
                        end.copy(pssKiB = endPss), snapshot)
                    break
                }
                if (snapshot.received == 0L || (condition.model != null && snapshot.completed == 0L)) {
                    finish(BenchmarkOutcome.FAILED, "측정 구간에서 프레임 또는 정상 모델 결과를 수신하지 못했어요.",
                        end.copy(pssKiB = endPss), snapshot)
                    break
                }
                finish(BenchmarkOutcome.SUCCESS, null, end.copy(pssKiB = endPss), snapshot)
            }
            progress = null
        }
    }

    private suspend fun waitFor(round: Int, phase: BenchmarkPhase, window: BenchmarkWindow) {
        while (true) {
            val remaining = window.remaining(System.nanoTime())
            if (remaining == 0) return
            progress = BenchmarkProgress(round, phase, remaining)
            val remainingMillis = (window.end - System.nanoTime() + 999_999) / 1_000_000
            delay(remainingMillis.coerceIn(1L, 200L))
        }
    }

    fun stop(reason: String, failed: Boolean = false) {
        job?.cancel()
        job = null
        if (active != null) finish(if (failed) BenchmarkOutcome.FAILED else BenchmarkOutcome.INTERRUPTED, reason)
        progress = null
    }

    fun recordInitializationFailure(condition: BenchmarkCondition, reason: String) {
        if (active != null) return
        active = newAttempt(UUID.randomUUID().toString(), 1, condition)
        finish(BenchmarkOutcome.FAILED, reason)
    }

    private fun newAttempt(series: String, round: Int, condition: BenchmarkCondition): Attempt {
        val key = "$series-$round"
        @Suppress("DEPRECATION")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        val row = JSONObject().apply {
            put("schema_version", 1)
            put("series_id", series)
            put("experiment_id", key)
            put("round", round)
            put("started_at_utc", Instant.now().toString())
            setNullable("device_model", Build.MODEL)
            setNullable("android_version", Build.VERSION.RELEASE)
            put("android_api", Build.VERSION.SDK_INT)
            setNullable("app_version", version)
            setNullable("model", condition.model)
            put("mode", if (condition.model == null) "camera_only" else "pose")
            put("detailed_timing", condition.detailedTiming)
            setNullable("requested_acceleration", condition.requestedAcceleration)
            put("actual_backend_status", if (condition.model == null) "not_applicable" else "unverified")
            setNullable("lens", condition.lens)
            put("warmup_target_seconds", BENCHMARK_WARMUP_SECONDS)
            put("measurement_target_seconds", BENCHMARK_SAMPLE_SECONDS)
            put("status", "running")
        }
        // 실행 중 프로세스가 종료되어도 진입한 반복의 메타데이터를 남긴다.
        store.edit().putString(key, row.toString()).apply()
        return Attempt(key, condition, row)
    }

    private fun finish(
        outcome: BenchmarkOutcome,
        reason: String?,
        endResources: BenchmarkResources = resources(null),
        finishedSnapshot: PoseMetricsSnapshot? = null
    ) {
        val attempt = active ?: return
        active = null
        val started = attempt.started
        val snapshot = if (started == null) null else finishedSnapshot ?: run {
            metrics.stop(endResources.monotonicNanos)
            metrics.snapshot(endResources.monotonicNanos)
        }
        val (initialization, first) = attempt.condition.startup()
        attempt.row.apply {
            put("status", outcome.name.lowercase(java.util.Locale.ROOT))
            put("finished_at_utc", Instant.now().toString())
            setNullable("reason", reason)
            setNullable("resolution", attempt.resolution ?: metrics.snapshot(endResources.monotonicNanos).resolution)
            setNullable("initialization_ms", initialization)
            setNullable("first_result_ms", first)
            setNullable("thermal_status_start", started?.thermalStatus)
            setNullable("thermal_status_end", endResources.thermalStatus)
            setNullable("pss_start_kib", started?.pssKiB)
            setNullable("pss_end_kib", endResources.pssKiB.takeIf { started != null })
            setNullable("process_cpu_one_core_percent", started?.let {
                processCpuPercent(it.processCpuMillis, endResources.processCpuMillis,
                    endResources.monotonicNanos - it.monotonicNanos)
            })
            setNullable("process_cpu_window_ms", started?.let {
                (endResources.monotonicNanos - it.monotonicNanos) / 1_000_000.0
            })
            setNullable("metrics", snapshot?.toJson(attempt.condition.model == null))
        }
        store.edit().putString(attempt.key, attempt.row.toString()).apply()
        savedCount = store.all.size
        message = when (outcome) {
            BenchmarkOutcome.SUCCESS -> "반복 결과 저장 · 총 ${attempt.row.getInt("round")}/$BENCHMARK_REPETITIONS"
            BenchmarkOutcome.FAILED -> "실패 기록 저장"
            BenchmarkOutcome.INTERRUPTED -> "중단 기록 저장"
        }
    }

    fun export(uri: Uri) {
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    val rows = store.all.values.mapNotNull { it as? String }
                        .map { row ->
                            JSONObject(row).apply {
                                if (optString("status") == "running") {
                                    put("status", "interrupted")
                                    put("reason", "프로세스 종료 전 최종 결과를 저장하지 못했습니다.")
                                }
                            }
                        }.sortedWith(compareBy({ it.optString("started_at_utc") }, { it.optString("experiment_id") }))
                    val output = JSONObject().put("schema_version", 1).put("runs", JSONArray(rows))
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(output.toString(2)) }
                }
                "벤치마크 JSON 저장 완료"
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                "벤치마크 JSON을 저장할 수 없어요."
            }
        }
    }

    private fun resources(pss: Long?) = BenchmarkResources(
        System.nanoTime(), Process.getElapsedCpuTime(), pss,
        if (Build.VERSION.SDK_INT >= 29) {
            context.getSystemService(PowerManager::class.java)?.currentThermalStatus
        } else null
    )

    private fun readPss(): Long? = Debug.getPss().takeIf { it > 0 }
}

private fun JSONObject.setNullable(name: String, value: Any?) {
    put(name, value ?: JSONObject.NULL)
}

private fun LatencyStats.toJson() = JSONObject().apply {
    put("mean_ms", mean)
    put("p50_ms", median)
    put("p95_ms", p95)
    put("p99_ms", p99)
}

private fun PoseMetricsSnapshot.toJson(cameraOnly: Boolean) = JSONObject().apply {
    put("measurement_seconds", elapsed)
    put("received_frames", received)
    put("completed_frames", completed)
    put("valid_frames", valid)
    put("left_required_joint_frames", left)
    put("right_required_joint_frames", right)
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
    put("phase_latency", JSONObject(phases.mapKeys { it.key.name }.mapValues { it.value.toJson() }))
    setNullable("joint_rms_percent_of_image_diagonal", jointRmsPercent)
    put("joint_pairs", jointPairs)
}
