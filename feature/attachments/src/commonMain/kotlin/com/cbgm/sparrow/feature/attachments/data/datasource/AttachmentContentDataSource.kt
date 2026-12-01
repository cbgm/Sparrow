package com.cbgm.sparrow.feature.attachments.data.datasource

import com.cbgm.sparrow.core.base.blob.data.model.EncryptedBlobReferenceDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ContactDto
import com.cbgm.sparrow.core.base.messagepart.data.model.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.model.LocationDto
import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VoiceDto
import com.cbgm.sparrow.protocol.attachment.GroupPinnedAttachmentSource

internal class AttachmentContentDataSource(
    private val messageAttachmentDataSource: MessageAttachmentDataSource,
    private val groupPinnedAttachmentSource: GroupPinnedAttachmentSource
) {
    suspend fun loadLocalFile(partId: String, groupId: String?): String {
        require(partId.isNotBlank()) { "Message part ID must not be blank" }
        localFilePath(partId, groupId)?.let { localFilePath ->
            return localFilePath
        }

        loadBytes(partId, groupId)

        return requireNotNull(localFilePath(partId, groupId)) {
            "Message part was loaded but no local cache file exists"
        }
    }

    suspend fun loadBytes(partId: String, groupId: String?): ByteArray {
        require(partId.isNotBlank()) { "Message part ID must not be blank" }
        if (groupId == null) return messageAttachmentDataSource.loadBytes(partId)
        check(groupPinnedAttachmentSource.isPinned(groupId, partId)) { "Pinned message attachment was not found" }
        if (messageAttachmentDataSource.hasBlob(partId)) return messageAttachmentDataSource.loadDetachedBytes(partId)
        // A member who joined after the message was pinned never received it: the pin carries the blob reference.
        val blob =
            requireNotNull(groupPinnedAttachmentSource.pinnedPart(groupId, partId)?.blobReference()) {
                "The pinned message carries no blob for this part"
            }
        return messageAttachmentDataSource.loadPinnedBytes(partId, blob)
    }

    private suspend fun localFilePath(partId: String, groupId: String?): String? =
        messageAttachmentDataSource.resolveLocalFilePath(partId)
            ?: groupId?.let { messageAttachmentDataSource.resolvePinnedFilePath(partId) }

    private fun MessagePartDto.blobReference(): EncryptedBlobReferenceDto? =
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
