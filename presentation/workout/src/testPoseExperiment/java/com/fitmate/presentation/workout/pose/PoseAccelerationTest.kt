package com.fitmate.presentation.workout.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseAccelerationTest {
    @Test
    fun conditionSelectsOnlyItsRequestedFactory() {
        for (model in PoseModel.entries) {
            for (acceleration in PoseAcceleration.entries) {
                val calls = mutableListOf<Pair<PoseModel, Boolean>>()
                acceleration.create(
                    model,
                    mediaPipe = { calls.add(PoseModel.MEDIAPIPE_LITE to it) },
                    mlKit = { calls.add(PoseModel.ML_KIT_BASE to it) }
                )
                assertEquals(listOf(model to (acceleration == PoseAcceleration.HARDWARE)), calls)
            }
        }
    }

    @Test
    fun gpuCreationFailureDoesNotRetryCpuAndExplicitCpuRemainsAvailable() {
        val requests = mutableListOf<Boolean>()
        fun create(gpu: Boolean) {
            requests += gpu
            check(!gpu)
        }

        assertThrows(IllegalStateException::class.java) {
            PoseAcceleration.HARDWARE.create(PoseModel.MEDIAPIPE_LITE, ::create) { error("wrong engine") }
        }
        assertEquals(listOf(true), requests)
        PoseAcceleration.CPU.create(PoseModel.MEDIAPIPE_LITE, ::create) { error("wrong engine") }
        assertEquals(listOf(true, false), requests)
    }

    @Test
    fun dedicatedWorkerKeepsCreateInferenceAndCloseOnOneThread() {
        val worker = newPoseInferenceWorker()
        try {
            fun submitThread() = worker.submit<Thread> { Thread.currentThread() }
                .get(2, java.util.concurrent.TimeUnit.SECONDS)

            val creation = submitThread()
            assertEquals(creation, submitThread())
            assertEquals(creation, submitThread())
        } finally {
            worker.shutdownNow()
        }
    }

    @Test
    fun mlKitRequestedAccelerationDoesNotClaimGpuBackend() {
        val mode = PoseAcceleration.HARDWARE
        assertEquals("CPU_GPU", mode.label(PoseModel.ML_KIT_BASE))
        assertTrue(mode.backendDescription(PoseModel.ML_KIT_BASE).contains("실제 백엔드 미확인"))
    }
}
