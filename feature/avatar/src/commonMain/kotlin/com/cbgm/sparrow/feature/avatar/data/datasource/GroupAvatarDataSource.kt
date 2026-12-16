package com.cbgm.sparrow.feature.avatar.data.datasource

import com.cbgm.sparrow.data.database.dao.GroupMetadataDao
import com.cbgm.sparrow.data.datastore.group.GroupAvatarFileStore
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatar
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarMetadata
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The avatar image lives in a file next to its version in the database. [writeMutex] keeps the version check, the
 * file and the row of one save together, so a concurrent older save can neither win nor leave its image behind.
 */
internal class GroupAvatarDataSource(
    private val groupMetadataDao: GroupMetadataDao,
    private val fileStore: GroupAvatarFileStore
) {
    private val writeMutex = Mutex()

    fun observe(groupId: String): Flow<GroupAvatar> {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        return observeAvatarState(groupId).map { (hasAvatar, changedAt) ->
            GroupAvatar(
                groupId = groupId,
                changedAtEpochMilliseconds = changedAt,
                bytes = if (hasAvatar) fileStore.read(groupId) else null
            )
        }
    }

    fun observeMetadata(groupId: String): Flow<GroupAvatarMetadata> {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        return observeAvatarState(groupId).map { (hasAvatar, changedAt) ->
            GroupAvatarMetadata(
                groupId = groupId,
                changedAtEpochMilliseconds = changedAt,
                hasAvatar = hasAvatar
            )
        }
    }

    suspend fun get(groupId: String): GroupAvatarState {
        val metadata = groupMetadataDao.get(groupId)
        return GroupAvatarState(
            groupId = groupId,
            bytes = fileStore.read(groupId),
            changedAtEpochMilliseconds = metadata?.avatarChangedAtEpochMilliseconds ?: 0L,
            publishPending = metadata?.avatarPublishPending ?: false
        )
    }

    suspend fun saveIfVersion(
        state: GroupAvatarState,
        expectedChangedAtEpochMilliseconds: Long
    ): Boolean =
        writeMutex.withLock {
            val storedChangedAt = groupMetadataDao.get(state.groupId)?.avatarChangedAtEpochMilliseconds ?: 0L
            if (storedChangedAt != expectedChangedAtEpochMilliseconds) return@withLock false
            val bytes = state.bytes
            if (bytes == null) fileStore.delete(state.groupId) else fileStore.write(state.groupId, bytes)
            groupMetadataDao.upsertAvatar(
                groupId = state.groupId,
                hasAvatar = bytes != null,
                changedAtEpochMilliseconds = state.changedAtEpochMilliseconds,
                publishPending = state.publishPending
            )
            true
        }

    suspend fun markPublished(groupId: String, changedAtEpochMilliseconds: Long) {
        groupMetadataDao.markAvatarPublished(groupId, changedAtEpochMilliseconds)
    }

    suspend fun findPublishPendingGroupIds(): List<String> = groupMetadataDao.findAvatarPublishPendingGroupIds()

    suspend fun deleteLocal(groupId: String) {
        writeMutex.withLock {
            fileStore.delete(groupId)
            groupMetadataDao.clearAvatar(groupId)
        }
    }

    private fun observeAvatarState(groupId: String): Flow<Pair<Boolean, Long>> =
        groupMetadataDao.observe(groupId)
            .map { metadata ->
                (metadata?.hasAvatar == true) to (metadata?.avatarChangedAtEpochMilliseconds ?: 0L)
            }.distinctUntilChanged()
}
