package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.MessageReactionRepository

class SaveMessageReactionUseCase(
    private val repository: MessageReactionRepository
) {
    suspend operator fun invoke(
        messageId: String,
        conversationId: String,
        reactorContactId: String?,
        emoji: String
    ): Result<Unit> =
        repository.save(
            messageId = messageId,
            conversationId = conversationId,
            reactorContactId = reactorContactId,
            emoji = emoji
        )
}
