package com.fitmate.presentation.workout.pose.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fitmate.presentation.designsystem.theme.FitMateTheme
import java.util.Locale

class WorkoutCameraActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FitMateTheme {
                WorkoutCameraScreen()
            }
        }
    }

    @Composable
    private fun WorkoutCameraScreen() {
        var requested by rememberSaveable { mutableStateOf(false) }
        var denied by rememberSaveable { mutableStateOf(false) }
        var front by rememberSaveable { mutableStateOf(false) }
        var granted by remember { mutableStateOf(hasCameraPermission()) }
        var resumed by remember { mutableStateOf(false) }
        var resumeGeneration by remember { mutableStateOf(0) }
        var canSwitch by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var stats by remember { mutableStateOf<FrameStats?>(null) }

        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            granted = allowed
            denied = !allowed
            requested = allowed
        }

        LifecycleResumeEffect(Unit) {
            granted = hasCameraPermission()
            if (!granted && requested) {
                denied = true
                requested = false
            }
            resumeGeneration++
            resumed = true
            onPauseOrDispose {
                resumed = false
                stats = null
                canSwitch = false
            }
        }

        val active = requested && granted && resumed && error == null
        val extension = rememberCameraPreviewExtension()
        val status = when {
            error != null -> "오류"
            active && stats != null -> "프레임 수신 중"
            active -> "초기화 중"
            requested && !resumed -> "일시 중지"
            else -> "꺼짐"
        }

        Scaffold { insets ->
            Column(
                modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (extension == null) "FitMate 카메라 테스트" else "자세 인식 실험", style = MaterialTheme.typography.headlineSmall)
                if (extension != null) extension.Controls(active)
                Text("권한 ${if (granted) "허용" else "미허용"} · 카메라 $status")
                Text("선택 렌즈 ${if (front) "전면 (프리뷰 미러링)" else "후면"}")

                if (active) key(resumeGeneration) {
                    LivePreview(
                        front = front,
                        extension = extension,
                        onSwitchAvailable = { canSwitch = it },
                        onFrame = { stats = it },
                        onError = {
                            error = it
                            stats = null
                            canSwitch = false
                        }
                    )
                }

                val frame = stats
                if (extension == null) {
                    Text("프레임 해상도 ${frame?.let { "${it.width} × ${it.height}" } ?: "—"}")
                    Text("프레임 회전값 ${frame?.let { "${it.rotationDegrees}°" } ?: "—"}")
                    Text("분석 콜백 수신 FPS ${frame?.receivedFps?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—"}")
                    Text("현재 세션 누적 수신 프레임 ${frame?.totalFrames ?: 0}")
                } else {
                    extension.Metrics()
                }

                if (denied && !granted) {
                    Text("카메라 권한이 필요해요. 계속 거부되면 앱 설정에서 권한을 허용해 주세요.")
                    OutlinedButton(onClick = {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                    }) {
                        Text("앱 설정 열기")
                    }
                }

                error?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = { error = null }) { Text("재시도") }
                    OutlinedButton(onClick = {
                        front = !front
                        error = null
                    }) { Text("다른 렌즈로 재시도") }
                }

                Button(onClick = {
                    if (requested) {
                        requested = false
                        error = null
                        stats = null
                        canSwitch = false
                    } else if (hasCameraPermission()) {
                        granted = true
                        denied = false
                        requested = true
                    } else {
                        granted = false
                        permission.launch(Manifest.permission.CAMERA)
                    }
                }) {
                    Text(if (requested) "카메라 종료" else "카메라 켜기")
                }

                OutlinedButton(
                    enabled = active && canSwitch && frame != null,
                    onClick = {
                        stats = null
                        canSwitch = false
                        front = !front
                    }
                ) { Text("전면·후면 전환") }

                OutlinedButton(onClick = { finish() }) { Text("테스트 화면 닫기") }
            }
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun LivePreview(
    front: Boolean,
    extension: CameraPreviewExtension?,
    onSwitchAvailable: (Boolean) -> Unit,
    onFrame: (FrameStats) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val preview = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }

    Box(Modifier.fillMaxWidth().height(250.dp)) {
        AndroidView(factory = { preview }, modifier = Modifier.matchParentSize())
        if (extension != null) extension.Overlay(Modifier.matchParentSize())
    }
    DisposableEffect(preview, owner, front, extension?.sessionKey) {
        val session = WorkoutCameraSession(
            preview, owner, front, onSwitchAvailable, onFrame, onError, extension?.open(front)
        )
        session.start()
        onDispose { session.close() }
    }
}
