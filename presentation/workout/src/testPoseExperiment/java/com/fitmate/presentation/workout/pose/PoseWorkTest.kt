package com.fitmate.presentation.workout.pose

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class PoseWorkTest {
    @Test
    fun releasesAfterCompletionAndOnException() {
        var releases = 0
        val immediate = Executor(Runnable::run)
        immediate.runOwned({ releases++ }) { assertEquals(0, releases) }
        assertThrows(IllegalStateException::class.java) {
            immediate.runOwned({ releases++ }) { error("test") }
        }
        assertEquals(2, releases)
    }

    @Test
    fun releasesAnUnsubmittedFrameWhenExecutorRejectsIt() {
        var releases = 0
        assertThrows(RejectedExecutionException::class.java) {
            Executor { throw RejectedExecutionException() }.runOwned({ releases++ }) { error("not submitted") }
        }
        assertEquals(1, releases)
    }

    @Test
    fun closingWhileSdkUsesPixelsDefersReleaseAndRejectsLateResult() {
        val pending = ArrayDeque<Runnable>()
        val executor = Executor { pending.addLast(it) }
        val session = PoseSessionState()
        var releases = 0
        var published = false
        executor.runOwned({ releases++ }) {
            session.close()
            assertEquals(0, releases)
            if (session.isOpen) published = true
        }
        pending.removeFirst().run()
        assertFalse(published)
        assertEquals(1, releases)
    }

    @Test
    fun closingBeforeDispatchSkipsInferenceAndStillReleases() {
        val pending = ArrayDeque<Runnable>()
        val session = PoseSessionState()
        var releases = 0
        var executed = false
        Executor { pending.addLast(it) }.runOwned({ releases++ }) {
            if (session.isOpen) executed = true
        }
        session.close()
        assertEquals(0, releases)
        pending.removeFirst().run()
        assertFalse(executed)
        assertEquals(1, releases)
    }
}
