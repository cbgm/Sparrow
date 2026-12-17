package com.cbgm.sparrow.feature.conversationorchestration.message.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.ConversationDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.NotesConversationRepository

internal class NotesConversationRepositoryImpl(
    private val dataSource: ConversationDataSource
) : NotesConversationRepository {
    override suspend fun getOrCreate(): Result<String> = safeSuspendCall { dataSource.getOrCreateNotes().id }
}
