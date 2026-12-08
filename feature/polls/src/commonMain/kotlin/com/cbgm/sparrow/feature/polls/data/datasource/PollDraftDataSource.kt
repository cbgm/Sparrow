package com.cbgm.sparrow.feature.polls.data.datasource

import com.cbgm.sparrow.data.database.dao.PollDraftDao
import com.cbgm.sparrow.feature.polls.data.model.StoredPollDraftDto

internal class PollDraftDataSource(
    private val draftDao: PollDraftDao
) {
    suspend fun find(groupId: String): StoredPollDraftDto? {
        val draft = draftDao.find(groupId) ?: return null
        return StoredPollDraftDto(draft, draftDao.findOptions(groupId), draftDao.findMedia(groupId))
    }

    suspend fun replace(draft: StoredPollDraftDto) = draftDao.replace(draft.draft, draft.options, draft.media)

    suspend fun delete(groupId: String) = draftDao.delete(groupId)

    suspend fun deleteWithoutGroup() = draftDao.deleteWithoutConversation()

    suspend fun findMediaFilePaths(): List<String> = draftDao.findMediaFilePaths()
}
