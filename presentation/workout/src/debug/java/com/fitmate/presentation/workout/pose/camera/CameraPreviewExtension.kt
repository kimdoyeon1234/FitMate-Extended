package com.fitmate.presentation.workout.pose.camera

import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** [CameraFrameConsumer.onFrame] may borrow the image for the duration of the callback. */
internal interface CameraFrameConsumer : AutoCloseable {
    fun onFrame(image: ImageProxy, receivedNanos: Long, sensorToPreview: Matrix?, sensorToCallbackNanos: Long?)
    fun onCameraError(message: String) = Unit
}

internal interface CameraPreviewExtension {
    val sessionKey: Any
    fun open(front: Boolean): CameraFrameConsumer

    @Composable
    fun Controls(active: Boolean)

    @Composable
    fun Overlay(modifier: Modifier)

    @Composable
    fun Metrics()
}
