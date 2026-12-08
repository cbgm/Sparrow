package com.cbgm.sparrow.feature.polls.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.polls.data.datasource.PollDraftDataSource
import com.cbgm.sparrow.feature.polls.data.mapper.toDomain
import com.cbgm.sparrow.feature.polls.data.mapper.toStored
import com.cbgm.sparrow.feature.polls.domain.model.PollDraft
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

class PollDraftRepositoryImpl internal constructor(
    private val dataSource: PollDraftDataSource
) : PollDraftRepository {
    override suspend fun find(groupId: String): Result<PollDraft?> =
        safeSuspendCall { dataSource.find(groupId)?.toDomain() }

    override suspend fun save(draft: PollDraft): Result<Unit> =
        safeSuspendCall { dataSource.replace(draft.toStored(SystemClock.nowEpochMilliseconds())) }

    override suspend fun delete(groupId: String): Result<Unit> =
        safeSuspendCall { dataSource.delete(groupId) }

    override suspend fun deleteWithoutGroup(): Result<Unit> =
        safeSuspendCall { dataSource.deleteWithoutGroup() }

    override suspend fun findMediaFilePaths(): Result<Set<String>> =
        safeSuspendCall { dataSource.findMediaFilePaths().toSet() }
}
