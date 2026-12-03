package com.fitmate.presentation.workout.pose.camera

import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** [CameraFrameConsumer.onFrame] may borrow the image for the duration of the callback. */
internal interface CameraFrameConsumer : AutoCloseable {
    fun onFrame(image: ImageProxy, receivedNanos: Long, sensorToPreview: Matrix?)
}

internal interface CameraPreviewExtension {
    val sessionKey: Any
    fun open(): CameraFrameConsumer

    @Composable
    fun Controls(active: Boolean)

    @Composable
    fun Overlay(modifier: Modifier)

    @Composable
    fun Metrics()
}
