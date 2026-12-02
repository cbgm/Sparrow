package com.cbgm.sparrow.core.util.logging

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class SparrowLogFeedbackTest {
    @Test
    fun loggedErrorsNeverReachTheUserOnlyShownErrorsDo() = runBlocking {
        SparrowLog.error("FeedbackQueueTest", "java.lang.IllegalStateException: cryptic")
        SparrowLog.showError("first")
        SparrowLog.showError("second")
        assertEquals(listOf("first", "second"), withTimeout(5_000.milliseconds) { SparrowLog.errors.take(2).toList() })
    }

    @Test
    fun loggedErrorsReachTheDeveloperLogEvenWhenSinkInstallsLater() = runBlocking {
        val saved = CompletableDeferred<String>()
        SparrowLog.error("LateLogTest", "before sink installation")
        SparrowLog.installErrorSink { tag, _, message, _ ->
            if (tag == "LateLogTest") saved.complete(message)
        }
        assertEquals("before sink installation", withTimeout(5_000.milliseconds) { saved.await() })
    }

    @Test
    fun globalDisplayOnlyErrorsHaveNoSourcePrefix() = runBlocking {
        SparrowLog.showError("Invalid expense amount")
        assertEquals(
            "Invalid expense amount",
            withTimeout(5_000.milliseconds) {
                SparrowLog.errors.first { it == "Invalid expense amount" }
            }
        )
    }

    @Test
    fun hintsStaySeparateFromErrors() = runBlocking {
        SparrowLog.hint("hint one")
        SparrowLog.hint("hint two")
        assertEquals(listOf("hint one", "hint two"), withTimeout(5_000.milliseconds) { SparrowLog.hints.take(2).toList() })
    }
}
