package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** Starts downloading a received message's attachments in the background (best effort, deduplicated). */
class CacheIncomingAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    operator fun invoke(messageId: String): Result<Unit> = repository.cacheIncoming(messageId)
}
