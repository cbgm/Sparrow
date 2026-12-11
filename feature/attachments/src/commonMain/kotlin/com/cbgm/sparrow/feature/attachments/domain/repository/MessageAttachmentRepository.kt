package com.cbgm.sparrow.feature.attachments.domain.repository

import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentStorageSummary
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.LocalAttachment
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import kotlinx.coroutines.flow.Flow

interface MessageAttachmentRepository {
    suspend fun loadLocalFile(partId: String, groupId: String? = null): Result<String>

    suspend fun loadLocation(partId: String, groupId: String? = null): Result<CurrentLocation>

    suspend fun loadContact(partId: String, groupId: String? = null): Result<SharedContact>

    suspend fun loadBytes(partId: String, groupId: String? = null): Result<ByteArray>

    fun observeLocalAttachments(conversationId: String): Flow<List<LocalAttachment>>

    fun observeStorageSummaries(): Flow<List<AttachmentStorageSummary>>

    suspend fun deleteLocalAttachments(attachmentIds: Set<String>): Result<Unit>

    suspend fun deleteLocalAttachmentsForConversation(conversationId: String): Result<Unit>
}
