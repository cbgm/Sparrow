package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.dao.PendingIdentityPacketDao
import com.cbgm.sparrow.data.database.entity.PendingIdentityPacketEntity
import com.cbgm.sparrow.protocol.codec.PacketCodec
import com.cbgm.sparrow.protocol.packet.SparrowPacket
import kotlinx.coroutines.flow.Flow

internal class PendingIdentityPacketLocalDataSource(
    private val pendingIdentityPacketDao: PendingIdentityPacketDao,
    private val packetCodec: PacketCodec
) {
    fun observeAll(): Flow<List<PendingIdentityPacketEntity>> = pendingIdentityPacketDao.observeAll()

    suspend fun contains(packetId: String): Boolean = pendingIdentityPacketDao.find(packetId) != null

    suspend fun save(contactId: String, packet: SparrowPacket): Result<Unit> =
        save(contactId, packet, resendIfQueued = false)

    /** Sends the packet again when one with the same ID is already queued, otherwise queues it. */
    suspend fun saveOrResend(contactId: String, packet: SparrowPacket): Result<Unit> =
        save(contactId, packet, resendIfQueued = true)

    /** Sends an already queued packet again; a packet still waiting here leaves anyway. */
    suspend fun resend(contactId: String, packetId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            if (contains(packetId)) return@safeSuspendCall
            pendingIdentityPacketDao.upsert(
                PendingIdentityPacketEntity(
                    packetId = packetId,
                    contactId = contactId,
                    encodedPacket = null,
                    resendIfQueued = true,
                    createdAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                )
            )
        }

    suspend fun delete(packetId: String) = pendingIdentityPacketDao.delete(packetId)

    private suspend fun save(contactId: String, packet: SparrowPacket, resendIfQueued: Boolean): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            pendingIdentityPacketDao.upsert(
                PendingIdentityPacketEntity(
                    packetId = packet.packetId,
                    contactId = contactId,
                    encodedPacket = packetCodec.encode(packet).getOrThrow(),
                    resendIfQueued = resendIfQueued,
                    createdAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                )
            )
        }
}
