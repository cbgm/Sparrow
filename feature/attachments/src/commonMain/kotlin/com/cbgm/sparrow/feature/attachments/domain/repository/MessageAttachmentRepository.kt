package com.cbgm.sparrow.feature.attachments.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentStorageSummary
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.LocalAttachment
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import kotlinx.coroutines.flow.Flow

interface MessageAttachmentRepository {
    suspend fun loadLocalFile(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<String>

    suspend fun loadLocation(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<CurrentLocation>

    suspend fun loadContact(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<SharedContact>

    /** The attachment parts of the visible messages, by message ID; the caller owns paging. */
    fun observePartsByMessageIds(messageIds: List<String>): Flow<Map<String, List<MessagePart>>>

    fun observeLocalAttachments(conversationId: String): Flow<List<LocalAttachment>>

    fun observeStorageSummaries(): Flow<List<AttachmentStorageSummary>>

    suspend fun deleteLocalAttachments(attachmentIds: Set<String>): Result<Unit>

    suspend fun deleteLocalAttachmentsForConversation(conversationId: String): Result<Unit>
}
