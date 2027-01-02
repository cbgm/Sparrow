package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.packet.PacketCodec
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.dao.PendingGroupPacketDao
import com.cbgm.sparrow.data.database.entity.PendingGroupPacketEntity
import com.cbgm.sparrow.feature.membership.data.mapper.toPendingGroupMessageBytes
import com.cbgm.sparrow.feature.membership.domain.model.OutgoingGroupMessage
import kotlinx.coroutines.flow.Flow

internal class PendingGroupPacketLocalDataSource(
    private val pendingGroupPacketDao: PendingGroupPacketDao,
    private val packetCodec: PacketCodec
) {
    fun observeAll(): Flow<List<PendingGroupPacketEntity>> = pendingGroupPacketDao.observeAll()

    suspend fun contains(packetId: String): Boolean = pendingGroupPacketDao.find(packetId) != null

    suspend fun save(contactId: String, packet: SparrowPacket): Result<Unit> = saveAll(mapOf(contactId to packet))

    suspend fun saveAll(packetsByContactId: Map<String, SparrowPacket>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val now = SystemClock.nowEpochMilliseconds()
            pendingGroupPacketDao.upsertAll(
                packetsByContactId.map { (contactId, packet) ->
                    PendingGroupPacketEntity(
                        packetId = packet.packetId,
                        contactId = contactId,
                        encodedPacket = packetCodec.encode(packet).getOrThrow(),
                        message = null,
                        createdAtEpochMilliseconds = now
                    )
                }
            )
        }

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
