package com.cbgm.sparrow.feature.attachments.data.repository

import com.cbgm.sparrow.core.base.blob.data.model.EncryptedBlobReferenceDto
import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.data.model.ContactDto
import com.cbgm.sparrow.core.base.messagepart.data.model.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.model.LocationDto
import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VoiceDto
import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.data.datasource.BlobCipherDataSource
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentDataSource
import com.cbgm.sparrow.feature.attachments.data.mapper.flattenForPersistence
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentBlobDeletion
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentDownload
import com.cbgm.sparrow.feature.attachments.domain.model.PreparedAttachmentUpload
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob

internal class AttachmentBlobRepositoryImpl(
    private val dataSource: MessageAttachmentDataSource,
    private val blobCipherDataSource: BlobCipherDataSource
) : AttachmentBlobRepository {
    override suspend fun pendingDownload(partId: String, pinnedBlob: EncryptedBlobReference?): Result<AttachmentDownload?> =
        safeSuspendCall {
            require(partId.isNotBlank()) { "Message part ID must not be blank" }
            dataSource.pendingDownload(partId, pinnedBlob)
        }

    override suspend fun storeDownload(download: AttachmentDownload, ciphertext: ByteArray): Result<Unit> =
        safeSuspendCall { dataSource.storeDownload(download, ciphertext) }

    override suspend fun blobPartIds(messageId: String): Result<List<String>> =
        safeSuspendCall { dataSource.blobPartIds(messageId) }

    override suspend fun startCaching(messageId: String): Result<Boolean> =
        safeSuspendCall { messageId.isNotBlank() && dataSource.startCaching(messageId) }

    override suspend fun finishCaching(messageId: String): Result<Unit> =
        safeSuspendCall { dataSource.finishCaching(messageId) }

    override suspend fun pendingUploadPartIds(messageId: String): Result<List<String>> =
        safeSuspendCall {
            dataSource.messageParts(messageId)
                .flattenForPersistence()
                .filter { part -> part.isBlobBacked() && part.blobReferenceOrNull()?.nodeId.isNullOrBlank() }
                .map(MessagePartDto::id)
        }

    override suspend fun prepareUpload(partId: String): Result<PreparedAttachmentUpload> =
        safeSuspendCall {
            val part =
                requireNotNull(dataSource.messagePart(partId)) { "Message part was not found" }
            val bytes = dataSource.loadBytes(partId)
            MessageAttachmentPolicy.requireValidPayload(part.toMessagePart(), bytes)
            blobCipherDataSource.prepareUpload(
                partId = partId,
                plaintext = bytes,
                retentionMilliseconds = MessageAttachmentPolicy.DEFAULT_RETENTION_MILLISECONDS
            )
        }

    override suspend fun finishUpload(upload: PreparedAttachmentUpload, stored: StoredBlob): Result<Unit> =
        safeSuspendCall {
            dataSource.updateRemoteBlobReference(
                partId = upload.partId,
                blobReference = blobCipherDataSource.storedReference(upload, stored),
                deleteCapability = upload.deleteCapability
            )
        }

    override suspend fun remoteBlobDeletions(messageIds: List<String>): Result<List<AttachmentBlobDeletion>> =
        safeSuspendCall { dataSource.remoteBlobDeletions(messageIds) }

    private fun MessagePartDto.isBlobBacked(): Boolean =
        when (this) {
            is ImageDto, is VideoDto, is FileDto, is VoiceDto, is LocationDto, is ContactDto -> true
            else -> false
        }

    private fun MessagePartDto.blobReferenceOrNull(): EncryptedBlobReferenceDto? =
        when (this) {
            is ImageDto -> blob
            is VideoDto -> blob
            is FileDto -> blob
            is VoiceDto -> blob
            is LocationDto -> blob
            is ContactDto -> blob
            else -> null
        }
}
