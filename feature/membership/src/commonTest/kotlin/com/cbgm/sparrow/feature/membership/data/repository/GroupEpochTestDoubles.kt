package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.data.database.dao.PendingGroupPacketDao
import com.cbgm.sparrow.data.database.entity.PendingGroupPacketEntity
import com.cbgm.sparrow.data.database.transaction.DatabaseTransactionRunner
import com.cbgm.sparrow.protocol.codec.PacketCodec
import com.cbgm.sparrow.protocol.packet.SparrowPacket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Runs the block directly and records whether code ran inside it. */
internal class RecordingTransactions : DatabaseTransactionRunner {
    var active = false
        private set

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        active = true
        try {
            return block()
        } finally {
            active = false
        }
    }
}

/** Records every saved pending packet and whether it was saved inside [transactions]. */
internal class RecordingPendingGroupPacketDao(
    private val transactions: RecordingTransactions
) : PendingGroupPacketDao {
    val saved = mutableListOf<Pair<String, Boolean>>()

    override fun observeAll(): Flow<List<PendingGroupPacketEntity>> = flowOf(emptyList())

    override suspend fun find(packetId: String): PendingGroupPacketEntity? = null

    override suspend fun upsertAll(entities: List<PendingGroupPacketEntity>) {
        entities.forEach { entity -> saved += entity.contactId to transactions.active }
    }

    override suspend fun delete(packetId: String) = Unit
}

/** Encodes every packet to one placeholder byte; the tests only check where packets are saved. */
internal object PlaceholderPacketCodec : PacketCodec {
    override fun encode(packet: SparrowPacket): Result<ByteArray> = Result.success(byteArrayOf(1))

    override fun decode(encodedPacket: ByteArray): Result<SparrowPacket> = error("Not used")
}
