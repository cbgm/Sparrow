package com.cbgm.sparrow.core.util.logging

import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * TEMPORARY diagnostic: how long opening a chat from the overview takes, step by step. It starts at 0 with the tap
 * ([begin]) and ends when the first message is laid out ([end]), or after [MAXIMUM_MILLISECONDS] for a chat without
 * messages. Nothing is logged outside that, so sending or receiving in an open chat logs nothing.
 * Monotonic time only; no conversation, contact or message identifiers.
 */
object ChatOpenTrace {
    private val logger = SparrowLog.withTag("ChatOpenTrace")
    private var startedAt: TimeMark? = null
    private var currentKind = "chat"

    fun begin(kind: String) {
        currentKind = kind
        startedAt = TimeSource.Monotonic.markNow()
        logger.info { "[$kind +0ms] overview tap -> navigation requested" }
    }

    fun event(stage: String) {
        val start = startedAt ?: return
        val elapsed = start.elapsedNow().inWholeMilliseconds
        if (elapsed > MAXIMUM_MILLISECONDS) {
            startedAt = null
            return
        }
        logger.info { "[$currentKind +${elapsed}ms] $stage" }
    }

    /** The chat is open: the last line, then nothing until the next tap. */
    fun end(stage: String) {
        event(stage)
        startedAt = null
    }

    private const val MAXIMUM_MILLISECONDS = 6_000L
}
