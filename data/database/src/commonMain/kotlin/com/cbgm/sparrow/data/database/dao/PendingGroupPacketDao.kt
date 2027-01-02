package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.PendingGroupPacketEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingGroupPacketDao {
    @Query("SELECT * FROM pending_group_packets ORDER BY createdAtEpochMilliseconds, packetId")
    fun observeAll(): Flow<List<PendingGroupPacketEntity>>

    @Query("SELECT * FROM pending_group_packets WHERE packetId = :packetId LIMIT 1")
    suspend fun find(packetId: String): PendingGroupPacketEntity?

    @Upsert
    suspend fun upsertAll(entities: List<PendingGroupPacketEntity>)

    @Query("DELETE FROM pending_group_packets WHERE packetId = :packetId")
    suspend fun delete(packetId: String)
}
