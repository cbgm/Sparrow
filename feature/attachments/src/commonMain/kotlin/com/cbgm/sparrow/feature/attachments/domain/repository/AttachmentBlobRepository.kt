package com.cbgm.sparrow.feature.attachments.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentBlobDeletion
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentDownload
import com.cbgm.sparrow.feature.attachments.domain.model.PreparedAttachmentUpload
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob

/**
 * The attachment side of blob transfers: what has to be downloaded or sent, and storing the result. The transfer itself
 * is messaging's ([com.cbgm.sparrow.feature.messaging.domain.usecase.DownloadBlobUseCase] and friends).
 */
interface AttachmentBlobRepository {
    /** What has to be downloaded before part [partId] can be read, or null when it is stored here. */
    suspend fun pendingDownload(partId: String, pinnedBlob: EncryptedBlobReference?): Result<AttachmentDownload?>

    suspend fun storeDownload(download: AttachmentDownload, ciphertext: ByteArray): Result<Unit>

    /** The parts of received message [messageId] that have a blob. */
    suspend fun blobPartIds(messageId: String): Result<List<String>>

    /** False when message [messageId] is already being cached; [finishCaching] ends it. */
    suspend fun startCaching(messageId: String): Result<Boolean>

    suspend fun finishCaching(messageId: String): Result<Unit>

    /** The parts of outgoing message [messageId] whose blob was not sent yet. */
    suspend fun pendingUploadPartIds(messageId: String): Result<List<String>>

    suspend fun prepareUpload(partId: String): Result<PreparedAttachmentUpload>

    suspend fun finishUpload(upload: PreparedAttachmentUpload, stored: StoredBlob): Result<Unit>

    /** The sent blobs of messages [messageIds], to delete at their nodes. */
    suspend fun remoteBlobDeletions(messageIds: List<String>): Result<List<AttachmentBlobDeletion>>
}
