package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository

class GetDirectMessageUseCase(
    private val repository: DirectMessageRepository
) {
    suspend operator fun invoke(messageId: String): Result<StoredMessage?> =
        repository.find(messageId = messageId)
}
