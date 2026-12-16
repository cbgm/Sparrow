package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository

/** The content of a received part, downloaded first when it is not stored here yet. */
class LoadAttachmentContentUseCase(
    private val repository: MessageAttachmentRepository,
    private val downloadAttachment: DownloadAttachmentUseCase
) {
    suspend fun localFile(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<String> {
        downloadAttachment(partId, pinnedBlob).onFailure { error -> return Result.failure(error) }
        return repository.loadLocalFile(partId, pinnedBlob)
    }

    suspend fun location(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<CurrentLocation> {
        downloadAttachment(partId, pinnedBlob).onFailure { error -> return Result.failure(error) }
        return repository.loadLocation(partId, pinnedBlob)
    }

    suspend fun contact(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<SharedContact> {
        downloadAttachment(partId, pinnedBlob).onFailure { error -> return Result.failure(error) }
        return repository.loadContact(partId, pinnedBlob)
    }
}
