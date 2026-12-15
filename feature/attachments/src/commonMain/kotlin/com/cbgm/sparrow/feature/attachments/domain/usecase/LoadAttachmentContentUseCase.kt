package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository

class LoadAttachmentContentUseCase(
    private val repository: MessageAttachmentRepository
) {
    suspend fun localFile(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<String> =
        repository.loadLocalFile(partId, pinnedBlob)

    suspend fun location(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<CurrentLocation> =
        repository.loadLocation(partId, pinnedBlob)

    suspend fun contact(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<SharedContact> =
        repository.loadContact(partId, pinnedBlob)
}
