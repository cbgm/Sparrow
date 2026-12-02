package com.cbgm.sparrow.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.cbgm.sparrow.data.database.entity.GroupPinEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupPinDao {
    @Query("SELECT * FROM group_pins WHERE groupId = :groupId LIMIT 1")
    fun observe(groupId: String): Flow<GroupPinEntity?>

    @Query("SELECT * FROM group_pins WHERE groupId = :groupId LIMIT 1")
    suspend fun get(groupId: String): GroupPinEntity?

    @Upsert
    suspend fun upsert(entity: GroupPinEntity)

    /** Saves the pin slot only while [expectedChangedAtEpochMilliseconds] is still the stored version. */
    @Transaction
    suspend fun replaceIfVersion(entity: GroupPinEntity, expectedChangedAtEpochMilliseconds: Long): Boolean {
        val currentChangedAt = get(entity.groupId)?.changedAtEpochMilliseconds ?: 0L
        if (currentChangedAt != expectedChangedAtEpochMilliseconds) return false
        upsert(entity)
        return true
    }

    /** Marks the pin published only while [changedAtEpochMilliseconds] is still the stored version. */
    @Query(
        """
        UPDATE group_pins SET publishPending = 0
        WHERE groupId = :groupId AND changedAtEpochMilliseconds = :changedAtEpochMilliseconds
        """
    )
    suspend fun markPublished(groupId: String, changedAtEpochMilliseconds: Long)

    /**
     * Replaces the pinned message's content (a poll's votes) only while the pin still holds [messageId] at version
     * [changedAtEpochMilliseconds]. Returns the number of updated rows.
     */
    @Query(
        """
        UPDATE group_pins SET messageContent = :messageContent
        WHERE groupId = :groupId AND messageId = :messageId AND changedAtEpochMilliseconds = :changedAtEpochMilliseconds
        """
    )
    suspend fun replaceMessageContentIfVersion(
        groupId: String,
        messageId: String,
        changedAtEpochMilliseconds: Long,
        messageContent: String
    ): Int

    @Query("SELECT * FROM group_pins WHERE messageId IS NOT NULL")
    suspend fun findPinned(): List<GroupPinEntity>

    @Query("SELECT groupId FROM group_pins WHERE publishPending = 1")
    suspend fun findPublishPendingGroupIds(): List<String>

    @Query("DELETE FROM group_pins WHERE groupId = :groupId")
    suspend fun delete(groupId: String)
}
