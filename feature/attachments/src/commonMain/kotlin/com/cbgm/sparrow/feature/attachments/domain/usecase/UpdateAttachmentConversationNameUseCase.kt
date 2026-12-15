package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** Keeps the conversation name stored with saved attachments current. */
class UpdateAttachmentConversationNameUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(
        conversationId: String,
        displayName: String,
        isGroup: Boolean
    ): Result<Unit> = repository.updateConversationDisplayName(conversationId, displayName, isGroup)
}
