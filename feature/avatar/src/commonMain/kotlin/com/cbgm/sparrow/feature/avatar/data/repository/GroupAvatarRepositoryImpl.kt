package com.cbgm.sparrow.feature.avatar.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.data.datasource.GroupAvatarDataSource
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatar
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarMetadata
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository
import kotlinx.coroutines.flow.Flow

internal class GroupAvatarRepositoryImpl(
    private val dataSource: GroupAvatarDataSource
) : GroupAvatarRepository {
    override fun observe(groupId: String): Flow<GroupAvatar> = dataSource.observe(groupId)

    override fun observeMetadata(groupId: String): Flow<GroupAvatarMetadata> = dataSource.observeMetadata(groupId)

    override suspend fun get(groupId: String): Result<GroupAvatarState> = safeSuspendCall { dataSource.get(groupId) }

    override suspend fun saveIfVersion(state: GroupAvatarState, expectedChangedAtEpochMilliseconds: Long): Result<Boolean> =
        safeSuspendCall { dataSource.saveIfVersion(state, expectedChangedAtEpochMilliseconds) }

    override suspend fun markPublished(groupId: String, changedAtEpochMilliseconds: Long): Result<Unit> =
        safeSuspendCall { dataSource.markPublished(groupId, changedAtEpochMilliseconds) }

    override suspend fun findPublishPendingGroupIds(): Result<List<String>> =
        safeSuspendCall { dataSource.findPublishPendingGroupIds() }

    override suspend fun deleteLocal(groupId: String): Result<Unit> = safeSuspendCall { dataSource.deleteLocal(groupId) }
}
