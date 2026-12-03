package com.fitmate.presentation.workout.pose.camera

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitmate.presentation.workout.pose.PixelPoint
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
            Text("초기화 ${state.initializationMillis.display("ms")} · 첫 추론 ${state.firstInferenceMillis.display("ms")}",
                style = MaterialTheme.typography.bodySmall)
        }
        if (active && state.failed) {
            OutlinedButton(onClick = model::retry) { Text("모델 재시도") }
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
        val running = progress != null
        LaunchedEffect(state.measuring, running) {
            while (state.measuring || running) {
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
            OutlinedButton(enabled = !state.measuring && !running, onClick = model::toggleDetailedTiming) {
                Text(if (state.detailedTiming) "세부 계측 켜짐" else "세부 계측 꺼짐")
            }
            Text("해상도 ${snapshot.resolution ?: "—"} · 경과 ${snapshot.elapsed.display("초")}")
            Text("수신 ${snapshot.received} · 완료 ${snapshot.completed} · 유효 ${snapshot.valid}")
            Text("미제출 ${snapshot.received - (snapshot.events[PoseEvent.SUBMITTED] ?: 0L)}")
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
            Text("첫 그리기는 Compose 콜백 기준 · 콜백 이전 RGBA 변환 미계측")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !running && (state.ready || state.measuring),
                onClick = { if (state.measuring) model.stopMeasurement() else model.startMeasurement() }
            ) { Text(if (state.measuring) "측정 종료" else "측정 시작") }
            OutlinedButton(enabled = !running, onClick = model::resetMeasurement) { Text("초기화") }
        }
        val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) model.exportBenchmark(uri)
        }
        if (progress != null) Text("벤치마크 ${progress.round}/5 · ${progress.phase.label} · ${progress.remainingSeconds}초")
        benchmark.message?.let { Text(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (running) OutlinedButton(onClick = model::stopBenchmark) { Text("벤치마크 중단") }
            else Button(enabled = !state.measuring && model.benchmarkAvailable, onClick = model::startBenchmark) {
                Text("벤치마크 시작 (5회)")
            }
            OutlinedButton(enabled = !running && benchmark.savedCount > 0, onClick = {
                export.launch("fitmate-pose-benchmark.json")
            }) { Text("JSON 내보내기 (${benchmark.savedCount})") }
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


