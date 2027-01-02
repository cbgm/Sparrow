package com.cbgm.sparrow.feature.membership.domain.repository

import com.cbgm.sparrow.feature.membership.domain.model.PendingGroupPacket
import kotlinx.coroutines.flow.Flow

interface PendingGroupPacketRepository {
    fun observeAll(): Flow<List<PendingGroupPacket>>

    suspend fun delete(packetId: String): Result<Unit>
}
