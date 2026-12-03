package com.fitmate.presentation.workout.pose

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

internal class PoseSessionState {
    private val closed = AtomicBoolean()

    val isOpen: Boolean get() = !closed.get()

    fun close(): Boolean = closed.compareAndSet(false, true)
}

/** A queued or running job keeps ownership until it exits, including after session closure. */
internal fun Executor.runOwned(release: () -> Unit, work: () -> Unit) {
    val started = AtomicBoolean()
    try {
        execute {
            started.set(true)
            try {
                work()
            } finally {
                release()
            }
        }
    } catch (error: RejectedExecutionException) {
        if (!started.get()) release()
        throw error
    }
}
