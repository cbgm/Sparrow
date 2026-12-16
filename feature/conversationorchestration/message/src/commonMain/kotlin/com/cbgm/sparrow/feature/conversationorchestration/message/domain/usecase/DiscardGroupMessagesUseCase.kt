package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteMessageAttachmentsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository

/** Removes group messages together with their local attachments. */
class DiscardGroupMessagesUseCase(
    private val messageRepository: GroupMessageRepository,
    private val deleteMessageAttachments: DeleteMessageAttachmentsUseCase
) {
    suspend operator fun invoke(messages: List<StoredMessage>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            if (messages.isEmpty()) return@safeSuspendCall
            deleteMessageAttachments(messages.map(StoredMessage::id)).getOrThrow()
            messageRepository.delete(messages).getOrThrow()
        }
}
