package com.cbgm.sparrow.feature.avatar.domain.repository

import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatar
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarMetadata
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import kotlinx.coroutines.flow.Flow

interface GroupAvatarRepository {
    fun observe(groupId: String): Flow<GroupAvatar>

    fun observeMetadata(groupId: String): Flow<GroupAvatarMetadata>

    suspend fun get(groupId: String): Result<GroupAvatarState>

    /**
     * Saves [state] only while [expectedChangedAtEpochMilliseconds] is still the stored version, atomically against
     * other saves; false when another version was stored meanwhile.
     */
    suspend fun saveIfVersion(state: GroupAvatarState, expectedChangedAtEpochMilliseconds: Long): Result<Boolean>

    /** Clears the unpublished mark only while [changedAtEpochMilliseconds] is still the stored version. */
    suspend fun markPublished(groupId: String, changedAtEpochMilliseconds: Long): Result<Unit>

    /** Groups whose stored version was saved locally but not queued for the members yet. */
    suspend fun findPublishPendingGroupIds(): Result<List<String>>

    suspend fun deleteLocal(groupId: String): Result<Unit>
}
