package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.DownloadBlobUseCase

/**
 * Downloads the blob of part [partId] from its node unless the part is stored here already. [pinnedBlob] is the blob a
 * group pin carries for the part, for a member who never received the message.
 */
class DownloadAttachmentUseCase(
    private val repository: AttachmentBlobRepository,
    private val downloadBlob: DownloadBlobUseCase
) {
    suspend operator fun invoke(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val download = repository.pendingDownload(partId, pinnedBlob).getOrThrow() ?: return@safeSuspendCall
            val blob = download.blob
            val ciphertext =
                downloadBlob(
                    nodeId = blob.nodeId,
                    blobId = blob.blobId,
                    readCapability = blob.readCapability,
                    ciphertextByteSize = blob.ciphertextByteSize
                ).getOrThrow()
            repository.storeDownload(download, ciphertext).getOrThrow()
        }
}
