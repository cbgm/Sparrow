package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository

class SaveIncomingDirectMessageUseCase(
    private val repository: DirectMessageRepository
) {
    suspend operator fun invoke(
        message: StoredMessage,
        text: String,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        repository.saveIncoming(
            message = message,
            text = text,
            receivedAtEpochMilliseconds = receivedAtEpochMilliseconds
        )
}
