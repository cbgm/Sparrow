package com.cbgm.sparrow.feature.messaging.domain.port

import com.cbgm.sparrow.feature.messaging.domain.model.OutboxProcessingResult

interface OutboxProcessor {
    /**
     * Processes up to [limit] pending packets.
     *
     * The implementation must continue processing remaining items when
     * one item fails.
     */
    suspend fun processPending(limit: Int = 20): Result<OutboxProcessingResult>

    suspend fun expireAccepted(): Result<Int> = Result.success(0)
}
