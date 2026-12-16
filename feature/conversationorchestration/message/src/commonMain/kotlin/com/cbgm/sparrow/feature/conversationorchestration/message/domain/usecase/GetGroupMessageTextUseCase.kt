package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository

class GetGroupMessageTextUseCase(
    private val repository: GroupMessageRepository
) {
    suspend operator fun invoke(messageId: String): Result<String?> =
        repository.findText(messageId = messageId)
}
