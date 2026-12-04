package com.cbgm.sparrow.feature.chats.data.draft.datasource

import com.cbgm.sparrow.data.database.dao.ConversationDraftDao
import com.cbgm.sparrow.data.database.entity.ConversationDraftEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaEntity

internal class ConversationDraftDataSource(
    private val draftDao: ConversationDraftDao
) {
    suspend fun find(conversationId: String): Pair<ConversationDraftEntity, List<ConversationDraftMediaEntity>>? {
        val draft = draftDao.find(conversationId) ?: return null
        return draft to draftDao.findMedia(conversationId)
    }

    suspend fun replace(draft: ConversationDraftEntity, media: List<ConversationDraftMediaEntity>) =
        draftDao.replace(draft, media)

    suspend fun delete(conversationId: String) = draftDao.delete(conversationId)

    suspend fun deleteWithoutConversation() = draftDao.deleteWithoutConversation()

    suspend fun findMediaFilePaths(): List<String> = draftDao.findMediaFilePaths()
}
