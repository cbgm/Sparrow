package com.cbgm.sparrow.feature.identity.domain.repository

import com.cbgm.sparrow.feature.identity.domain.model.PendingIdentityPacket
import kotlinx.coroutines.flow.Flow

interface PendingIdentityPacketRepository {
    fun observeAll(): Flow<List<PendingIdentityPacket>>

    suspend fun delete(packetId: String): Result<Unit>
}
