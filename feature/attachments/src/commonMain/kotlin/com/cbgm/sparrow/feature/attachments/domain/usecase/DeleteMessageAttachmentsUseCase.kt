package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteBlobUseCase

/**
 * Deletes the attachments of deleted or discarded messages, and the blobs this device sent for them at their nodes (best
 * effort: a blob that cannot be deleted expires there).
 */
class DeleteMessageAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository,
    private val blobRepository: AttachmentBlobRepository,
    private val deleteBlob: DeleteBlobUseCase
) {
    suspend operator fun invoke(messageIds: List<String>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val remoteBlobs = blobRepository.remoteBlobDeletions(messageIds).getOrThrow()
            repository.deleteForMessages(messageIds).getOrThrow()
            remoteBlobs.forEach { blob -> deleteBlob(blob.nodeId, blob.blobId, blob.deleteCapability) }
        }
}
