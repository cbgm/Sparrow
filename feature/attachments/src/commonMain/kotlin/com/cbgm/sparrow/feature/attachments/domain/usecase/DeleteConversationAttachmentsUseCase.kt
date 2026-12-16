package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository

/** Deletes all locally stored attachments of a conversation, for example when a group is deleted. */
class DeleteConversationAttachmentsUseCase(
    private val repository: MessageAttachmentRepository
) {
    suspend operator fun invoke(conversationId: String): Result<Unit> =
        repository.deleteLocalAttachmentsForConversation(conversationId)
}
