package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository

class ReplaceGroupMessageTextIfNewerUseCase(
    private val repository: GroupMessageRepository
) {
    suspend operator fun invoke(
        messageId: String,
        text: String,
        editedAtEpochMilliseconds: Long
    ): Result<Boolean> =
        repository.replaceTextIfNewer(
            messageId = messageId,
            text = text,
            editedAtEpochMilliseconds = editedAtEpochMilliseconds
        )
}
