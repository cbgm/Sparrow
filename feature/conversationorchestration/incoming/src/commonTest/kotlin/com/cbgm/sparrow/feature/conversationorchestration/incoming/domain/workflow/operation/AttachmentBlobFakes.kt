package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.workflow.operation

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentBlobDeletion
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentDownload
import com.cbgm.sparrow.feature.attachments.domain.model.PreparedAttachmentUpload
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import com.cbgm.sparrow.feature.messaging.domain.model.BlobUpload
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob
import com.cbgm.sparrow.feature.messaging.domain.repository.BlobRepository

/** Every attachment is stored here and nothing has to be sent or deleted at a node. */
internal object NoAttachmentBlobs : AttachmentBlobRepository {
    override suspend fun pendingDownload(partId: String, pinnedBlob: EncryptedBlobReference?): Result<AttachmentDownload?> =
        Result.success(null)

    override suspend fun storeDownload(download: AttachmentDownload, ciphertext: ByteArray): Result<Unit> = error(NOT_TRANSFERRED)

    override suspend fun blobPartIds(messageId: String): Result<List<String>> = Result.success(emptyList())

    override suspend fun startCaching(messageId: String): Result<Boolean> = Result.success(false)

    override suspend fun finishCaching(messageId: String): Result<Unit> = Result.success(Unit)

    override suspend fun pendingUploadPartIds(messageId: String): Result<List<String>> = Result.success(emptyList())

    override suspend fun prepareUpload(partId: String): Result<PreparedAttachmentUpload> = error(NOT_TRANSFERRED)

    override suspend fun finishUpload(upload: PreparedAttachmentUpload, stored: StoredBlob): Result<Unit> = error(NOT_TRANSFERRED)

    override suspend fun remoteBlobDeletions(messageIds: List<String>): Result<List<AttachmentBlobDeletion>> =
        Result.success(emptyList())
}

/** No blob travels to or from a node in these tests. */
internal object NoBlobTransfers : BlobRepository {
    override suspend fun upload(blob: BlobUpload): Result<StoredBlob> = error(NOT_TRANSFERRED)

    override suspend fun download(
        nodeId: String,
        blobId: String,
        readCapability: String,
        ciphertextByteSize: Long
    ): Result<ByteArray> = error(NOT_TRANSFERRED)

    override suspend fun delete(
        nodeId: String,
        blobId: String,
        deleteCapability: String
    ): Result<Unit> = error(NOT_TRANSFERRED)
}

private const val NOT_TRANSFERRED = "No blob is transferred in this test"
