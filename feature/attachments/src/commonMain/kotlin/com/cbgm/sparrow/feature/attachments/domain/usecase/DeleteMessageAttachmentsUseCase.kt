package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** Deletes the attachments of deleted or discarded messages. */
class DeleteMessageAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(messageIds: List<String>): Result<Unit> = repository.deleteForMessages(messageIds)
}
