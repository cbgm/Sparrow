package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.PendingIdentityPacketEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingIdentityPacketDao {
    @Query("SELECT * FROM pending_identity_packets ORDER BY createdAtEpochMilliseconds, packetId")
    fun observeAll(): Flow<List<PendingIdentityPacketEntity>>

    @Query("SELECT * FROM pending_identity_packets WHERE packetId = :packetId LIMIT 1")
    suspend fun find(packetId: String): PendingIdentityPacketEntity?

    @Upsert
    suspend fun upsert(entity: PendingIdentityPacketEntity)

    @Query("DELETE FROM pending_identity_packets WHERE packetId = :packetId")
    suspend fun delete(packetId: String)
}
