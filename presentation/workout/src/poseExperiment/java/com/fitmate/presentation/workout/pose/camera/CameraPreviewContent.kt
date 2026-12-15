package com.fitmate.presentation.workout.pose.camera

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitmate.presentation.workout.pose.BenchmarkOutcome
import com.fitmate.presentation.workout.pose.CameraPoseRotation
import com.fitmate.presentation.workout.pose.EngineReuse
import com.fitmate.presentation.workout.pose.PixelPoint
import com.fitmate.presentation.workout.pose.WarmupPolicy
import com.fitmate.presentation.workout.pose.PoseExperimentViewModel
import com.fitmate.presentation.workout.pose.PoseModel
import com.fitmate.presentation.workout.pose.PoseAcceleration
import com.fitmate.presentation.workout.pose.PoseEvent
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun rememberCameraPreviewExtension(): CameraPreviewExtension? {
    val model: PoseExperimentViewModel = viewModel()
    return remember(model) { PosePreviewExtension(model) }
}

private class PosePreviewExtension(private val model: PoseExperimentViewModel) : CameraPreviewExtension {
    override val sessionKey: Any get() = model.sessionKey

    override fun open(front: Boolean): CameraFrameConsumer = model.open(front)

    @Composable
    override fun Controls(active: Boolean) {
        val state = model.uiState
        var expanded by remember { mutableStateOf(false) }
        androidx.compose.foundation.layout.Box {
            OutlinedButton(onClick = { expanded = true }) { Text(if (state.cameraOnly) "카메라만" else state.model.label) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("카메라만") }, onClick = {
                    expanded = false
                    model.selectCameraOnly()
                })
                PoseModel.entries.forEach { candidate ->
                    DropdownMenuItem(
                        text = { Text(candidate.label) },
                        onClick = { expanded = false; model.select(candidate) }
                    )
                }
            }
        }
        Text(state.status)
        if (!state.cameraOnly) Text("엔진 · ${state.enginePhase.label}")
        if (!state.cameraOnly) {
            var accelerationExpanded by remember { mutableStateOf(false) }
            androidx.compose.foundation.layout.Box {
                OutlinedButton(onClick = { accelerationExpanded = true }) {
                    Text("실행 설정 · ${state.acceleration.label(state.model)}")
                }
                DropdownMenu(expanded = accelerationExpanded, onDismissRequest = { accelerationExpanded = false }) {
                    PoseAcceleration.entries.forEach { candidate ->
                        DropdownMenuItem(text = { Text(candidate.label(state.model)) }, onClick = {
                            accelerationExpanded = false
                            model.selectAcceleration(candidate)
                        })
                    }
                }
            }
            Text(state.acceleration.backendDescription(state.model), style = MaterialTheme.typography.bodySmall)
            if (state.canCompareRotation) {
                OptionPicker("회전", state.rotationMode, CameraPoseRotation.entries, !model.benchmark.isRunning, { it.label }) {
                    model.selectRotation(it)
                }
            }
            Text("SDK 생성 ${state.initializationMillis.display("ms")} · 첫 정상 추론 ${state.firstInferenceMillis.display("ms")} · 준비 후 첫 유효 ${state.firstValidMillis.display("ms")}",
                style = MaterialTheme.typography.bodySmall)
        }
        if (active && state.failed) {
            OutlinedButton(onClick = model::retry) { Text("모델 재시도") }
            if (state.canSaveInitializationFailure) {
                OutlinedButton(onClick = model::saveInitializationFailure) { Text("초기화 실패 기록 저장") }
            }
        }
    }

    @Composable
    override fun Overlay(modifier: Modifier) {
        val state = model.uiState
        Skeleton(state.previewPoints, modifier) { state.timing?.let(model::onOverlayDraw) }
    }

    @Composable
    override fun Metrics() {
        val state = model.uiState
        val benchmark = model.benchmark
        val progress = benchmark.progress
        val running = benchmark.isRunning
        val manual = benchmark.measuringManually
        LaunchedEffect(running) {
            while (running) {
                delay(1_000)
                model.refreshMetrics()
            }
        }
        val snapshot = model.snapshot
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric("카메라 수신", snapshot.receivedFps.display("FPS"))
            Metric("추론 완료", snapshot.completedFps.display("FPS"))
            Metric("유효 검출", snapshot.validFps.display("FPS"))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric("평균 지연", snapshot.meanMillis.display("ms"))
            Metric("P95 지연", snapshot.p95Millis.display("ms"))
            Metric("유효 관절", state.visibleLandmarks?.let { "$it / 33" } ?: "—")
        }
        var detail by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { detail = !detail }) {
            Text(if (detail) "상세 계측 접기" else "상세 계측 펼치기")
        }
        if (detail) {
            OutlinedButton(enabled = !running, onClick = model::toggleDetailedTiming) {
                Text(if (state.detailedTiming) "세부 계측 켜짐" else "세부 계측 꺼짐")
            }
            Text("해상도 ${snapshot.resolution ?: "—"} · 경과 ${snapshot.elapsed.display("초")}")
            Text("수신 ${snapshot.received} · 완료 ${snapshot.completed} · 유효 ${snapshot.valid}")
            Text("제출 ${snapshot.events[PoseEvent.SUBMITTED] ?: 0L} · 미제출 ${snapshot.received - (snapshot.events[PoseEvent.SUBMITTED] ?: 0L)}")
            val detection = snapshot.detection
            Text("빈 포즈 ${detection.empty} · 전부 무효 ${detection.invalid} · 매핑 실패 ${detection.mapFailures}")
            Text("최대 연속 빈 포즈 ${detection.longestEmpty} · 손실 ${detection.longestLoss}회 / ${detection.longestLossMillis.display("ms")}")
            snapshot.events.forEach { (event, count) -> Text("${event.label} $count") }
            fun ratio(count: Long) = count.takeIf { snapshot.completed > 0 }?.times(100.0)
                ?.div(snapshot.completed).display("%")
            fun rate(count: Long) = count.takeIf { snapshot.elapsed > 0 }?.div(snapshot.elapsed).display("FPS")
            Text("왼쪽 필수 관절 ${ratio(snapshot.left)} · ${rate(snapshot.left)}")
            Text("오른쪽 필수 관절 ${ratio(snapshot.right)} · ${rate(snapshot.right)}")
            Text("처리 단계별 Mean / Median / P95")
            snapshot.phases.forEach { (mark, stats) ->
                Text("${mark.label}  ${stats.mean.display("ms")} / ${stats.median.display("ms")} / ${stats.p95.display("ms")}")
            }
            snapshot.cameraSpans.forEach { (span, sample) ->
                val stats = sample.latency
                Text("${span.label} ${stats.mean.display("ms")} / ${stats.median.display("ms")} / ${stats.p95.display("ms")} · ${sample.count}건")
            }
            Text("첫 그리기는 Compose 콜백 기준 · 콜백 이전 RGBA 개별 비용 미계측")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = manual || model.canStartMeasurement,
                onClick = { if (manual) model.stopMeasurement() else model.startMeasurement() }
            ) { Text(if (manual) "측정 종료" else "측정 시작") }
            OutlinedButton(enabled = !running, onClick = model::resetMeasurement) { Text("초기화") }
        }
        val options = model.options
        OptionPicker("반복", options.repetitions, listOf(1, 5), !running, { "${it}회" }) {
            model.updateOptions(options.copy(repetitions = it))
        }
        if (!state.cameraOnly) {
            OptionPicker("워밍업", options.warmup, WarmupPolicy.entries, !running, { it.label }) {
                model.updateOptions(options.copy(warmup = it))
            }
            OptionPicker("엔진", options.reuse, EngineReuse.entries, !running, { it.label }) {
                model.updateOptions(options.copy(reuse = it))
            }
        }
        val outcome = benchmark.outcome
        Text(
            when {
                manual -> "수동 측정 중"
                progress != null -> {
                    val phase = if (!state.cameraOnly && options.warmup == WarmupPolicy.AFTER_VALID_POSE &&
                        progress.phase == com.fitmate.presentation.workout.pose.BenchmarkPhase.FIRST_FRAME
                    ) "첫 유효 검출 대기" else progress.phase.label
                    "자동 ${progress.round}/${progress.totalRounds} · $phase · ${progress.remainingSeconds}초"
                }
                outcome != null -> "측정 ${outcome.label}"
                else -> "측정 대기"
            }
        )
        benchmark.message?.let { Text(it) }
        if (running) OutlinedButton(onClick = model::stopBenchmark) { Text("측정 중단") }
        else Button(enabled = model.canStartMeasurement, onClick = model::startBenchmark) {
            Text("벤치마크 시작 (${options.repetitions}회)")
        }

        val history = benchmark.history
        var selected by remember { mutableStateOf(emptySet<String>()) }
        var pendingSelection by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
        var exportingAll by rememberSaveable { mutableStateOf(false) }
        var showHistory by remember { mutableStateOf(false) }
        val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null && (exportingAll || pendingSelection.isNotEmpty())) {
                model.exportBenchmark(uri, if (exportingAll) null else pendingSelection.toSet())
            }
            exportingAll = false
            pendingSelection = arrayListOf()
        }
        OutlinedButton(enabled = !running && history.isNotEmpty(), onClick = { showHistory = !showHistory }) {
            Text("저장된 실험 ${history.size}건")
        }
        if (showHistory && !running) {
            Text(history.groupingBy { it.model }.eachCount().entries.joinToString(" · ") { (name, count) -> "$name ${count}건" })
            history.groupBy { it.model to it.request }.forEach { (condition, runs) ->
                val counts = runs.groupingBy { it.status }.eachCount()
                Text("${condition.first} / ${condition.second} · ${runs.size}건 · 완료 ${counts["success"] ?: 0} / 실패 ${counts["failed"] ?: 0} / 중단 ${counts["interrupted"] ?: 0}")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    exportingAll = true
                    pendingSelection = arrayListOf()
                    export.launch("fitmate-pose-benchmark.json")
                }) { Text("전체 JSON") }
                OutlinedButton(enabled = selected.isNotEmpty(), onClick = {
                    exportingAll = false
                    pendingSelection = ArrayList(selected)
                    export.launch("fitmate-pose-selected.json")
                }) { Text("선택 JSON (${selected.size})") }
            }
            history.forEach { run ->
                val label = when (run.status) {
                    "success" -> BenchmarkOutcome.SUCCESS.label
                    "failed" -> BenchmarkOutcome.FAILED.label
                    "interrupted" -> BenchmarkOutcome.INTERRUPTED.label
                    else -> run.status
                }
                Row {
                    Checkbox(checked = run.id in selected, onCheckedChange = { include ->
                        selected = if (include) selected + run.id else selected - run.id
                    })
                    val quality = if (run.quality == "no_valid_detection") " · 유효 검출 0건" else ""
                    val method = when (run.mode) {
                        "manual" -> "수동"
                        "initialization" -> "초기화"
                        else -> "자동"
                    }
                    Text("${run.model} / ${run.request} · $method · $label$quality\n${run.date} · ${run.id.take(8)}")
                }
            }
        }
    }
}

@Composable
private fun <T> OptionPicker(
    label: String,
    selected: T,
    values: List<T>,
    enabled: Boolean,
    format: (T) -> String,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        OutlinedButton(enabled = enabled, onClick = { expanded = true }) {
            Text("$label · ${format(selected)}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 300.dp)) {
            values.forEach { value ->
                DropdownMenuItem(text = { Text(format(value)) }, onClick = {
                    expanded = false
                    onSelect(value)
                })
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    androidx.compose.foundation.layout.Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

private fun Double?.display(unit: String): String =
    this?.let { "${String.format(Locale.ROOT, "%.1f", it)} $unit" } ?: "—"

private val bones = listOf(
    11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16,
    11 to 23, 12 to 24, 23 to 24, 23 to 25, 25 to 27, 24 to 26, 26 to 28,
    27 to 29, 29 to 31, 28 to 30, 30 to 32
)

@Composable
private fun Skeleton(points: Map<Int, PixelPoint>, modifier: Modifier, onDraw: () -> Unit) {
    val lineColor = MaterialTheme.colorScheme.primary
    val jointColor = MaterialTheme.colorScheme.tertiary
    Canvas(modifier) {
        if (points.isNotEmpty()) onDraw()
        clipRect {
            bones.forEach { (from, to) ->
                val a = points[from]
                val b = points[to]
                if (a != null && b != null) {
                    drawLine(lineColor, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 2.dp.toPx())
                }
            }
            points.values.forEach {
                drawCircle(jointColor, radius = 3.dp.toPx(), center = Offset(it.x, it.y))
            }
        }
    }
}
