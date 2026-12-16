package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.UploadBlobUseCase

/** Sends the blobs of an outgoing message that were not sent yet (also after an interruption), before it is sent. */
class PrepareOutgoingAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository,
    private val blobRepository: AttachmentBlobRepository,
    private val uploadBlob: UploadBlobUseCase
) {
    suspend operator fun invoke(messageId: String): Result<List<MessagePart>> =
        safeSuspendCall(logFailure = false) {
            blobRepository.pendingUploadPartIds(messageId).getOrThrow().forEach { partId ->
                val upload = blobRepository.prepareUpload(partId).getOrThrow()
                val stored = uploadBlob(upload.upload).getOrThrow()
                blobRepository.finishUpload(upload, stored).getOrThrow()
            }
            repository.messageParts(messageId).getOrThrow()
        }
}
