package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.data.datasource.PendingIdentityPacketLocalDataSource
import com.cbgm.sparrow.feature.identity.data.mapper.toPendingIdentityPacket
import com.cbgm.sparrow.feature.identity.domain.model.PendingIdentityPacket
import com.cbgm.sparrow.feature.identity.domain.repository.PendingIdentityPacketRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class PendingIdentityPacketRepositoryImpl(
    private val pendingIdentityPacketLocalDataSource: PendingIdentityPacketLocalDataSource
) : PendingIdentityPacketRepository {
    override fun observeAll(): Flow<List<PendingIdentityPacket>> =
        pendingIdentityPacketLocalDataSource
            .observeAll()
            .map { entities -> entities.map { entity -> entity.toPendingIdentityPacket() } }

    override suspend fun delete(packetId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) { pendingIdentityPacketLocalDataSource.delete(packetId) }
}
