package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.MessageReactionRepository

class DeleteMessageReactionUseCase(
    private val repository: MessageReactionRepository
) {
    suspend operator fun invoke(
        messageId: String,
        reactorContactId: String?,
        emoji: String
    ): Result<Unit> =
        repository.delete(messageId = messageId, reactorContactId = reactorContactId, emoji = emoji)
}
