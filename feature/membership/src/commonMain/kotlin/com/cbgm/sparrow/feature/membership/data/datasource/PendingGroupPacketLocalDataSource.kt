package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.dao.PendingGroupPacketDao
import com.cbgm.sparrow.data.database.entity.PendingGroupPacketEntity
import com.cbgm.sparrow.feature.membership.data.mapper.toPendingGroupMessageBytes
import com.cbgm.sparrow.feature.membership.domain.model.OutgoingGroupMessage
import kotlinx.coroutines.flow.Flow

internal class PendingGroupPacketLocalDataSource(
    private val pendingGroupPacketDao: PendingGroupPacketDao
) {
    fun observeAll(): Flow<List<PendingGroupPacketEntity>> = pendingGroupPacketDao.observeAll()

    suspend fun contains(packetId: String): Boolean = pendingGroupPacketDao.find(packetId) != null

    suspend fun saveMessage(contactId: String, message: OutgoingGroupMessage): Result<Unit> =
        saveMessages(mapOf(contactId to message))

    suspend fun saveMessages(messagesByContactId: Map<String, OutgoingGroupMessage>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val now = SystemClock.nowEpochMilliseconds()
            pendingGroupPacketDao.upsertAll(
                messagesByContactId.map { (contactId, message) ->
                    PendingGroupPacketEntity(
                        packetId = message.packetId,
                        contactId = contactId,
                        encodedPacket = null,
                        message = message.toPendingGroupMessageBytes(),
                        createdAtEpochMilliseconds = now
                    )
                }
            )
        }

    suspend fun delete(packetId: String) = pendingGroupPacketDao.delete(packetId)
}
