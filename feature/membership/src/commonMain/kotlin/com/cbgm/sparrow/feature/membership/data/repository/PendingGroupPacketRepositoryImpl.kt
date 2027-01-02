package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.membership.data.datasource.PendingGroupPacketLocalDataSource
import com.cbgm.sparrow.feature.membership.data.mapper.toPendingGroupPacket
import com.cbgm.sparrow.feature.membership.domain.model.PendingGroupPacket
import com.cbgm.sparrow.feature.membership.domain.repository.PendingGroupPacketRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class PendingGroupPacketRepositoryImpl(
    private val pendingGroupPacketLocalDataSource: PendingGroupPacketLocalDataSource
) : PendingGroupPacketRepository {
    override fun observeAll(): Flow<List<PendingGroupPacket>> =
        pendingGroupPacketLocalDataSource.observeAll().map { entities -> entities.map { it.toPendingGroupPacket() } }

    override suspend fun delete(packetId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) { pendingGroupPacketLocalDataSource.delete(packetId) }
}
