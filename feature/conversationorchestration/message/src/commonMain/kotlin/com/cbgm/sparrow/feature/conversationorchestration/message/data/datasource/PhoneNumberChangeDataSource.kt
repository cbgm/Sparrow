package com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource

import com.cbgm.sparrow.data.database.dao.ChatDao
import com.cbgm.sparrow.data.database.entity.MessageEntity

internal class PhoneNumberChangeDataSource(
    private val chatDao: ChatDao
) {
    suspend fun findDirectChatContactIds(): List<String> = chatDao.findDirectConversationContactIds()

    /** The chat's line; it does not touch the chat's time, so the chat keeps its place in the list. */
    suspend fun saveLine(message: MessageEntity, phoneNumber: String) {
        chatDao.upsertMessageWithText(message, phoneNumber)
    }
}
