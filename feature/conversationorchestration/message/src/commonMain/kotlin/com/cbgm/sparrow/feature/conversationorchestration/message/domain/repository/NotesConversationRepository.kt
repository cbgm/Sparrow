package com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository

interface NotesConversationRepository {
    /** The notes chat, created when it does not exist yet; returns its ID. */
    suspend fun getOrCreate(): Result<String>
}
